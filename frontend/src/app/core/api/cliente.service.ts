import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Pagina } from '../modelos/producto.modelos';
import {
  ClienteDetalle,
  ClienteResumen,
  GuardarCliente,
  OpcionCliente,
} from '../modelos/cliente.modelos';

/** Filtros del listado. Todos opcionales. */
export interface FiltroClientes {
  texto?: string;
  activos?: boolean | null;
  conCredito?: boolean | null;
  pagina?: number;
  tamano?: number;
  ordenarPor?: string;
  direccion?: 'asc' | 'desc';
}

/** Acceso a la API de clientes. */
@Injectable({ providedIn: 'root' })
export class ClienteService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/clientes`;

  listar(filtro: FiltroClientes = {}): Observable<Pagina<ClienteResumen>> {
    let params = new HttpParams();

    if (filtro.texto?.trim())   params = params.set('texto', filtro.texto.trim());
    if (filtro.activos != null) params = params.set('activos', filtro.activos);
    if (filtro.conCredito)      params = params.set('conCredito', true);
    if (filtro.pagina != null)  params = params.set('pagina', filtro.pagina);
    if (filtro.tamano != null)  params = params.set('tamano', filtro.tamano);
    if (filtro.ordenarPor)      params = params.set('ordenarPor', filtro.ordenarPor);
    if (filtro.direccion)       params = params.set('direccion', filtro.direccion);

    return this.http.get<Pagina<ClienteResumen>>(this.base, { params });
  }

  /** Lista plana de clientes activos, para desplegables. */
  opciones(): Observable<OpcionCliente[]> {
    return this.http.get<OpcionCliente[]>(`${this.base}/opciones`);
  }

  obtener(id: number): Observable<ClienteDetalle> {
    return this.http.get<ClienteDetalle>(`${this.base}/${id}`);
  }

  crear(datos: GuardarCliente): Observable<ClienteDetalle> {
    return this.http.post<ClienteDetalle>(this.base, datos);
  }

  actualizar(id: number, datos: GuardarCliente): Observable<ClienteDetalle> {
    return this.http.put<ClienteDetalle>(`${this.base}/${id}`, datos);
  }

  /** Baja lógica: sus ventas lo siguen nombrando. */
  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
