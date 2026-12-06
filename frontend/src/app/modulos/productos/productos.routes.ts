import { Routes } from '@angular/router';

/** Rutas del módulo de Productos. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaProductos),
    title: 'Productos · Suite Retail',
  },
  {
    path: 'nuevo',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioProducto),
    title: 'Nuevo producto · Suite Retail',
  },
  {
    path: ':id',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioProducto),
    title: 'Editar producto · Suite Retail',
  },
];
