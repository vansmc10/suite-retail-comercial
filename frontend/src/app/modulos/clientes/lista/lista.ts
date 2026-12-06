import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { AvisoService } from '../../../core/ui/aviso.service';
import { ClienteService } from '../../../core/api/cliente.service';
import { MenuService } from '../../../core/api/menu.service';
import { ClienteResumen } from '../../../core/modelos/cliente.modelos';

/**
 * Listado de clientes.
 *
 * <p>Mismo patrón que Proveedores. La búsqueda acepta además el teléfono,
 * porque en el mostrador se busca al cliente por el número que uno recuerda
 * antes que por su nombre completo.
 */
@Component({
  selector: 'app-lista-clientes',
  imports: [FormsModule, RouterLink, DecimalPipe],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class ListaClientes {

  private readonly api = inject(ClienteService);
  private readonly avisos = inject(AvisoService);
  private readonly menu = inject(MenuService);
  private readonly router = inject(Router);

  private readonly TAMANO = 25;

  protected readonly clientes = signal<ClienteResumen[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly total = signal(0);
  /** Falso mientras no haya un conteo válido (al iniciar o si falla la carga). */
  protected readonly totalConocido = signal(false);
  protected readonly pagina = signal(0);
  protected readonly totalPaginas = signal(0);

  protected texto = '';
  protected readonly soloActivos = signal(false);
  protected readonly soloCredito = signal(false);

  protected readonly desde = computed(() => this.pagina() * this.TAMANO + 1);
  protected readonly hasta = computed(() =>
    Math.min((this.pagina() + 1) * this.TAMANO, this.total()));

  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'clientes')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  private temporizador?: ReturnType<typeof setTimeout>;

  constructor() {
    this.cargar();
  }

  alEscribir(): void {
    clearTimeout(this.temporizador);
    this.temporizador = setTimeout(() => this.cargar(0), 300);
  }

  alternarActivos(): void {
    this.soloActivos.update((v) => !v);
    this.cargar(0);
  }

  alternarCredito(): void {
    this.soloCredito.update((v) => !v);
    this.cargar(0);
  }

  limpiar(): void {
    this.texto = '';
    this.soloActivos.set(false);
    this.soloCredito.set(false);
    this.cargar(0);
  }

  cargar(pagina = this.pagina()): void {
    this.cargando.set(true);
    this.error.set(null);

    this.api.listar({
      texto: this.texto,
      activos: this.soloActivos() ? true : null,
      conCredito: this.soloCredito() ? true : null,
      pagina,
      tamano: this.TAMANO,
    }).subscribe({
      next: (r) => {
        this.clientes.set(r.content);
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

  editar(cliente: ClienteResumen): void {
    if (this.permisos().editar) {
      this.router.navigate(['/clientes', cliente.id]);
    }
  }

  /**
   * Da de baja un cliente.
   *
   * <p>Aquí sí se pregunta, al revés que con las categorías vacías: la baja
   * siempre va a funcionar —  nada lo impide— , así que la única protección
   * contra un clic equivocado es preguntar.
   */
  eliminar(cliente: ClienteResumen, evento: Event): void {
    evento.stopPropagation();

    if (!confirm(`¿Dar de baja a "${cliente.nombre}"?\n\n`
               + 'Sus ventas registradas lo seguirán nombrando; solo dejará '
               + 'de aparecer al registrar ventas nuevas.')) {
      return;
    }

    this.api.eliminar(cliente.id).subscribe({
      next: () => {
        this.avisos.exito(`Se dio de baja a «${cliente.nombre}».`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) =>
        this.error.set(e.error?.detail ?? 'No se pudo dar de baja el cliente.'),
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
