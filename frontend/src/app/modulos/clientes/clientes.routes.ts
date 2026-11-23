import { Routes } from '@angular/router';

/** Rutas del módulo de Clientes, cargadas en diferido. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaClientes),
    title: 'Clientes · Suite Retail',
  },
  {
    path: 'nuevo',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioCliente),
    title: 'Nuevo cliente · Suite Retail',
  },
  {
    path: ':id',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioCliente),
    title: 'Editar cliente · Suite Retail',
  },
];
