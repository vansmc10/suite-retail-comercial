import { HttpErrorResponse } from '@angular/common/http';
import { mensajeDeCarga } from '../../core/ui/mensajes';
import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { DashboardService } from '../../core/api/dashboard.service';
import { AuthService } from '../../core/auth/auth.service';
import { ResumenInicio } from '../../core/modelos/dashboard.modelos';

/**
 * Pantalla de inicio.
 *
 * Hoy resume el inventario, porque es lo único que existe. Cuando entren
 * Ventas y Caja, lo primero pasará a ser cuánto se vendió ayer y qué hay en
 * caja, y el inventario bajará un escalón.
 */
@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, DecimalPipe],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {

  private readonly api = inject(DashboardService);
  private readonly auth = inject(AuthService);

  protected readonly datos = signal<ResumenInicio | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly moneda = computed(() => this.auth.empresa()?.simboloMoneda ?? '');
  protected readonly negocio = computed(() =>
    this.auth.empresa()?.nombreComercial ?? 'tu negocio');

  /** Primer nombre, para saludar sin sonar a formulario. */
  protected readonly nombre = computed(() =>
    (this.auth.perfil()?.nombre ?? '').split(' ')[0]);

  /**
   * Saludo según la hora. Un minimarket abre temprano y cierra tarde: quien
   * entra a las seis de la mañana y quien cuadra la caja a las once de la
   * noche no son la misma persona.
   */
  protected readonly saludo = computed(() => {
    const hora = new Date().getHours();
    if (hora < 12) return 'Buenos días';
    if (hora < 19) return 'Buenas tardes';
    return 'Buenas noches';
  });

  /** Avisos de catálogo incompleto, solo los que aplican. */
  protected readonly pendientes = computed(() => {
    const d = this.datos();
    if (!d) return [];

    const lista: { texto: string; ruta: string }[] = [];

    if (d.sinCategoria > 0) {
      lista.push({
        texto: `${d.sinCategoria} ${d.sinCategoria === 1 ? 'producto sin categoría' : 'productos sin categoría'}`,
        ruta: '/productos',
      });
    }
    if (d.sinBarras > 0) {
      lista.push({
        texto: `${d.sinBarras} ${d.sinBarras === 1 ? 'producto sin código de barras' : 'productos sin código de barras'}`,
        ruta: '/productos',
      });
    }
    if (d.inactivos > 0) {
      lista.push({
        texto: `${d.inactivos} ${d.inactivos === 1 ? 'producto inactivo' : 'productos inactivos'}`,
        ruta: '/productos',
      });
    }
    return lista;
  });

  constructor() {
    this.api.resumen().subscribe({
      next: (d) => {
        this.datos.set(d);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el resumen'));
        this.cargando.set(false);
      },
    });
  }
}
