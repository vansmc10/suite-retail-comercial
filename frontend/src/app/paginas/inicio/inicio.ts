import { Component, inject } from '@angular/core';

import { AuthService } from '../../core/auth/auth.service';

/**
 * Pantalla de entrada. Ocupa el lugar del Dashboard real, que llega
 * en la fase 2 con los KPIs y gráficos.
 */
@Component({
  selector: 'app-inicio',
  templateUrl: './inicio.html',
  styleUrl: './inicio.scss',
})
export class Inicio {

  private readonly auth = inject(AuthService);

  protected readonly perfil = this.auth.perfil;
  protected readonly empresa = this.auth.empresa;
}
