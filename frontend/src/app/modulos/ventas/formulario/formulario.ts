import { Component, computed, inject, signal, viewChild, ElementRef } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { VentaService } from '../../../core/api/venta.service';
import { ProductoService } from '../../../core/api/producto.service';
import { ClienteService } from '../../../core/api/cliente.service';
import { AuthService } from '../../../core/auth/auth.service';
import { AvisoService } from '../../../core/ui/aviso.service';
import { METODOS_PAGO, TIPOS_COMPROBANTE } from '../../../core/modelos/venta.modelos';
import { OpcionCliente } from '../../../core/modelos/cliente.modelos';
import { ProductoResumen, admiteFraccion, saltoDeCantidad }
  from '../../../core/modelos/producto.modelos';

/** Una línea del carrito. */
interface LineaEnCurso {
  producto: ProductoResumen;
  cantidad: number;
  descuento: number;
}

/** Redondeo a céntimos; el épsilon evita que 1.005 caiga para abajo. */
function aCentimos(valor: number): number {
  return Math.round((valor + Number.EPSILON) * 100) / 100;
}

/** Una clave por intento de cobro. */
function nuevaClave(): string {
  // randomUUID existe en contextos seguros, y localhost cuenta como tal.
  // El respaldo evita que la pantalla deje de funcionar si no estuviera.
  return globalThis.crypto?.randomUUID?.()
      ?? `v-${Date.now()}-${Math.random().toString(36).slice(2, 11)}`;
}

/**
 * Pantalla de cobro.
 *
 * <p>Está pensada para el mostrador, no para el escritorio: el lector de
 * código de barras teclea el código y pulsa Enter, así que el buscador
 * añade la línea solo y devuelve el foco para el siguiente artículo. Quien
 * cobra no debería tener que tocar el ratón entre producto y producto.
 *
 * <p>Los totales son una previsión: el servidor los recalcula y lo que
 * guarda es lo suyo. Se muestran porque hay que decirle al cliente cuánto
 * paga antes de cobrarle.
 */
@Component({
  selector: 'app-formulario-venta',
  imports: [FormsModule, RouterLink, DecimalPipe],
  templateUrl: './formulario.html',
  styleUrl: './formulario.scss',
})
export class FormularioVenta {

