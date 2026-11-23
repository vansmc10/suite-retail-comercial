import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Pagina } from '../modelos/producto.modelos';
import {
  FiltroKardex,
  MovimientoKardex,
  OpcionOrigen,
} from '../modelos/kardex.modelos';

/**
 * Acceso a la API del kardex.
 *
 * Solo lectura: el kardex se escribe como efecto de un movimiento de stock,
 * nunca por su cuenta. Por eso aquí no hay crear, actualizar ni eliminar.
 */
@Injectable({ providedIn: 'root' })
export class KardexService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/kardex`;

  /** Los orígenes posibles. Se piden al servidor para no duplicar la lista. */
  origenes(): Observable<OpcionOrigen[]> {
    return this.http.get<OpcionOrigen[]>(`${this.base}/origenes`);
  }

  movimientos(filtro: FiltroKardex = {}): Observable<Pagina<MovimientoKardex>> {
    let params = new HttpParams();

    if (filtro.origen)           params = params.set('origen', filtro.origen);
    if (filtro.productoId != null) params = params.set('productoId', filtro.productoId);
    if (filtro.desde)            params = params.set('desde', filtro.desde);
    if (filtro.hasta)            params = params.set('hasta', filtro.hasta);
    if (filtro.pagina != null)   params = params.set('pagina', filtro.pagina);
    if (filtro.tamano != null)   params = params.set('tamano', filtro.tamano);

    return this.http.get<Pagina<MovimientoKardex>>(this.base, { params });
  }
}
