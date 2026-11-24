import { Component, computed, inject, signal } from '@angular/core';
import { mensajeDeCarga } from '../../core/ui/mensajes';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe, DecimalPipe } from '@angular/common';

import { AjusteService } from '../../core/api/ajuste.service';
import { ProductoService } from '../../core/api/producto.service';
import { MenuService } from '../../core/api/menu.service';
import { MovimientoAjuste, TipoAjuste } from '../../core/modelos/ajuste.modelos';
import { ProductoResumen, saltoDeCantidad }
  from '../../core/modelos/producto.modelos';

/** Los tres tipos, con el texto que acompaña a cada uno en la pantalla. */
const TIPOS: ReadonlyArray<{
  valor: TipoAjuste;
  nombre: string;
  etiquetaCantidad: string;
  ayuda: string;
}> = [
  {
    valor: 'ENTRADA',
    nombre: 'Entrada',
    etiquetaCantidad: 'Cuántas entran',
    ayuda: 'Mercadería que aparece y no estaba registrada.',
  },
  {
    valor: 'SALIDA',
    nombre: 'Salida',
    etiquetaCantidad: 'Cuántas salen',
    ayuda: 'Merma, rotura, vencimiento o consumo interno.',
  },
  {
    valor: 'CONTEO',
    nombre: 'Conteo físico',
    etiquetaCantidad: 'Cuántas contaste',
    ayuda: 'Se anota lo que hay en el estante. La diferencia se calcula sola.',
  },
];

/**
 * Ajustes de inventario.
 *
 * Una sola pantalla y no lista más formulario, porque no hay nada que
 * editar: se registra el ajuste arriba y debajo se ve el historial, que es
 * justo lo que se quiere mirar después de anotar uno.
 *
 * El estado vive en señales y no en un `FormGroup` a propósito. La pantalla
 * necesita calcular en vivo el stock resultante a partir del tipo, la
 * cantidad y el producto elegido, y un `FormControl` no es una señal: un
 * `computed()` sobre él nunca se recalcularía. Con señales el cálculo es
 * directo y la validación de este formulario —  tres reglas— no justifica
 * traer la maquinaria de los formularios reactivos.
 */
@Component({
  selector: 'app-ajustes',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './ajustes.html',
  styleUrl: './ajustes.scss',
})
export class Ajustes {

  private readonly api = inject(AjusteService);
  private readonly productos = inject(ProductoService);
  private readonly menu = inject(MenuService);

  protected readonly tipos = TIPOS;

  // --- búsqueda de producto ---
  protected termino = '';
  protected readonly sugerencias = signal<ProductoResumen[]>([]);
  protected readonly buscando = signal(false);
  protected readonly elegido = signal<ProductoResumen | null>(null);

  // --- lo que se está registrando ---
  protected readonly tipo = signal<TipoAjuste>('ENTRADA');
  protected readonly cantidad = signal<number | null>(null);

  /**
   * Salto del campo de cantidad, que es también su mínimo.
   *
   * <p>Sin producto elegido todavía no se sabe si se parte o no, así que
   * cuenta de uno en uno hasta que lo haya.
   */
  protected readonly salto = computed(() => {
    const producto = this.elegido();
    return producto == null ? 1 : saltoDeCantidad(producto);
  });
  protected readonly motivo = signal('');

  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly exito = signal<string | null>(null);

  // --- historial ---
  protected readonly movimientos = signal<MovimientoAjuste[]>([]);
  protected readonly total = signal(0);
  protected readonly cargandoHistorial = signal(false);
  protected readonly soloEsteProducto = signal(false);

  private temporizador?: ReturnType<typeof setTimeout>;