  private readonly api = inject(VentaService);
  private readonly productos = inject(ProductoService);
  private readonly clientesApi = inject(ClienteService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(AvisoService);
  private readonly router = inject(Router);

  protected readonly tipos = TIPOS_COMPROBANTE;
  protected readonly metodos = METODOS_PAGO;

  /** El buscador, para devolverle el foco tras cada línea. */
  private readonly buscador = viewChild<ElementRef<HTMLInputElement>>('buscador');

  // --- comprobante ---
  protected tipoComprobante = 'ticket';
  protected clienteId: number | null = null;
  protected metodoPago = 'efectivo';
  protected montoRecibido: number | null = null;

  protected readonly clientes = signal<OpcionCliente[]>([]);

  // --- carrito ---
  protected readonly lineas = signal<LineaEnCurso[]>([]);
  protected termino = '';
  protected readonly sugerencias = signal<ProductoResumen[]>([]);
  protected readonly buscando = signal(false);

  protected readonly cobrando = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Se renueva tras cada cobro: identifica el intento, no la venta. */
  private clave = nuevaClave();

  private temporizador?: ReturnType<typeof setTimeout>;

  protected readonly simbolo = computed(() =>
    this.auth.empresa()?.simboloMoneda ?? 'S/');

  protected readonly tasaIgv = computed(() => this.auth.empresa()?.igv ?? 18);

  /** El precio del catálogo ya incluye IGV: el total es la suma directa. */
  protected readonly total = computed(() =>
    aCentimos(this.lineas().reduce((suma, l) => suma + this.importe(l), 0)));

  protected readonly descuentoTotal = computed(() =>
    aCentimos(this.lineas().reduce((suma, l) => suma + (l.descuento || 0), 0)));

  /** El IGV se extrae de dentro del importe, no se suma encima. */
  protected readonly igv = computed(() => {
    const base = this.lineas()
      .filter((l) => l.producto.tipoAfectacionIgv === '10')
      .reduce((suma, l) => suma + this.importe(l), 0);
    const factor = 1 + this.tasaIgv() / 100;
    return aCentimos(aCentimos(base) - aCentimos(aCentimos(base) / factor));
  });

  protected readonly subtotal = computed(() => aCentimos(this.total() - this.igv()));

  protected readonly vuelto = computed(() => {
    if (this.metodoPago !== 'efectivo' || this.montoRecibido == null) {
      return 0;
    }
    return aCentimos(this.montoRecibido - this.total());
  });

  protected readonly faltaDinero = computed(() =>
    this.metodoPago === 'efectivo'
    && this.montoRecibido != null
    && this.montoRecibido > 0
    && this.montoRecibido < this.total());

  /** El cliente elegido, para avisar de lo que exige la factura. */
  protected readonly cliente = computed(() =>
    this.clientes().find((c) => c.id === this.clienteId) ?? null);

  /**
   * Una factura se emite a nombre de una empresa, y eso significa RUC. Se
   * avisa aquí para no emitir un comprobante que el servidor va a rechazar.
   */
  protected readonly facturaSinRuc = computed(() => {
    if (this.tipoComprobante !== 'factura') {
      return false;
    }
    const c = this.cliente();
    return c == null || c.numeroDocumento == null || c.numeroDocumento.length !== 11;
  });

  protected readonly puedeCobrar = computed(() =>
    this.lineas().length > 0
    && !this.facturaSinRuc()
    && !this.faltaDinero()
    && !this.cobrando());

  constructor() {
    this.clientesApi.opciones().subscribe({
      next: (lista) => this.clientes.set(lista),
      // Sin clientes se puede vender igual: el ticket no exige uno.
      error: () => this.clientes.set([]),
    });
  }

  // ------------------------------------------------------------- buscador

  protected importe(linea: LineaEnCurso): number {
    const bruto = aCentimos(linea.cantidad * linea.producto.precioVenta);
    return aCentimos(bruto - (linea.descuento || 0));
  }

  alEscribir(): void {
    clearTimeout(this.temporizador);
    const texto = this.termino.trim();

    if (texto.length < 2) {
      this.sugerencias.set([]);
      return;
    }
    this.buscando.set(true);
    this.temporizador = setTimeout(() => this.buscar(texto, false), 250);
  }

  /**
   * Enter en el buscador.
   *
   * <p>Es la tecla que pulsa el lector de código de barras al terminar de
   * teclear. Se busca de inmediato sin esperar la pausa —  el lector escribe
   * más rápido que el temporizador— y, si hay una sola coincidencia o el
   * texto es exactamente un código, se añade sin más.
   */
  alPulsarEnter(): void {
    clearTimeout(this.temporizador);
    const texto = this.termino.trim();

    if (texto.length === 0) {
      return;
    }
    this.buscando.set(true);
    this.buscar(texto, true);
  }

  private buscar(texto: string, agregarSiEsClaro: boolean): void {
    this.productos.listar({ texto, activos: true, tamano: 8 }).subscribe({
      next: (r) => {
        this.buscando.set(false);
        const encontrados = r.content;

        if (agregarSiEsClaro) {
          const exacto = encontrados.find(
            (p) => p.codigo?.toLowerCase() === texto.toLowerCase()
                || p.codigoBarras?.toLowerCase() === texto.toLowerCase());

          const elegido = exacto ?? (encontrados.length === 1 ? encontrados[0] : null);
          if (elegido) {
            this.agregar(elegido);
            return;
          }
        }
        this.sugerencias.set(encontrados);
      },
      error: () => {
        this.sugerencias.set([]);
        this.buscando.set(false);
      },
    });
  }

  /**
   * Añade el producto al carrito.
   *
   * <p>Si ya está, suma una unidad en vez de abrir otra línea: al pasar dos
   * veces el mismo artículo por el lector, lo que uno quiere es «dos», no
   * dos renglones iguales. Es lo contrario que en Compras, donde una factura
   * sí puede traer el mismo producto a precios distintos.
   */
  agregar(producto: ProductoResumen): void {
    const indice = this.lineas().findIndex((l) => l.producto.id === producto.id);

    if (indice >= 0) {
      this.cambiarCantidad(indice, this.lineas()[indice].cantidad + 1);
    } else {
      this.lineas.update((actuales) => [...actuales,
        { producto, cantidad: 1, descuento: 0 }]);
    }

    this.sugerencias.set([]);
    this.termino = '';
    this.error.set(null);
    // El foco vuelve al buscador: el siguiente artículo entra sin tocar nada.
    this.buscador()?.nativeElement.focus();
  }

  quitar(indice: number): void {
    this.lineas.update((actuales) => actuales.filter((_, i) => i !== indice));
    this.buscador()?.nativeElement.focus();
  }

  /**
   * Salto de las flechas del campo de cantidad, y a la vez su mínimo.
   *
   * <p>Van juntos a propósito: en HTML el escalón se cuenta desde el `min`,
   * no desde cero, así que `min="0.001"` con `step="1"` produce la serie
   * 0.001, 1.001, 2.001… Siendo el mínimo igual al salto, la cuenta sale
   * redonda en ambos casos: 1, 2, 3 o 0.001, 0.002, 0.003.
   */
  protected salto(producto: ProductoResumen): number {
    return saltoDeCantidad(producto);
  }

  cambiarCantidad(indice: number, valor: number | null): void {
    const linea = this.lineas()[indice];
    let cantidad = valor == null || valor <= 0 ? 1 : valor;

    // Lo que no se parte, no se parte: media lata de leche no se vende, y si
    // alguien teclea 2.5 lo que quiso decir fue 2. Al kilo no se le toca.
    if (!admiteFraccion(linea.producto)) {
      cantidad = Math.max(1, Math.floor(cantidad));
    }

    this.lineas.update((actuales) => actuales.map((l, i) =>
      i === indice ? { ...l, cantidad } : l));
  }

  cambiarDescuento(indice: number, valor: number | null): void {
    const descuento = valor == null || valor < 0 ? 0 : valor;
    this.lineas.update((actuales) => actuales.map((l, i) =>
      i === indice ? { ...l, descuento } : l));
  }

  /** ¿La línea pide más de lo que hay en el almacén? */
  protected sinStock(linea: LineaEnCurso): boolean {
    return linea.cantidad > linea.producto.stock;
  }

  protected readonly algunaSinStock = computed(() =>
    this.lineas().some((l) => l.cantidad > l.producto.stock));

  // ----------------------------------------------------------------- cobro

  cobrar(): void {
    if (!this.puedeCobrar()) {
      return;
    }

    this.cobrando.set(true);
    this.error.set(null);

    this.api.registrar({
      clienteId: this.clienteId,
      tipoComprobante: this.tipoComprobante,
      metodoPago: this.metodoPago,
      montoRecibido: this.metodoPago === 'efectivo' ? this.montoRecibido : null,
      claveIdempotencia: this.clave,
      lineas: this.lineas().map((l) => ({
        productoId: l.producto.id,
        cantidad: l.cantidad,
        descuento: l.descuento || 0,
      })),
    }).subscribe({
      next: (r) => {
        const vuelto = r.vuelto > 0
          ? ` · vuelto ${this.simbolo()} ${r.vuelto.toFixed(2)}`
          : '';
        this.avisos.exito(`${r.referencia} cobrada${vuelto}.`);
        this.router.navigate(['/ventas', r.id]);
      },
      error: (e: HttpErrorResponse) => {
        // Clave nueva: el intento fallido no debe bloquear el siguiente.
        this.clave = nuevaClave();
        this.error.set(this.mensajeDe(e));
        this.cobrando.set(false);
      },
    });
  }

  private mensajeDe(e: HttpErrorResponse): string {
    if (e.status === 0) return 'No hay conexión con el servidor.';
    if (e.error?.errores) {
      return Object.values(e.error.errores as Record<string, string>).join(' ');
    }
    return e.error?.detail ?? 'No se pudo registrar la venta.';
  }
}
