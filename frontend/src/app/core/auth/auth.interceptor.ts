import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { AuthService } from './auth.service';

/**
 * Agrega el token a cada llamada al API y cierra la sesión ante un 401.
 *
 * El 401 solo puede significar token vencido o inválido: el backend responde
 * 403 cuando el usuario está autenticado pero su rol no alcanza.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token();

  const peticion = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(peticion).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && auth.autenticado()) {
        auth.logout(true);
      }
      return throwError(() => error);
    }),
  );
};
