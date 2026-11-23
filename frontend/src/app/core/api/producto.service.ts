import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  GuardarProducto,
  Opcion,
  Pagina,
  ProductoDetalle,
  ProductoResumen,
} from '../modelos/producto.modelos';

/** Filtros del listado. Todos opcionales. */
export interface FiltroProductos {
  texto?: string;
  categoriaId?: number | null;
  activos?: boolean | null;
  bajoMinimo?: boolean | null;
  pagina?: number;
  tamano?: number;
  ordenarPor?: string;
  direccion?: 'asc' | 'desc';
}

/**
 * Acceso a la API de productos.
 *
 * El servicio no guarda estado: devuelve observables y cada pantalla decide
 * qué hacer con ellos. El estado de la lista (filtros, página en curso) vive
 * en el componente, que es quien lo necesita.
 */
@Injectable({ providedIn: 'root' })
export class ProductoService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/productos`;

  listar(filtro: FiltroProductos = {}): Observable<Pagina<ProductoResumen>> {
    let params = new HttpParams();

    // Solo se envía lo que tiene valor: así la URL queda legible y el
    // backend recibe null donde corresponde en vez de cadenas vacías.
    if (filtro.texto?.trim())        params = params.set('texto', filtro.texto.trim());
    if (filtro.categoriaId != null)  params = params.set('categoriaId', filtro.categoriaId);
    if (filtro.activos != null)      params = params.set('activos', filtro.activos);
    if (filtro.bajoMinimo)           params = params.set('bajoMinimo', true);
    if (filtro.pagina != null)       params = params.set('pagina', filtro.pagina);
    if (filtro.tamano != null)       params = params.set('tamano', filtro.tamano);
    if (filtro.ordenarPor)           params = params.set('ordenarPor', filtro.ordenarPor);
    if (filtro.direccion)            params = params.set('direccion', filtro.direccion);

    return this.http.get<Pagina<ProductoResumen>>(this.base, { params });
  }

  obtener(id: number): Observable<ProductoDetalle> {
    return this.http.get<ProductoDetalle>(`${this.base}/${id}`);
  }

  crear(datos: GuardarProducto): Observable<ProductoDetalle> {
    return this.http.post<ProductoDetalle>(this.base, datos);
  }

  actualizar(id: number, datos: GuardarProducto): Observable<ProductoDetalle> {
    return this.http.put<ProductoDetalle>(`${this.base}/${id}`, datos);
  }

  /** Baja lógica: el producto sigue existiendo para el histórico. */
  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  categorias(): Observable<Opcion[]> {
    return this.http.get<Opcion[]>(`${this.base}/categorias`);
  }

  unidades(): Observable<Opcion[]> {
    return this.http.get<Opcion[]>(`${this.base}/unidades`);
  }
}
