import { Routes } from '@angular/router';

/** Rutas del módulo de Proveedores, cargadas en diferido. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaProveedores),
    title: 'Proveedores · Suite Retail',
  },
  {
    path: 'nuevo',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioProveedor),
    title: 'Nuevo proveedor · Suite Retail',
  },
  {
    path: ':id',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioProveedor),
    title: 'Editar proveedor · Suite Retail',
  },
];
