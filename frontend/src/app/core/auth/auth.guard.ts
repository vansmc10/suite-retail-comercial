import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

/** Exige sesión abierta; si no, manda al login recordando a dónde iba. */
export const authGuard: CanActivateFn = (_ruta, estado) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.autenticado()) {
    return true;
  }

  return router.createUrlTree(['/login'], {
    queryParams: { destino: estado.url },
  });
};

/**
 * Separa las dos zonas de la aplicación.
 *
 * <p>La consola SaaS (/admin) es solo del superadministrador, y los módulos
 * de negocio son solo de los usuarios de una empresa: el superadministrador
 * no pertenece a ninguna. Si alguien entra en la zona que no le toca, se le
 * lleva a la suya en vez de mostrarle una pantalla que el backend le
 * negaría de todos modos.
 */
export const zonaGuard: CanActivateChildFn = (_ruta, estado) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const enConsola = estado.url === '/admin' || estado.url.startsWith('/admin/');

  if (auth.esSuperadmin()) {
    return enConsola ? true : router.createUrlTree(['/admin/empresas']);
  }
  return enConsola ? router.createUrlTree(['/dashboard']) : true;
};

/** Impide volver al login con la sesión abierta. */
export const invitadoGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  return auth.autenticado() ? router.createUrlTree(['/inicio']) : true;
};
