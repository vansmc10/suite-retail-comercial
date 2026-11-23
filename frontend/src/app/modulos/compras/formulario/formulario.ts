import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { CompraService } from '../../../core/api/compra.service';
import { ProductoService } from '../../../core/api/producto.service';
import { ProveedorService } from '../../../core/api/proveedor.service';
import { AuthService } from '../../../core/auth/auth.service';
import { AvisoService } from '../../../core/ui/aviso.service';
import { TIPOS_DOCUMENTO_COMPRA } from '../../../core/modelos/compra.modelos';
import { OpcionProveedor } from '../../../core/modelos/proveedor.modelos';
import { ProductoResumen, saltoDeCantidad }
  from '../../../core/modelos/producto.modelos';

/** Una línea mientras se está escribiendo la compra. */
interface LineaEnCurso {
  producto: ProductoResumen;
  cantidad: number | null;
  costoUnitario: number | null;
  actualizarPrecio: boolean;
}

/** Redondeo a céntimos. El épsilon evita que 1.005 caiga para abajo. */
function aCentimos(valor: number): number {
  return Math.round((valor + Number.EPSILON) * 100) / 100;
}

/**
 * Registro de una compra.
 *
 * <p>Los totales que se ven aquí son una previsión: el servidor los vuelve a
 * calcular y lo que guarda es lo suyo. Se muestran igualmente porque quien
 * tiene la factura delante necesita comprobar que cuadra <em>antes</em> de
 * guardar, no después.
 */
@Component({
  selector: 'app-formulario-compra',
  imports: [FormsModule, RouterLink, DecimalPipe],
  templateUrl: './formulario.html',
  styleUrl: './formulario.scss',
})
export class FormularioCompra {

