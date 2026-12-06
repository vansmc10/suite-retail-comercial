import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Credenciales, Perfil, RespuestaLogin } from '../modelos/auth.modelos';

const CLAVE_TOKEN = 'suite_retail_token';
const CLAVE_PERFIL = 'suite_retail_perfil';

/** Sesión del usuario. */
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

  /** Cierra la sesión y lleva al login. */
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
      return null;
    }
  }

  private guardarSesion(respuesta: RespuestaLogin): void {
    try {
      localStorage.setItem(CLAVE_TOKEN, respuesta.token);
      localStorage.setItem(CLAVE_PERFIL, JSON.stringify(respuesta.usuario));
    } catch {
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
