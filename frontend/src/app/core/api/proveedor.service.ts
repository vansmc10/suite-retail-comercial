import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Pagina } from '../modelos/producto.modelos';
import {
  GuardarProveedor,
  OpcionProveedor,
  ProveedorDetalle,
  ProveedorResumen,
} from '../modelos/proveedor.modelos';

/** Filtros del listado. Todos opcionales. */
export interface FiltroProveedores {
  texto?: string;
  activos?: boolean | null;
  pagina?: number;
  tamano?: number;
  ordenarPor?: string;
  direccion?: 'asc' | 'desc';
}

/** Acceso a la API de proveedores. */
@Injectable({ providedIn: 'root' })
export class ProveedorService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/proveedores`;

  listar(filtro: FiltroProveedores = {}): Observable<Pagina<ProveedorResumen>> {
    let params = new HttpParams();

    if (filtro.texto?.trim())   params = params.set('texto', filtro.texto.trim());
    if (filtro.activos != null) params = params.set('activos', filtro.activos);
    if (filtro.pagina != null)  params = params.set('pagina', filtro.pagina);
    if (filtro.tamano != null)  params = params.set('tamano', filtro.tamano);
    if (filtro.ordenarPor)      params = params.set('ordenarPor', filtro.ordenarPor);
    if (filtro.direccion)       params = params.set('direccion', filtro.direccion);

    return this.http.get<Pagina<ProveedorResumen>>(this.base, { params });
  }

  /** Lista plana de proveedores activos, para desplegables. */
  opciones(): Observable<OpcionProveedor[]> {
    return this.http.get<OpcionProveedor[]>(`${this.base}/opciones`);
  }

  obtener(id: number): Observable<ProveedorDetalle> {
    return this.http.get<ProveedorDetalle>(`${this.base}/${id}`);
  }

  crear(datos: GuardarProveedor): Observable<ProveedorDetalle> {
    return this.http.post<ProveedorDetalle>(this.base, datos);
  }

  actualizar(id: number, datos: GuardarProveedor): Observable<ProveedorDetalle> {
    return this.http.put<ProveedorDetalle>(`${this.base}/${id}`, datos);
  }

  /** Baja lógica: sus compras siguen nombrándolo. */
  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
