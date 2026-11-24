import { HttpErrorResponse } from '@angular/common/http';
import { mensajeDeCarga } from '../../core/ui/mensajes';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe, DecimalPipe } from '@angular/common';

import { KardexService } from '../../core/api/kardex.service';
import { ProductoService } from '../../core/api/producto.service';
import {
  MovimientoKardex,
  OpcionOrigen,
} from '../../core/modelos/kardex.modelos';
import { ProductoResumen } from '../../core/modelos/producto.modelos';

/**
 * Kardex: el libro mayor de existencias.
 *
 * <p>Una sola pantalla de consulta. No hay acciones porque no hay nada que
 * hacer aquí: un asiento del kardex no se edita ni se borra, se corrige con
 * otro movimiento en sentido contrario desde el módulo que corresponda.
 *
 * <p>El filtro de almacén existe en la API pero no en esta pantalla: hoy
 * cada empresa trabaja con un almacén principal, y un desplegable de un solo
 * elemento es ruido. Vuelve el día que exista el módulo de Almacenes.
 */
@Component({
  selector: 'app-kardex',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './kardex.html',
  styleUrl: './kardex.scss',
})
export class Kardex {

  private readonly api = inject(KardexService);
  private readonly productos = inject(ProductoService);

  private readonly TAMANO = 50;

  protected readonly movimientos = signal<MovimientoKardex[]>([]);
  protected readonly origenes = signal<OpcionOrigen[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected readonly totalPaginas = signal(0);

  // --- filtros ---
  protected origen = '';
  protected desde = '';
  protected hasta = '';

  protected termino = '';
  protected readonly sugerencias = signal<ProductoResumen[]>([]);
  protected readonly producto = signal<ProductoResumen | null>(null);

  private temporizador?: ReturnType<typeof setTimeout>;

  protected readonly rangoDesde = computed(() => this.pagina() * this.TAMANO + 1);
  protected readonly rangoHasta = computed(() =>
    Math.min((this.pagina() + 1) * this.TAMANO, this.total()));

  // origen, desde y hasta son propiedades enlazadas con ngModel, no señales:
  // un computed() que las lea se evalúa una sola vez y no vuelve a cambiar.
  // Por eso estas dos comprobaciones son métodos, que se recalculan en cada
  // detección de cambios.
  protected hayFiltros(): boolean {
    return !!this.origen || !!this.desde || !!this.hasta || this.producto() !== null;
  }

  /** El rango está al revés: se avisa en vez de devolver una lista vacía. */
  protected rangoInvertido(): boolean {
    return !!this.desde && !!this.hasta && this.desde > this.hasta;
  }

  constructor() {
    this.api.origenes().subscribe({
      next: (lista) => this.origenes.set(lista),
      // Si falla, el desplegable queda vacío y el resto de la pantalla
      // sigue sirviendo: filtrar por origen es una comodidad, no el motivo
      // de estar aquí.
      error: () => this.origenes.set([]),
    });
    this.cargar();
  }

  // ------------------------------------------------------------------
  // Buscador de producto
  // ------------------------------------------------------------------

  alEscribir(): void {
    clearTimeout(this.temporizador);
    const texto = this.termino.trim();

    if (texto.length < 2) {
      this.sugerencias.set([]);
      return;
    }
    this.temporizador = setTimeout(() => {
      this.productos.listar({ texto, tamano: 8 }).subscribe({
        next: (r) => this.sugerencias.set(r.content),
        error: () => this.sugerencias.set([]),
      });
    }, 300);
  }

  elegirProducto(p: ProductoResumen): void {
    this.producto.set(p);
    this.sugerencias.set([]);
    this.termino = '';
    this.cargar(0);
  }

  quitarProducto(): void {
    this.producto.set(null);
    this.cargar(0);
  }

  // ------------------------------------------------------------------
  // Listado
  // ------------------------------------------------------------------

  alCambiarFiltro(): void {
    this.cargar(0);
  }

  limpiar(): void {
    this.origen = '';
    this.desde = '';
    this.hasta = '';
    this.producto.set(null);
    this.termino = '';
    this.sugerencias.set([]);
    this.cargar(0);
  }

  cargar(pagina = this.pagina()): void {
    if (this.rangoInvertido()) {
      return;
    }

    this.cargando.set(true);
    this.error.set(null);

    this.api.movimientos({
      origen: this.origen || null,
      productoId: this.producto()?.id ?? null,
      desde: this.desde || null,
      hasta: this.hasta || null,
      pagina,
      tamano: this.TAMANO,
    }).subscribe({
      next: (r) => {
        this.movimientos.set(r.content);
        this.total.set(r.totalElements);
        this.totalPaginas.set(r.totalPages);
        this.pagina.set(r.number);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el kardex'));
        this.cargando.set(false);
      },
    });
  }

  anterior(): void {
    if (this.pagina() > 0) {
      this.cargar(this.pagina() - 1);
    }
  }

  siguiente(): void {
    if (this.pagina() + 1 < this.totalPaginas()) {
      this.cargar(this.pagina() + 1);
    }
  }
}
