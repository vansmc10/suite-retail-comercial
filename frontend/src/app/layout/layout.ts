import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../core/auth/auth.service';
import { Avisos } from '../core/ui/avisos';
import { Icono } from '../core/ui/icono';
import { MenuService } from '../core/api/menu.service';
import { ModuloMenu } from '../core/modelos/menu.modelos';

/**
 * Armazón de la aplicación: barra lateral con el menú del usuario y
 * área de contenido donde se pintan las páginas.
 *
 * El menú lo entrega el backend según rubro, plan y rol; aquí solo se
 * dibuja lo que llega.
 */
@Component({
  selector: 'app-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icono, Avisos],
  templateUrl: './layout.html',
  styleUrl: './layout.scss',
})
export class Layout {

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly menu = inject(MenuService);

  /**
   * Los módulos que la aplicación sabe pintar hoy.
   *
   * <p>Se leen del propio enrutador y no de una lista escrita a mano: el
   * backend ofrece los treinta y tres módulos del sistema, pero solo unos
   * pocos tienen pantalla. Derivarlo de las rutas hace que, el día que se
   * añada una, su entrada del menú se encienda sola — una lista aparte se
   * quedaría desfasada a la primera.
   */
  private readonly rutasConPantalla: ReadonlySet<string> = (() => {
    const raiz = this.router.config.find((r) => r.path === '' && r.children);
    return new Set((raiz?.children ?? [])
      .map((r) => r.path ?? '')
      // Fuera las redirecciones, el comodín y las rutas con parámetro.
      .filter((ruta) => ruta !== '' && ruta !== '**' && !ruta.includes(':')));
  })();

  /**
   * ¿Está abierto el cajón del menú?
   *
   * <p>Solo cuenta en pantallas estrechas. En escritorio la barra está
   * siempre a la vista y esta señal no afecta a nada.
   */
  protected readonly menuAbierto = signal(false);

  protected alternarMenu(): void {
    this.menuAbierto.update((abierto) => !abierto);
  }

  /**
   * Cierra el cajón.
   *
   * <p>Se llama al elegir un módulo: en un móvil, quedarse con el menú
   * encima del contenido que acabas de pedir es justo lo que no quieres.
   */
  protected cerrarMenu(): void {
    this.menuAbierto.set(false);
  }

  /** ¿Este módulo del menú tiene pantalla construida? */
  protected disponible(modulo: ModuloMenu): boolean {
    return this.rutasConPantalla.has(
      modulo.ruta.replace(/^\//, '').split('/')[0]);
  }

  protected readonly perfil = this.auth.perfil;
  protected readonly empresa = this.auth.empresa;

  /**
   * El superadministrador ve la consola SaaS, no un negocio: su menú es fijo
   * y no se le pide al backend, que para él devuelve una lista vacía.
   */
  protected readonly esSuperadmin = this.auth.esSuperadmin;

  protected readonly iniciales = computed(() => {
    const nombre = this.perfil()?.nombre ?? '';
    return nombre
      .split(' ')
      .filter(Boolean)
      .slice(0, 2)
      .map((parte) => parte[0]?.toUpperCase() ?? '')
      .join('');
  });

  constructor() {
    if (this.esSuperadmin()) {
      return;
    }
    this.menu.cargar().subscribe({
      // Si el menú falla, la aplicación sigue utilizable: el guard ya
      // protege las rutas y el backend rechaza lo que no corresponde.
      error: () => undefined,
    });
  }

  cerrarSesion(): void {
    this.menu.limpiar();
    this.auth.logout();
  }
}
