import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Pagina } from '../modelos/producto.modelos';
import {
  GuardarAjuste,
  MovimientoAjuste,
  ResultadoAjuste,
} from '../modelos/ajuste.modelos';

/**
 * Acceso a la API de ajustes de inventario.
 *
 * No hay `actualizar` ni `eliminar`, y no es un olvido: un ajuste es un
 * asiento del kardex, y un asiento no se corrige editándolo sino con otro
 * en sentido contrario. El backend tampoco expone esas operaciones.
 */
@Injectable({ providedIn: 'root' })
export class AjusteService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/ajustes`;

  registrar(datos: GuardarAjuste): Observable<ResultadoAjuste> {
    return this.http.post<ResultadoAjuste>(this.base, datos);
  }

  /** Historial, lo más reciente primero. Sin productoId, trae todos. */
  historial(productoId?: number | null,
            pagina = 0,
            tamano = 25): Observable<Pagina<MovimientoAjuste>> {

    let params = new HttpParams()
      .set('pagina', pagina)
      .set('tamano', tamano);

    if (productoId != null) {
      params = params.set('productoId', productoId);
    }

    return this.http.get<Pagina<MovimientoAjuste>>(this.base, { params });
  }
}
