import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../core/auth/auth.service';
import { Avisos } from '../core/ui/avisos';
import { Icono } from '../core/ui/icono';
import { MenuService } from '../core/api/menu.service';
import { ModuloMenu } from '../core/modelos/menu.modelos';

/** Armazón de la aplicación. */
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

  /** Los módulos que la aplicación sabe pintar hoy. */
  private readonly rutasConPantalla: ReadonlySet<string> = (() => {
    const raiz = this.router.config.find((r) => r.path === '' && r.children);
    return new Set((raiz?.children ?? [])
      .map((r) => r.path ?? '')
      .filter((ruta) => ruta !== '' && ruta !== '**' && !ruta.includes(':')));
  })();

  /** ¿Está abierto el cajón del menú?. */
  protected readonly menuAbierto = signal(false);

  protected alternarMenu(): void {
    this.menuAbierto.update((abierto) => !abierto);
  }

  /** Cierra el cajón. */
  protected cerrarMenu(): void {
    this.menuAbierto.set(false);
  }

  /** ¿Este módulo del menú tiene pantalla construida?. */
  protected disponible(modulo: ModuloMenu): boolean {
    return this.rutasConPantalla.has(
      modulo.ruta.replace(/^\//, '').split('/')[0]);
  }

  protected readonly perfil = this.auth.perfil;
  protected readonly empresa = this.auth.empresa;

  /** El superadministrador ve la consola SaaS, no un negocio. */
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
      error: () => undefined,
    });
  }

  cerrarSesion(): void {
    this.menu.limpiar();
    this.auth.logout();
  }
}
