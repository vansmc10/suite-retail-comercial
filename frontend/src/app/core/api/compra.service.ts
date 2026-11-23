import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Pagina } from '../modelos/producto.modelos';
import {
  CompraDetalle,
  CompraResumen,
  GuardarCompra,
  ResultadoCompra,
} from '../modelos/compra.modelos';

/** Filtros del listado de compras. */
export interface FiltroCompras {
  proveedorId?: number | null;
  estado?: string | null;
  desde?: string | null;
  hasta?: string | null;
  pagina?: number;
  tamano?: number;
}

/**
 * Acceso a la API de compras.
 *
 * No hay `actualizar` ni `eliminar`: una compra movió stock y ocupa un
 * correlativo. Lo que hay es `anular`, que escribe los movimientos de vuelta.
 */
@Injectable({ providedIn: 'root' })
export class CompraService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/compras`;

  listar(filtro: FiltroCompras = {}): Observable<Pagina<CompraResumen>> {
    let params = new HttpParams();

    if (filtro.proveedorId != null) params = params.set('proveedorId', filtro.proveedorId);
    if (filtro.estado)              params = params.set('estado', filtro.estado);
    if (filtro.desde)               params = params.set('desde', filtro.desde);
    if (filtro.hasta)               params = params.set('hasta', filtro.hasta);
    if (filtro.pagina != null)      params = params.set('pagina', filtro.pagina);
    if (filtro.tamano != null)      params = params.set('tamano', filtro.tamano);

    return this.http.get<Pagina<CompraResumen>>(this.base, { params });
  }

  obtener(id: number): Observable<CompraDetalle> {
    return this.http.get<CompraDetalle>(`${this.base}/${id}`);
  }

  registrar(datos: GuardarCompra): Observable<ResultadoCompra> {
    return this.http.post<ResultadoCompra>(this.base, datos);
  }

  /** Devuelve el stock y deja el documento marcado. No borra nada. */
  anular(id: number): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/anular`, {});
  }
}
