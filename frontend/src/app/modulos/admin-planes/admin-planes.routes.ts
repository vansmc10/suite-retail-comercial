import { Routes } from '@angular/router';

/** Consola del superadministrador. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaPlanes),
    title: 'Planes · Suite Retail',
  },
  {
    path: 'nuevo',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioPlan),
    title: 'Nuevo plan · Suite Retail',
  },
  {
    path: ':id',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioPlan),
    title: 'Plan · Suite Retail',
  },
];
