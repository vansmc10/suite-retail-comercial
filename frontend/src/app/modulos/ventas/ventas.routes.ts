import { Routes } from '@angular/router';

/** Rutas del módulo de Ventas, cargadas en diferido. */
export const rutas: Routes = [
  {
    path: '',
    loadComponent: () => import('./lista/lista').then((m) => m.ListaVentas),
    title: 'Ventas · Suite Retail',
  },
  {
    path: 'nueva',
    loadComponent: () => import('./formulario/formulario').then((m) => m.FormularioVenta),
    title: 'Nueva venta · Suite Retail',
  },
  // Una venta no se edita: ':id' es el comprobante, no un formulario.
  {
    path: ':id',
    loadComponent: () => import('./detalle/detalle').then((m) => m.DetalleVenta),
    title: 'Comprobante · Suite Retail',
  },
];
