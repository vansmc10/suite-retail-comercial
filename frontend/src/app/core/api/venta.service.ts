import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Pagina } from '../modelos/producto.modelos';
import {
  GuardarVenta,
  ResultadoVenta,
  VentaDetalle,
  VentaResumen,
} from '../modelos/venta.modelos';

/** Filtros del listado de ventas. */
export interface FiltroVentas {
  clienteId?: number | null;
  estado?: string | null;
  tipo?: string | null;
  desde?: string | null;
  hasta?: string | null;
  pagina?: number;
  tamano?: number;
}

/**
 * Acceso a la API de ventas.
 *
 * No hay `actualizar` ni `eliminar`: una venta emitió un comprobante, movió
 * stock y ocupó un correlativo. Lo que hay es `anular`.
 */
@Injectable({ providedIn: 'root' })
export class VentaService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/ventas`;

  listar(filtro: FiltroVentas = {}): Observable<Pagina<VentaResumen>> {
    let params = new HttpParams();

    if (filtro.clienteId != null) params = params.set('clienteId', filtro.clienteId);
    if (filtro.estado)            params = params.set('estado', filtro.estado);
    if (filtro.tipo)              params = params.set('tipo', filtro.tipo);
    if (filtro.desde)             params = params.set('desde', filtro.desde);
    if (filtro.hasta)             params = params.set('hasta', filtro.hasta);
    if (filtro.pagina != null)    params = params.set('pagina', filtro.pagina);
    if (filtro.tamano != null)    params = params.set('tamano', filtro.tamano);

    return this.http.get<Pagina<VentaResumen>>(this.base, { params });
  }

  obtener(id: number): Observable<VentaDetalle> {
    return this.http.get<VentaDetalle>(`${this.base}/${id}`);
  }

  registrar(datos: GuardarVenta): Observable<ResultadoVenta> {
    return this.http.post<ResultadoVenta>(this.base, datos);
  }

  /** Devuelve la mercadería y deja el comprobante marcado. */
  anular(id: number): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/anular`, {});
  }
}
