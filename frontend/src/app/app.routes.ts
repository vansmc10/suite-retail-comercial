import { inject } from '@angular/core';
import { Router, Routes } from '@angular/router';

import { AuthService } from './core/auth/auth.service';
import { authGuard, invitadoGuard, zonaGuard } from './core/auth/auth.guard';

/** Para las páginas de la consola que viven fuera del layout. */
const soloSuperadmin = () =>
  inject(AuthService).esSuperadmin() || inject(Router).createUrlTree(['/inicio']);

/** La portada de cada quien: la consola SaaS o el tablero de su negocio. */
const portada = () => (inject(AuthService).esSuperadmin() ? 'admin/dashboard' : 'dashboard');

/**
 * Rutas de la aplicación.
 *
 * Cada módulo de negocio se carga en diferido: Angular descarga su código
 * solo cuando el usuario entra. Con 33 módulos previstos, esto evita que
 * el paquete inicial crezca sin control.
 */
export const routes: Routes = [
  {
    path: 'login',
    canActivate: [invitadoGuard],
    loadComponent: () => import('./paginas/login/login').then((m) => m.Login),
    title: 'Ingresar · Suite Retail',
  },
  // El ticket va fuera del layout: es una hoja para imprimir, sin menú.
  {
    path: 'admin/suscripciones/:id/ticket',
    canActivate: [authGuard, soloSuperadmin],
    loadComponent: () => import('./modulos/admin-empresas/ticket/ticket')
                           .then((m) => m.TicketSuscripcion),
    title: 'Ticket · Suite Retail',
  },
  {
    path: '',
    canActivate: [authGuard],
    canActivateChild: [zonaGuard],
    loadComponent: () => import('./layout/layout').then((m) => m.Layout),
    children: [
      // Consola del superadministrador del SaaS. El zonaGuard impide que un
      // usuario de empresa entre aquí y que el superadministrador entre en
      // los módulos de negocio.
      {
        path: 'admin/dashboard',
        loadComponent: () => import('./modulos/admin-dashboard/admin-dashboard')
                               .then((m) => m.AdminDashboard),
        title: 'Plataforma · Suite Retail',
      },
      {
        path: 'admin/empresas',
        loadChildren: () => import('./modulos/admin-empresas/admin-empresas.routes')
                              .then((m) => m.rutas),
      },
      {
        path: 'admin/planes',
        loadChildren: () => import('./modulos/admin-planes/admin-planes.routes')
                              .then((m) => m.rutas),
      },
      {
        path: 'admin/pagos',
        loadComponent: () => import('./modulos/admin-pagos/admin-pagos')
                               .then((m) => m.AdminPagos),
        title: 'Pagos · Suite Retail',
      },
      { path: 'admin', pathMatch: 'full', redirectTo: 'admin/dashboard' },
      {
        path: 'dashboard',
        loadComponent: () => import('./modulos/dashboard/dashboard').then((m) => m.Dashboard),
        title: 'Inicio · Suite Retail',
      },
      // El menú apunta a /dashboard. 'inicio' se mantiene redirigiendo para
      // que no se rompa ningún enlace guardado de la versión anterior.
      { path: 'inicio', pathMatch: 'full', redirectTo: portada },
      // Los módulos de negocio se agregan aquí, uno por línea.
      {
        path: 'productos',
        loadChildren: () => import('./modulos/productos/productos.routes')
                              .then((m) => m.rutas),
      },
      {
        path: 'categorias',
        loadChildren: () => import('./modulos/categorias/categorias.routes')
                              .then((m) => m.rutas),
      },
      // Ajustes es una sola pantalla y no un lista + formulario: no hay
      // nada que editar, así que se carga el componente directamente en
      // vez de un archivo de rutas con un solo hijo.
      {
        path: 'ajustes',
        loadComponent: () => import('./modulos/ajustes/ajustes').then((m) => m.Ajustes),
        title: 'Ajustes de inventario · Suite Retail',
      },
      {
        path: 'clientes',
        loadChildren: () => import('./modulos/clientes/clientes.routes')
                              .then((m) => m.rutas),
      },
      {
        path: 'compras',
        loadChildren: () => import('./modulos/compras/compras.routes')
                              .then((m) => m.rutas),
      },
      {
        path: 'proveedores',
        loadChildren: () => import('./modulos/proveedores/proveedores.routes')
                              .then((m) => m.rutas),
      },
      {
        path: 'ventas',
        loadChildren: () => import('./modulos/ventas/ventas.routes')
                              .then((m) => m.rutas),
      },
      // El kardex es solo consulta: una pantalla y ninguna acción.
      {
        path: 'kardex',
        loadComponent: () => import('./modulos/kardex/kardex').then((m) => m.Kardex),
        title: 'Kardex · Suite Retail',
      },
      { path: '', pathMatch: 'full', redirectTo: portada },
    ],
  },
  { path: '**', redirectTo: '' },
];