  private readonly api = inject(CompraService);
  private readonly productos = inject(ProductoService);
  private readonly proveedoresApi = inject(ProveedorService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(AvisoService);
  private readonly router = inject(Router);

  protected readonly tiposDocumento = TIPOS_DOCUMENTO_COMPRA;

  // --- cabecera ---
  protected proveedorId: number | null = null;
  protected tipoDocumento = 'factura';
  protected documentoProveedor = '';
  protected fecha = new Date().toISOString().slice(0, 10);
  protected observacion = '';

  protected readonly proveedores = signal<OpcionProveedor[]>([]);

  // --- líneas ---
  protected readonly lineas = signal<LineaEnCurso[]>([]);
  protected termino = '';
  protected readonly sugerencias = signal<ProductoResumen[]>([]);
  protected readonly buscando = signal(false);

  // --- totales ---
  protected totalDocumento: number | null = null;

  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  private temporizador?: ReturnType<typeof setTimeout>;

  protected readonly simbolo = computed(() =>
    this.auth.empresa()?.simboloMoneda ?? 'S/');

  /** Tasa de IGV de la empresa. Viene en la respuesta del login. */
  protected readonly tasaIgv = computed(() => this.auth.empresa()?.igv ?? 18);

  protected readonly subtotal = computed(() =>
    aCentimos(this.lineas().reduce((suma, l) => suma + this.importe(l), 0)));

  /** Solo lo gravado —  código 10 del catálogo 07— paga IGV. */
  protected readonly igv = computed(() => {
    const base = this.lineas()
      .filter((l) => l.producto.tipoAfectacionIgv === '10')
      .reduce((suma, l) => suma + this.importe(l), 0);
    return aCentimos(aCentimos(base) * this.tasaIgv() / 100);
  });

  protected readonly totalCalculado = computed(() =>
    aCentimos(this.subtotal() + this.igv()));

  /** Diferencia con el total impreso en la factura, si se indicó. */
  protected readonly diferencia = computed(() => {
    if (this.totalDocumento == null) {
      return 0;
    }
    return aCentimos(this.totalDocumento - this.totalCalculado());
  });

  /** Más de un sol no es un redondeo. Es el mismo criterio del servidor. */
  protected readonly diferenciaGrande = computed(() =>
    Math.abs(this.diferencia()) > 1);

  protected readonly lineasValidas = computed(() =>
    this.lineas().length > 0
    && this.lineas().every((l) =>
         l.cantidad != null && l.cantidad > 0
         && l.costoUnitario != null && l.costoUnitario >= 0));

  protected readonly puedeGuardar = computed(() =>
    this.lineasValidas() && !this.diferenciaGrande() && !this.guardando());

  constructor() {
    this.proveedoresApi.opciones().subscribe({
      next: (lista) => this.proveedores.set(lista),
      // Sin proveedores la compra se puede registrar igual: el campo es
      // opcional en el modelo y no vale bloquear la pantalla por esto.
      error: () => this.proveedores.set([]),
    });
  }

  // ------------------------------------------------------------------ líneas

  protected importe(linea: LineaEnCurso): number {
    if (linea.cantidad == null || linea.costoUnitario == null) {
      return 0;
    }
    return aCentimos(linea.cantidad * linea.costoUnitario);
  }

  /** ¿El costo escrito difiere del que tiene el producto en el catálogo? */
  protected precioDistinto(linea: LineaEnCurso): boolean {
    return linea.costoUnitario != null
        && aCentimos(linea.costoUnitario) !== aCentimos(linea.producto.precioCompra);
  }

  alEscribir(): void {
    clearTimeout(this.temporizador);
    const texto = this.termino.trim();

    if (texto.length < 2) {
      this.sugerencias.set([]);
      return;
    }
    this.buscando.set(true);
    this.temporizador = setTimeout(() => {
      this.productos.listar({ texto, activos: true, tamano: 8 }).subscribe({
        next: (r) => {
          this.sugerencias.set(r.content);
          this.buscando.set(false);
        },
        error: () => {
          this.sugerencias.set([]);
          this.buscando.set(false);
        },
      });
    }, 300);
  }

  /**
   * Añade el producto como una línea nueva.
   *
   * <p>No se agrupa con una línea existente del mismo producto a propósito:
   * una factura puede traerlo dos veces a precios distintos, y sumarlas
   * obligaría a inventar un costo único que no figura en ningún sitio.
   */
  agregar(producto: ProductoResumen): void {
    this.lineas.update((actuales) => [...actuales, {
      producto,
      cantidad: 1,
      // Se precarga con el precio del catálogo: casi siempre es el correcto
      // y, cuando no lo es, la diferencia salta a la vista al corregirlo.
      costoUnitario: producto.precioCompra,
      actualizarPrecio: false,
    }]);
    this.sugerencias.set([]);
    this.termino = '';
  }

  quitar(indice: number): void {
    this.lineas.update((actuales) => actuales.filter((_, i) => i !== indice));
  }

  /** Mismo criterio que en Ventas: el salto es también el mínimo. */
  protected salto(producto: ProductoResumen): number {
    return saltoDeCantidad(producto);
  }

  cambiarCantidad(indice: number, valor: number | null): void {
    this.lineas.update((actuales) => actuales.map((l, i) =>
      i === indice ? { ...l, cantidad: valor } : l));
  }

  cambiarCosto(indice: number, valor: number | null): void {
    this.lineas.update((actuales) => actuales.map((l, i) =>
      i === indice ? { ...l, costoUnitario: valor } : l));
  }

  alternarPrecio(indice: number): void {
    this.lineas.update((actuales) => actuales.map((l, i) =>
      i === indice ? { ...l, actualizarPrecio: !l.actualizarPrecio } : l));
  }

  // ----------------------------------------------------------------- guardar

  registrar(): void {
    if (!this.puedeGuardar()) {
      return;
    }

    this.guardando.set(true);
    this.error.set(null);

    this.api.registrar({
      proveedorId: this.proveedorId,
      tipoDocumento: this.tipoDocumento,
      documentoProveedor: this.documentoProveedor.trim() || null,
      fecha: this.fecha || null,
      observacion: this.observacion.trim() || null,
      totalDocumento: this.totalDocumento,
      lineas: this.lineas().map((l) => ({
        productoId: l.producto.id,
        cantidad: l.cantidad!,
        costoUnitario: l.costoUnitario!,
        actualizarPrecio: l.actualizarPrecio,
      })),
    }).subscribe({
      next: (r) => {
        const precios = r.preciosActualizados === 0
          ? ''
          : r.preciosActualizados === 1
            ? ' · 1 precio de compra actualizado'
            : ` · ${r.preciosActualizados} precios de compra actualizados`;

        this.avisos.exito(`Se registró la compra ${r.referencia}${precios}.`);
        this.router.navigate(['/compras', r.id]);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(this.mensajeDe(e));
        this.guardando.set(false);
      },
    });
  }

  private mensajeDe(e: HttpErrorResponse): string {
    if (e.status === 0) return 'No hay conexión con el servidor.';
    if (e.error?.errores) {
      return Object.values(e.error.errores as Record<string, string>).join(' ');
    }
    return e.error?.detail ?? 'No se pudo registrar la compra.';
  }
}
