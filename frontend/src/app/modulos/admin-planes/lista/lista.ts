import { Component, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { AvisoService } from '../../../core/ui/aviso.service';
import { PlataformaService } from '../../../core/api/plataforma.service';
import { PlanResumen, nombreDeCiclo } from '../../../core/modelos/plataforma.modelos';
import { mensajeDeCarga } from '../../../core/ui/mensajes';

/**
 * Los planes que vende la plataforma, como tarjetas.
 *
 * <p>No hay «eliminar»: un plan con historia se desactiva y deja de
 * ofrecerse, sin tocar a las empresas que ya lo tienen.
 */
@Component({
  selector: 'app-lista-planes',
  imports: [DecimalPipe, RouterLink],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class ListaPlanes {

  private readonly api = inject(PlataformaService);
  private readonly avisos = inject(AvisoService);

  protected readonly planes = signal<PlanResumen[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly ciclo = nombreDeCiclo;

  constructor() {
    this.cargar();
  }

  private cargar(): void {
    this.api.planes().subscribe({
      next: (lista) => {
        this.planes.set(lista);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'los planes'));
        this.cargando.set(false);
      },
    });
  }

  alternarEstado(plan: PlanResumen): void {
    const activar = !plan.activo;
    if (!activar && !confirm(`¿Desactivar el plan «${plan.nombre}»?\n\n`
        + 'Dejará de ofrecerse a clientes nuevos. Las empresas que ya lo tienen '
        + `(${plan.empresas}) lo conservan.`)) {
      return;
    }
    this.api.cambiarEstadoPlan(plan.id, activar).subscribe({
      next: () => {
        this.avisos.exito(activar ? `«${plan.nombre}» vuelve a ofrecerse.`
                                  : `«${plan.nombre}» ya no se ofrece a clientes nuevos.`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) =>
        this.error.set(e.error?.detail ?? 'No se pudo cambiar el estado del plan.'),
    });
  }
}
