import { Routes } from '@angular/router';

/** Rutas del módulo de Categorías, cargadas en diferido. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaCategorias),
    title: 'Categorías · Suite Retail',
  },
  {
    path: 'nueva',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioCategoria),
    title: 'Nueva categoría · Suite Retail',
  },
  {
    path: ':id',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioCategoria),
    title: 'Editar categoría · Suite Retail',
  },
];
