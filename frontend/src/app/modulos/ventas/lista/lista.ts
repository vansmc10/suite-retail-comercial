import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { DatePipe, DecimalPipe } from '@angular/common';

import { VentaService } from '../../../core/api/venta.service';
import { ClienteService } from '../../../core/api/cliente.service';
import { MenuService } from '../../../core/api/menu.service';
import { AuthService } from '../../../core/auth/auth.service';
import { VentaResumen } from '../../../core/modelos/venta.modelos';
import { OpcionCliente } from '../../../core/modelos/cliente.modelos';

/** Listado de ventas emitidas. */
@Component({
  selector: 'app-lista-ventas',
  imports: [FormsModule, RouterLink, DatePipe, DecimalPipe],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class ListaVentas {

  private readonly api = inject(VentaService);
  private readonly clientesApi = inject(ClienteService);
  private readonly menu = inject(MenuService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  private readonly TAMANO = 25;

  protected readonly ventas = signal<VentaResumen[]>([]);
  protected readonly clientes = signal<OpcionCliente[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly total = signal(0);
  /** Falso mientras no haya un conteo válido (al iniciar o si falla la carga). */
  protected readonly totalConocido = signal(false);
  protected readonly pagina = signal(0);
  protected readonly totalPaginas = signal(0);

  protected clienteId: number | null = null;
  protected estado = '';
  protected tipo = '';
  protected desde = '';
  protected hasta = '';

  protected readonly simbolo = computed(() =>
    this.auth.empresa()?.simboloMoneda ?? 'S/');

  protected readonly desdeFila = computed(() => this.pagina() * this.TAMANO + 1);
  protected readonly hastaFila = computed(() =>
    Math.min((this.pagina() + 1) * this.TAMANO, this.total()));

  protected readonly hayFiltros = computed(() =>
    this.clienteId !== null || !!this.estado || !!this.tipo
    || !!this.desde || !!this.hasta);

  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'ventas')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  /**
   * Lo vendido en lo que se está viendo.
   *
   * Las anuladas no suman: siguen en la lista porque conservan su
   * correlativo, pero no son dinero cobrado.
   */
  protected readonly cobrado = computed(() =>
    this.ventas()
      .filter((v) => v.estado === 'pagada')
      .reduce((suma, v) => suma + v.total, 0));

  constructor() {
    this.clientesApi.opciones().subscribe({
      next: (lista) => this.clientes.set(lista),
      error: () => this.clientes.set([]),
    });
    this.cargar();
  }

  alCambiarFiltro(): void {
    this.cargar(0);
  }

  limpiar(): void {
    this.clienteId = null;
    this.estado = '';
    this.tipo = '';
    this.desde = '';
    this.hasta = '';
    this.cargar(0);
  }

  cargar(pagina = this.pagina()): void {
    this.cargando.set(true);
    this.error.set(null);

    this.api.listar({
      clienteId: this.clienteId,
      estado: this.estado || null,
      tipo: this.tipo || null,
      desde: this.desde || null,
      hasta: this.hasta || null,
      pagina,
      tamano: this.TAMANO,
    }).subscribe({
      next: (r) => {
        this.ventas.set(r.content);
        this.total.set(r.totalElements);
        this.totalConocido.set(true);
        this.totalPaginas.set(r.totalPages);
        this.pagina.set(r.number);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se pudo cargar el listado. Reintenta en un momento.');
        this.totalConocido.set(false);
        this.cargando.set(false);
      },
    });
  }

  abrir(venta: VentaResumen): void {
    this.router.navigate(['/ventas', venta.id]);
  }

  anterior(): void {
    if (this.pagina() > 0) { this.cargar(this.pagina() - 1); }
  }

  siguiente(): void {
    if (this.pagina() + 1 < this.totalPaginas()) { this.cargar(this.pagina() + 1); }
  }
}