  /**
   * El POST exige permiso de *anular*, no de crear.
   *
   * Mover inventario a mano es la operación con la que se puede tapar un
   * faltante, así que va con el permiso más restringido del módulo. Quien
   * solo tiene lectura ve el historial y no el formulario: es lo mismo que
   * va a decidir el servidor, dicho antes de que lo intente.
   */
  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'ajustes')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  protected readonly tipoActual = computed(() =>
    TIPOS.find((t) => t.valor === this.tipo()) ?? TIPOS[0]);

  protected readonly stockActual = computed(() => this.elegido()?.stock ?? 0);

  /** La cantidad convertida en movimiento con signo. Igual que el backend. */
  protected readonly diferencia = computed(() => {
    const cantidad = this.cantidad();
    if (cantidad == null || Number.isNaN(cantidad)) {
      return null;
    }
    switch (this.tipo()) {
      case 'ENTRADA': return cantidad;
      case 'SALIDA':  return -cantidad;
      case 'CONTEO':  return cantidad - this.stockActual();
    }
  });

  protected readonly stockResultante = computed(() => {
    const diferencia = this.diferencia();
    return diferencia == null ? null : this.stockActual() + diferencia;
  });

  /**
   * El conteo cuadra: no hay nada que ajustar.
   *
   * El servidor lo rechaza con un 422 porque anotar una línea de cero solo
   * ensuciaría el kardex. Decirlo aquí evita el viaje y, sobre todo, es una
   * buena noticia disfrazada de error: significa que el estante y el
   * sistema coinciden.
   */
  protected readonly conteoCuadra = computed(() =>
    this.tipo() === 'CONTEO' && this.diferencia() === 0);

  /** La salida no cabe. El CHECK de la tabla lo rechazaría igualmente. */
  protected readonly noCabe = computed(() => {
    const resultante = this.stockResultante();
    return resultante != null && resultante < 0;
  });

  protected readonly cantidadValida = computed(() => {
    const cantidad = this.cantidad();
    if (cantidad == null || Number.isNaN(cantidad) || cantidad < 0) {
      return false;
    }
    // Un conteo de cero es legítimo —  se contó el estante y estaba vacío— ,
    // pero una entrada o una salida de cero no mueve nada.
    return this.tipo() === 'CONTEO' || cantidad > 0;
  });

  protected readonly puedeGuardar = computed(() =>
    this.elegido() != null
    && this.cantidadValida()
    && this.motivo().trim().length > 0
    && !this.conteoCuadra()
    && !this.noCabe()
    && !this.guardando());

  constructor() {
    this.cargarHistorial();
  }

  // ------------------------------------------------------------------
  // Búsqueda
  // ------------------------------------------------------------------

  alEscribir(): void {
    clearTimeout(this.temporizador);
    this.exito.set(null);

    const texto = this.termino.trim();
    if (texto.length < 2) {
      this.sugerencias.set([]);
      return;
    }

    this.temporizador = setTimeout(() => this.buscar(texto), 300);
  }

  private buscar(texto: string): void {
    this.buscando.set(true);
    this.productos.listar({ texto, activos: true, tamano: 8 }).subscribe({
      next: (resultado) => {
        this.sugerencias.set(resultado.content);
        this.buscando.set(false);
      },
      error: () => {
        this.sugerencias.set([]);
        this.buscando.set(false);
      },
    });
  }

  elegir(producto: ProductoResumen): void {
    this.elegido.set(producto);
    this.sugerencias.set([]);
    this.termino = '';
    this.error.set(null);
    this.exito.set(null);

    if (this.soloEsteProducto()) {
      this.cargarHistorial();
    }
  }

  quitarProducto(): void {
    this.elegido.set(null);
    this.cantidad.set(null);

    if (this.soloEsteProducto()) {
      this.soloEsteProducto.set(false);
      this.cargarHistorial();
    }
  }

  // ------------------------------------------------------------------
  // Registro
  // ------------------------------------------------------------------

  elegirTipo(valor: TipoAjuste): void {
    this.tipo.set(valor);
    // La cantidad significa otra cosa en cada tipo —  diferencia o total
    // contado— , así que arrastrarla entre tipos es pedir un error.
    this.cantidad.set(null);
    this.error.set(null);
  }

  registrar(): void {
    const producto = this.elegido();
    const cantidad = this.cantidad();

    if (!this.puedeGuardar() || producto == null || cantidad == null) {
      return;
    }

    this.guardando.set(true);
    this.error.set(null);
    this.exito.set(null);

    this.api.registrar({
      tipo: this.tipo(),
      productoId: producto.id,
      cantidad,
      motivo: this.motivo().trim(),
    }).subscribe({
      next: (resultado) => {
        const signo = resultado.diferencia > 0 ? '+' : '';
        this.exito.set(
          `${resultado.producto}: ${signo}${resultado.diferencia}`
          + ` · quedó en ${resultado.stockNuevo}`);

        // El producto elegido se queda, con su stock ya actualizado: tras
        // un conteo es habitual ajustar el siguiente artículo del mismo
        // estante, y volver a buscarlo sería trabajo de más.
        this.elegido.set({ ...producto, stock: resultado.stockNuevo });
        this.cantidad.set(null);
        this.motivo.set('');
        this.guardando.set(false);
        this.cargarHistorial();
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(e.error?.detail
          ?? e.error?.errores?.motivo
          ?? 'No se pudo registrar el ajuste.');
        this.guardando.set(false);
      },
    });
  }

  // ------------------------------------------------------------------
  // Historial
  // ------------------------------------------------------------------

  alternarFiltro(): void {
    this.soloEsteProducto.update((valor) => !valor);
    this.cargarHistorial();
  }

  cargarHistorial(): void {
    this.cargandoHistorial.set(true);

    const productoId = this.soloEsteProducto() ? this.elegido()?.id ?? null : null;

    this.api.historial(productoId).subscribe({
      next: (resultado) => {
        this.movimientos.set(resultado.content);
        this.total.set(resultado.totalElements);
        this.cargandoHistorial.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el historial de ajustes'));
        this.cargandoHistorial.set(false);
      },
    });
  }
}
