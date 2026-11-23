import { Routes } from '@angular/router';

/**
 * Rutas del módulo de Productos.
 *
 * Van en su propio archivo y se cargan en diferido desde app.routes.ts, de
 * modo que el código de este módulo solo se descarga cuando alguien entra.
 * Con 33 módulos previstos, es la diferencia entre un paquete inicial
 * razonable y uno que tarde en abrir.
 */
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
