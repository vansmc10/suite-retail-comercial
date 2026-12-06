import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { PlataformaService } from '../../core/api/plataforma.service';
import { Cantidad, Tablero, fechaCorta } from '../../core/modelos/plataforma.modelos';
import { mensajeDeCarga } from '../../core/ui/mensajes';

/**
 * Tablero de la plataforma: cuántos clientes hay, cuánto debería entrar al
 * mes y cuánto entró de verdad.
 *
 * <p>Lo primero que se ve son los clientes con la suscripción vencida o por
 * vencer: son las llamadas que hay que hacer esta semana.
 */
@Component({
  selector: 'app-admin-dashboard',
  imports: [DecimalPipe, RouterLink],
  templateUrl: './admin-dashboard.html',
  styleUrl: './admin-dashboard.scss',
})
export class AdminDashboard {

  private readonly api = inject(PlataformaService);

  protected readonly datos = signal<Tablero | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly fecha = fechaCorta;

  /** El máximo de cada serie, para escalar sus barras desde cero. */
  protected readonly maxPlan = computed(() => this.maximo(this.datos()?.porPlan));
  protected readonly maxRubro = computed(() => this.maximo(this.datos()?.porRubro));

  constructor() {
    this.api.tablero().subscribe({
      next: (t) => {
        this.datos.set(t);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el tablero de la plataforma'));
        this.cargando.set(false);
      },
    });
  }

  /** Ancho de la barra en %: la escala empieza en cero. */
  protected ancho(valor: number, maximo: number): number {
    return maximo === 0 ? 0 : Math.max(2, (valor / maximo) * 100);
  }

  private maximo(serie: Cantidad[] | undefined): number {
    return Math.max(0, ...(serie ?? []).map((c) => c.cantidad));
  }
}
