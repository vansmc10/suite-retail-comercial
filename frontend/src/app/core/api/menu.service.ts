import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { GrupoMenu } from '../modelos/menu.modelos';

/**
 * Menú lateral del usuario.
 *
 * Lo decide el backend combinando rubro de la empresa, plan contratado,
 * selección del superadministrador y permisos del rol. El frontend solo
 * pinta lo que recibe: la autorización real vive en el servidor.
 */
@Injectable({ providedIn: 'root' })
export class MenuService {

  private readonly http = inject(HttpClient);

  private readonly _grupos = signal<GrupoMenu[]>([]);
  private readonly _cargando = signal(false);

  readonly grupos = this._grupos.asReadonly();
  readonly cargando = this._cargando.asReadonly();

  cargar() {
    this._cargando.set(true);
    return this.http.get<GrupoMenu[]>(`${environment.apiUrl}/me/menu`).pipe(
      tap({
        next: (grupos) => {
          this._grupos.set(grupos);
          this._cargando.set(false);
        },
        error: () => this._cargando.set(false),
      }),
    );
  }

  limpiar(): void {
    this._grupos.set([]);
  }
}
