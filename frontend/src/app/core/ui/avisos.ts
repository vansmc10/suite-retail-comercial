import { Component, inject } from '@angular/core';

import { AvisoService } from './aviso.service';

/**
 * Dónde se pintan los avisos. Va una sola vez, en el armazón.
 *
 * <p>Se coloca abajo a la derecha y no en el centro: una confirmación no
 * tiene por qué interrumpir, y tapar el contenido que se acaba de guardar
 * sería contraproducente.
 *
 * <p>`role="status"` y `aria-live="polite"` hacen que un lector de pantalla
 * lo anuncie al terminar lo que esté diciendo. Sin eso, quien no ve la
 * pantalla no se entera de que la operación salió bien — que es justo el
 * problema que este componente existe para resolver.
 */
@Component({
  selector: 'app-avisos',
  template: `
    @if (avisos.aviso(); as aviso) {
      <div
        class="aviso"
        [class.aviso--error]="aviso.tipo === 'error'"
        role="status"
        aria-live="polite">
        <span>{{ aviso.texto }}</span>
        <button type="button" (click)="avisos.cerrar()" aria-label="Cerrar aviso">×</button>
      </div>
    }
  `,
  styles: `
    :host {
      position: fixed;
      right: 18px;
      bottom: 18px;
      z-index: 50;
      /* El host no intercepta clics: solo la tarjeta del aviso. */
      pointer-events: none;
    }

    .aviso {
      display: flex;
      align-items: center;
      gap: 10px;
      max-width: 380px;
      padding: 10px 10px 10px 14px;
      pointer-events: auto;

      background: var(--texto);
      border-radius: var(--radio);
      box-shadow: 0 6px 20px rgb(22 33 28 / 22%);

      color: #fff;
      font-size: 13.5px;
      line-height: 1.4;

      animation: entrar 0.16s ease-out;
    }

    /* El error no se tiñe de rojo entero: sería gritar por algo que ya
       pasó. Basta un filo en el canto, como en las filas por reponer. */
    .aviso--error {
      box-shadow: inset 3px 0 0 #ff8b7e, 0 6px 20px rgb(22 33 28 / 22%);
    }

    button {
      flex-shrink: 0;
      width: 22px;
      height: 22px;
      padding: 0;
      background: none;
      border: 0;
      border-radius: 4px;
      color: rgb(255 255 255 / 65%);
      font-size: 16px;
      line-height: 1;

      &:hover { background: rgb(255 255 255 / 12%); color: #fff; }
    }

    @keyframes entrar {
      from { opacity: 0; transform: translateY(6px); }
      to   { opacity: 1; transform: none; }
    }

    @media (prefers-reduced-motion: reduce) {
      .aviso { animation: none; }
    }

    @media (max-width: 520px) {
      :host { left: 18px; right: 18px; }
      .aviso { max-width: none; }
    }
  `,
})
export class Avisos {
  protected readonly avisos = inject(AvisoService);
}
