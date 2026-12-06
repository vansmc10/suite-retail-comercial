import { Component, input } from '@angular/core';

/**
 * Iconos del menú.
 *
 * Un juego propio y pequeño, dibujado con primitivas simples a trazo de 1.6
 * sobre una retícula de 20. No se usa una librería de iconos por una razón
 * concreta: traerían cientos de glifos para usar veinticinco, y el peso lo
 * paga cada persona que abre la aplicación en una PC modesta de mostrador.
 *
 * Los nombres son los que ya guarda {@code modulos.icono} en la base.
 * Un nombre desconocido no pinta nada en vez de romper la fila.
 */
@Component({
  selector: 'app-icono',
  template: `
    <svg
      viewBox="0 0 20 20"
      fill="none"
      stroke="currentColor"
      stroke-width="1.6"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
      focusable="false">
      @switch (nombre()) {
        @case ('building') {
          <rect x="3.5" y="2.5" width="9" height="15" rx="1" />
          <path d="M12.5 7.5h3a1 1 0 0 1 1 1v9h-4" />
          <path d="M6.5 6h3M6.5 9h3M6.5 12h3M7.5 17.5v-2.5h1v2.5" />
        }
        @case ('layout-dashboard') {
          <rect x="2.5" y="2.5" width="6" height="6" rx="1" />
          <rect x="11.5" y="2.5" width="6" height="4" rx="1" />
          <rect x="11.5" y="9.5" width="6" height="8" rx="1" />
          <rect x="2.5" y="11.5" width="6" height="6" rx="1" />
        }
        @case ('scan-line') {
          <path d="M2.5 6.5v-3a1 1 0 0 1 1-1h3M13.5 2.5h3a1 1 0 0 1 1 1v3" />
          <path d="M17.5 13.5v3a1 1 0 0 1-1 1h-3M6.5 17.5h-3a1 1 0 0 1-1-1v-3" />
          <path d="M5 10h10" />
        }
        @case ('receipt') {
          <path d="M4 2.5h12v15l-2-1.2-2 1.2-2-1.2-2 1.2-2-1.2-2 1.2z" />
          <path d="M7 6.5h6M7 9.5h6M7 12.5h4" />
        }
        @case ('rotate-ccw') {
          <path d="M3 4v4h4" />
          <path d="M3.4 8a7 7 0 1 1 .6 5.4" />
        }
        @case ('wallet') {
          <path d="M2.5 5.5a2 2 0 0 1 2-2h9v3" />
          <rect x="2.5" y="5.5" width="15" height="11" rx="2" />
          <path d="M14 11h2" />
        }
        @case ('package') {
          <path d="M10 2.2 17.5 6v8L10 17.8 2.5 14V6z" />
          <path d="M2.5 6 10 9.8 17.5 6M10 9.8v8" />
        }
        @case ('tags') {
          <path d="M3 3h5.6a2 2 0 0 1 1.4.6l6.4 6.4a2 2 0 0 1 0 2.8l-3.6 3.6a2 2 0 0 1-2.8 0L3.6 10A2 2 0 0 1 3 8.6z" />
          <circle cx="6.6" cy="6.6" r="1.1" />
        }
        @case ('shopping-bag') {
          <path d="M5 6.5 6.5 2.5h7L15 6.5v9a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2z" />
          <path d="M5 6.5h10M7.5 9.5a2.5 2.5 0 0 0 5 0" />
        }
        @case ('list-ordered') {
          <path d="M8 5h9.5M8 10h9.5M8 15h9.5" />
          <path d="M3 3.6h1.2V7M2.8 13c0-.9 2-1 2-.1 0 .8-2 1.3-2 2.4h2.2" />
        }
        @case ('sliders') {
          <path d="M3 10h4M13 10h4M3 15h9M3 5h9" />
          <circle cx="9" cy="10" r="2" /><circle cx="14" cy="15" r="2" /><circle cx="14" cy="5" r="2" />
        }
        @case ('percent') {
          <path d="M15.5 4.5 4.5 15.5" />
          <circle cx="6.2" cy="6.2" r="1.8" /><circle cx="13.8" cy="13.8" r="1.8" />
        }
        @case ('users') {
          <path d="M12.5 17v-1.6a3 3 0 0 0-3-3H5a3 3 0 0 0-3 3V17" />
          <circle cx="7.2" cy="6.4" r="2.9" />
          <path d="M18 17v-1.6a3 3 0 0 0-2.2-2.9M13.4 3.7a2.9 2.9 0 0 1 0 5.4" />
        }
        @case ('truck') {
          <path d="M1.8 4.5h9.4v9H1.8zM11.2 7.5h3l2.8 2.8v3.2h-2" />
          <path d="M11.2 13.5H8.4M1.8 13.5h1.4" />
          <circle cx="5.4" cy="14.6" r="1.7" /><circle cx="14" cy="14.6" r="1.7" />
        }
        @case ('bar-chart-3') {
          <path d="M3 2.5v15h15" />
          <path d="M6.5 14V10M10.5 14V5.5M14.5 14v-2.5" />
        }
        @case ('file-check') {
          <path d="M11.5 2.5H6a1.5 1.5 0 0 0-1.5 1.5v12A1.5 1.5 0 0 0 6 17.5h8a1.5 1.5 0 0 0 1.5-1.5V6.5z" />
          <path d="M11.5 2.5v4h4M7.5 12l1.8 1.8L13 10" />
        }
        @case ('user-cog') {
          <circle cx="7.6" cy="6.2" r="3" />
          <path d="M2.4 16.8v-1.3a3 3 0 0 1 3-3h3.4" />
          <circle cx="14.4" cy="14" r="2.1" />
          <path d="M14.4 10.6v1M14.4 17.4v1M11.4 12.3l.9.5M16.5 15.2l.9.5M11.4 15.7l.9-.5M16.5 12.8l.9-.5" />
        }
        @case ('settings') {
          <circle cx="10" cy="10" r="2.6" />
          <path d="M10 1.8v2.3M10 15.9v2.3M3.2 10H5.5M14.5 10h2.3M5.2 5.2l1.6 1.6M13.2 13.2l1.6 1.6M5.2 14.8l1.6-1.6M13.2 6.8l1.6-1.6" />
        }
        @case ('calendar-clock') {
          <path d="M3 5.5h11v4M3 5.5v10h5.5M6 2.8v2.7M11 2.8v2.7M3 8.6h11" />
          <circle cx="14" cy="13.5" r="3.8" /><path d="M14 11.7v1.9l1.3.9" />
        }
        @case ('warehouse') {
          <path d="M2 7.6 10 3l8 4.6V17H2z" />
          <path d="M5.6 17v-6.2h8.8V17M5.6 13.8h8.8" />
        }
        @case ('ruler') {
          <path d="M2.6 12.3 12.3 2.6l5.1 5.1-9.7 9.7z" />
          <path d="M5.6 9.3 7 10.7M8.2 6.7l1.4 1.4M10.8 4.1l1.4 1.4M9.3 12.9l1.4 1.4" />
        }
        @case ('hash') {
          <path d="M3.5 7.2h13M3.5 12.8h13M8 3.5 6.6 16.5M13.4 3.5 12 16.5" />
        }
        @case ('shield-check') {
          <path d="M10 2.4 16.4 5v5c0 4-2.7 6.6-6.4 7.9C6.3 16.6 3.6 14 3.6 10V5z" />
          <path d="M7.4 9.9 9.3 11.8 12.8 8.3" />
        }
        @case ('clipboard-list') {
          <path d="M7.6 3.4H6A1.5 1.5 0 0 0 4.5 5v11A1.5 1.5 0 0 0 6 17.5h8a1.5 1.5 0 0 0 1.5-1.5V5A1.5 1.5 0 0 0 14 3.4h-1.6" />
          <rect x="7.4" y="2" width="5.2" height="2.9" rx="1" />
          <path d="M7.6 9h4.8M7.6 12.4h4.8" />
        }
        @case ('map') {
          <path d="M2.6 5.1 7.4 3v12L2.6 17zM7.4 3l5.2 2.1v12L7.4 15zM12.6 5.1 17.4 3v12l-4.8 2.1z" />
        }
        @case ('ship') {
          <path d="M2.4 12.4 3.8 8h12.4l1.4 4.4" />
          <path d="M5.6 8V5.2h8.8V8M10 2.6V5.2" />
          <path d="M2 14.6c1.6 0 1.6 1.4 3.2 1.4s1.6-1.4 3.2-1.4 1.6 1.4 3.2 1.4 1.6-1.4 3.2-1.4 1.6 1.4 3.2 1.4" />
        }
      }
    </svg>
  `,
  styles: [`
    :host { display: inline-flex; }
    svg { width: 1.125rem; height: 1.125rem; display: block; }
  `],
})
export class Icono {
  readonly nombre = input.required<string>();
}
