import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Credenciales, Perfil, RespuestaLogin } from '../modelos/auth.modelos';

const CLAVE_TOKEN = 'suite_retail_token';
const CLAVE_PERFIL = 'suite_retail_perfil';

/**
 * Sesión del usuario: token, perfil y empresa activa.
 *
 * <p>El token se guarda en localStorage para que la sesión sobreviva a un
 * refresco de página. Es una decisión consciente con una contrapartida: es
 * vulnerable a XSS. La alternativa segura son cookies httpOnly, que exigen
 * que backend y frontend compartan dominio y obligan a manejar CSRF. Si el
 * sistema va a manejar datos fiscales de terceros, conviene revisarlo antes
 * de salir a producción.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {

  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly _perfil = signal<Perfil | null>(this.leerPerfilGuardado());

  /** Perfil del usuario autenticado, o null si no hay sesión. */
  readonly perfil = this._perfil.asReadonly();
  readonly autenticado = computed(() => this._perfil() !== null);
  readonly empresa = computed(() => this._perfil()?.empresa ?? null);
  readonly esSuperadmin = computed(() => this._perfil()?.superadmin ?? false);

  login(credenciales: Credenciales): Observable<RespuestaLogin> {
    return this.http
      .post<RespuestaLogin>(`${environment.apiUrl}/auth/login`, credenciales)
      .pipe(tap((respuesta) => this.guardarSesion(respuesta)));
  }

  /**
   * Cierra la sesión y lleva al login.
   *
   * @param expirada true cuando la cierra el interceptor por un 401, para
   *                 que el login pueda avisar al usuario.
   */
  logout(expirada = false): void {
    localStorage.removeItem(CLAVE_TOKEN);
    localStorage.removeItem(CLAVE_PERFIL);
    this._perfil.set(null);
    this.router.navigate(['/login'], {
      queryParams: expirada ? { expirada: 1 } : undefined,
    });
  }

  token(): string | null {
    try {
      return localStorage.getItem(CLAVE_TOKEN);
    } catch {
      // Modo privado o almacenamiento bloqueado.
      return null;
    }
  }

  private guardarSesion(respuesta: RespuestaLogin): void {
    try {
      localStorage.setItem(CLAVE_TOKEN, respuesta.token);
      localStorage.setItem(CLAVE_PERFIL, JSON.stringify(respuesta.usuario));
    } catch {
      // Sin almacenamiento la sesión vive solo en memoria: se pierde al recargar.
    }
    this._perfil.set(respuesta.usuario);
  }

  private leerPerfilGuardado(): Perfil | null {
    try {
      const token = localStorage.getItem(CLAVE_TOKEN);
      const perfil = localStorage.getItem(CLAVE_PERFIL);
      if (!token || !perfil) {
        return null;
      }
      return JSON.parse(perfil) as Perfil;
    } catch {
      return null;
    }
  }
}
