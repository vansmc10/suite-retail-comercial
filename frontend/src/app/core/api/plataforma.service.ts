import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  GenerarSuscripcion,
  GuardarPlan,
  ModuloCatalogo,
  Pago,
  PlanDetalle,
  PlanResumen,
  RegistrarPago,
  ResumenPagos,
  Suscripcion,
  Tablero,
  Ticket,
} from '../modelos/plataforma.modelos';

/** Parte comercial de la consola SaaS: tablero, planes, suscripciones y pagos. */
@Injectable({ providedIn: 'root' })
export class PlataformaService {

  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/admin`;

  tablero(): Observable<Tablero> {
    return this.http.get<Tablero>(`${this.base}/dashboard`);
  }

  // ---------------------------------------------------------------- Planes

  planes(): Observable<PlanResumen[]> {
    return this.http.get<PlanResumen[]>(`${this.base}/planes`);
  }

  plan(id: number): Observable<PlanDetalle> {
    return this.http.get<PlanDetalle>(`${this.base}/planes/${id}`);
  }

  catalogoDeModulos(): Observable<ModuloCatalogo[]> {
    return this.http.get<ModuloCatalogo[]>(`${this.base}/planes/modulos`);
  }

  crearPlan(datos: GuardarPlan): Observable<PlanDetalle> {
    return this.http.post<PlanDetalle>(`${this.base}/planes`, datos);
  }

  actualizarPlan(id: number, datos: GuardarPlan): Observable<PlanDetalle> {
    return this.http.put<PlanDetalle>(`${this.base}/planes/${id}`, datos);
  }

  cambiarEstadoPlan(id: number, activo: boolean): Observable<PlanDetalle> {
    return this.http.patch<PlanDetalle>(`${this.base}/planes/${id}/estado`, { activo });
  }

  // --------------------------------------------------------- Suscripciones

  suscripciones(empresaId: number): Observable<Suscripcion[]> {
    return this.http.get<Suscripcion[]>(`${this.base}/empresas/${empresaId}/suscripciones`);
  }

  generarSuscripcion(empresaId: number, datos: GenerarSuscripcion): Observable<Ticket> {
    return this.http.post<Ticket>(`${this.base}/empresas/${empresaId}/suscripciones`, datos);
  }

  ticket(id: number): Observable<Ticket> {
    return this.http.get<Ticket>(`${this.base}/suscripciones/${id}/ticket`);
  }

  // ----------------------------------------------------------------- Pagos

  pagos(periodo = '', empresaId: number | null = null): Observable<Pago[]> {
    let params = new HttpParams();
    if (periodo) params = params.set('periodo', periodo);
    if (empresaId) params = params.set('empresaId', empresaId);
    return this.http.get<Pago[]>(`${this.base}/pagos`, { params });
  }

  resumenPagos(): Observable<ResumenPagos> {
    return this.http.get<ResumenPagos>(`${this.base}/pagos/resumen`);
  }

  registrarPago(datos: RegistrarPago): Observable<Pago> {
    return this.http.post<Pago>(`${this.base}/pagos`, datos);
  }

  anularPago(id: number, motivo: string): Observable<Pago> {
    return this.http.patch<Pago>(`${this.base}/pagos/${id}/anular`, { motivo });
  }
}
