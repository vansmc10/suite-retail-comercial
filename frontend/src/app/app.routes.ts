import { inject } from '@angular/core';
import { Router, Routes } from '@angular/router';

import { AuthService } from './core/auth/auth.service';
import { authGuard, invitadoGuard, zonaGuard } from './core/auth/auth.guard';

/** Para las páginas de la consola que viven fuera del layout. */
const soloSuperadmin = () =>
  inject(AuthService).esSuperadmin() || inject(Router).createUrlTree(['/inicio']);

/** La portada de cada quien. */
const portada = () => (inject(AuthService).esSuperadmin() ? 'admin/dashboard' : 'dashboard');

/** Rutas de la aplicación. */
export const routes: Routes = [
  {
    path: 'login',
    canActivate: [invitadoGuard],
    loadComponent: () => import('./paginas/login/login').then((m) => m.Login),
    title: 'Ingresar · Suite Retail',
  },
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
      { path: 'inicio', pathMatch: 'full', redirectTo: portada },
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
