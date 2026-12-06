import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { DatePipe, DecimalPipe } from '@angular/common';

import { CompraService } from '../../../core/api/compra.service';
import { ProveedorService } from '../../../core/api/proveedor.service';
import { MenuService } from '../../../core/api/menu.service';
import { AuthService } from '../../../core/auth/auth.service';
import { CompraResumen } from '../../../core/modelos/compra.modelos';
import { OpcionProveedor } from '../../../core/modelos/proveedor.modelos';

/** Listado de compras registradas. */
@Component({
  selector: 'app-lista-compras',
  imports: [FormsModule, RouterLink, DatePipe, DecimalPipe],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class ListaCompras {

  private readonly api = inject(CompraService);
  private readonly proveedoresApi = inject(ProveedorService);
  private readonly menu = inject(MenuService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  private readonly TAMANO = 25;

  protected readonly compras = signal<CompraResumen[]>([]);
  protected readonly proveedores = signal<OpcionProveedor[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly total = signal(0);
  /** Falso mientras no haya un conteo válido (al iniciar o si falla la carga). */
  protected readonly totalConocido = signal(false);
  protected readonly pagina = signal(0);
  protected readonly totalPaginas = signal(0);

  protected proveedorId: number | null = null;
  protected estado = '';
  protected desde = '';
  protected hasta = '';

  protected readonly simbolo = computed(() =>
    this.auth.empresa()?.simboloMoneda ?? 'S/');

  protected readonly desdeFila = computed(() => this.pagina() * this.TAMANO + 1);
  protected readonly hastaFila = computed(() =>
    Math.min((this.pagina() + 1) * this.TAMANO, this.total()));

  protected readonly hayFiltros = computed(() =>
    this.proveedorId !== null || !!this.estado || !!this.desde || !!this.hasta);

  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'compras')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  constructor() {
    this.proveedoresApi.opciones().subscribe({
      next: (lista) => this.proveedores.set(lista),
      error: () => this.proveedores.set([]),
    });
    this.cargar();
  }

  alCambiarFiltro(): void {
    this.cargar(0);
  }

  limpiar(): void {
    this.proveedorId = null;
    this.estado = '';
    this.desde = '';
    this.hasta = '';
    this.cargar(0);
  }

  cargar(pagina = this.pagina()): void {
    this.cargando.set(true);
    this.error.set(null);

    this.api.listar({
      proveedorId: this.proveedorId,
      estado: this.estado || null,
      desde: this.desde || null,
      hasta: this.hasta || null,
      pagina,
      tamano: this.TAMANO,
    }).subscribe({
      next: (r) => {
        this.compras.set(r.content);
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

  abrir(compra: CompraResumen): void {
    this.router.navigate(['/compras', compra.id]);
  }

  anterior(): void {
    if (this.pagina() > 0) { this.cargar(this.pagina() - 1); }
  }

  siguiente(): void {
    if (this.pagina() + 1 < this.totalPaginas()) { this.cargar(this.pagina() + 1); }
  }
}
