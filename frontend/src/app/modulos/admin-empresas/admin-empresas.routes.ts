import { Routes } from '@angular/router';

/** Consola del superadministrador: empresas cliente, cargada en diferido. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaEmpresas),
    title: 'Empresas cliente · Suite Retail',
  },
  {
    path: 'nueva',
    loadComponent: () => import('./alta/alta').then((m) => m.AltaEmpresaPagina),
    title: 'Nueva empresa · Suite Retail',
  },
  {
    path: ':id',
    loadComponent: () => import('./ficha/ficha').then((m) => m.FichaEmpresa),
    title: 'Empresa · Suite Retail',
  },
];
