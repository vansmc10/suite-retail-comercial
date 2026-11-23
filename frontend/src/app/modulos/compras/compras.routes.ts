import { Routes } from '@angular/router';

/** Rutas del módulo de Compras, cargadas en diferido. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaCompras),
    title: 'Compras · Suite Retail',
  },
  {
    path: 'nueva',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioCompra),
    title: 'Registrar compra · Suite Retail',
  },
  // Una compra no se edita, así que ':id' es la vista del documento y no
  // un formulario. Lo único que se puede hacer desde ahí es anularla.
  {
    path: ':id',
    loadComponent: () => import('./detalle/detalle').then((m) => m.DetalleCompra),
    title: 'Compra · Suite Retail',
  },
];
