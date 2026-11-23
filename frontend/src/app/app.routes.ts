import { Routes } from '@angular/router';

import { authGuard, invitadoGuard } from './core/auth/auth.guard';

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
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/layout').then((m) => m.Layout),
    children: [
      {
        path: 'dashboard',
        loadComponent: () => import('./modulos/dashboard/dashboard').then((m) => m.Dashboard),
        title: 'Inicio · Suite Retail',
      },
      // El menú apunta a /dashboard. 'inicio' se mantiene redirigiendo para
      // que no se rompa ningún enlace guardado de la versión anterior.
      { path: 'inicio', pathMatch: 'full', redirectTo: 'dashboard' },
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
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
    ],
  },
  { path: '**', redirectTo: '' },
];
