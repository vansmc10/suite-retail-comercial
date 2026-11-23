import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Pagina } from '../modelos/producto.modelos';
import {
  CategoriaDetalle,
  CategoriaResumen,
  GuardarCategoria,
} from '../modelos/categoria.modelos';

export interface FiltroCategorias {
  texto?: string;
  activas?: boolean | null;
  pagina?: number;
  tamano?: number;
}

/** Acceso a la API de categorías. Mismo patrón que ProductoService. */
@Injectable({ providedIn: 'root' })
export class CategoriaService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/categorias`;

  listar(filtro: FiltroCategorias = {}): Observable<Pagina<CategoriaResumen>> {
    let params = new HttpParams();
    if (filtro.texto?.trim())   params = params.set('texto', filtro.texto.trim());
    if (filtro.activas != null) params = params.set('activas', filtro.activas);
    if (filtro.pagina != null)  params = params.set('pagina', filtro.pagina);
    if (filtro.tamano != null)  params = params.set('tamano', filtro.tamano);

    return this.http.get<Pagina<CategoriaResumen>>(this.base, { params });
  }

  obtener(id: number): Observable<CategoriaDetalle> {
    return this.http.get<CategoriaDetalle>(`${this.base}/${id}`);
  }

  crear(datos: GuardarCategoria): Observable<CategoriaDetalle> {
    return this.http.post<CategoriaDetalle>(this.base, datos);
  }

  actualizar(id: number, datos: GuardarCategoria): Observable<CategoriaDetalle> {
    return this.http.put<CategoriaDetalle>(`${this.base}/${id}`, datos);
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
