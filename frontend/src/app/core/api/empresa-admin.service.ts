import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  AltaEmpresa,
  Catalogos,
  EmpresaDetalleAdmin,
  EmpresaResumenAdmin,
  GuardarEmpresa,
  ModuloEmpresa,
  NuevoUsuario,
  UsuarioEmpresa,
} from '../modelos/empresa-admin.modelos';

/** Acceso a la consola del superadministrador: /api/admin/empresas. */
@Injectable({ providedIn: 'root' })
export class EmpresaAdminService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/admin/empresas`;

  catalogos(): Observable<Catalogos> {
    return this.http.get<Catalogos>(`${this.base}/catalogos`);
  }

  listar(texto = '', soloActivas = false): Observable<EmpresaResumenAdmin[]> {
    let params = new HttpParams();
    if (texto.trim()) params = params.set('texto', texto.trim());
    if (soloActivas)  params = params.set('activas', true);
    return this.http.get<EmpresaResumenAdmin[]>(this.base, { params });
  }

  obtener(id: number): Observable<EmpresaDetalleAdmin> {
    return this.http.get<EmpresaDetalleAdmin>(`${this.base}/${id}`);
  }

  crear(alta: AltaEmpresa): Observable<EmpresaDetalleAdmin> {
    return this.http.post<EmpresaDetalleAdmin>(this.base, alta);
  }

  actualizar(id: number, datos: GuardarEmpresa): Observable<EmpresaDetalleAdmin> {
    return this.http.put<EmpresaDetalleAdmin>(`${this.base}/${id}`, datos);
  }

  cambiarEstado(id: number, activo: boolean): Observable<EmpresaDetalleAdmin> {
    return this.http.patch<EmpresaDetalleAdmin>(`${this.base}/${id}/estado`, { activo });
  }

  modulos(id: number): Observable<ModuloEmpresa[]> {
    return this.http.get<ModuloEmpresa[]>(`${this.base}/${id}/modulos`);
  }

  grabarModulos(id: number, visibles: string[]): Observable<ModuloEmpresa[]> {
    return this.http.put<ModuloEmpresa[]>(`${this.base}/${id}/modulos`, { visibles });
  }

  segunRubro(id: number): Observable<ModuloEmpresa[]> {
    return this.http.post<ModuloEmpresa[]>(`${this.base}/${id}/modulos/segun-rubro`, {});
  }

  usuarios(id: number): Observable<UsuarioEmpresa[]> {
    return this.http.get<UsuarioEmpresa[]>(`${this.base}/${id}/usuarios`);
  }

  crearUsuario(id: number, datos: NuevoUsuario): Observable<UsuarioEmpresa> {
    return this.http.post<UsuarioEmpresa>(`${this.base}/${id}/usuarios`, datos);
  }

  cambiarClave(id: number, usuarioId: number, clave: string): Observable<void> {
    return this.http.put<void>(`${this.base}/${id}/usuarios/${usuarioId}/clave`, { clave });
  }

  cambiarEstadoUsuario(id: number, usuarioId: number, activo: boolean): Observable<UsuarioEmpresa> {
    return this.http.patch<UsuarioEmpresa>(
      `${this.base}/${id}/usuarios/${usuarioId}/estado`, { activo });
  }
}
