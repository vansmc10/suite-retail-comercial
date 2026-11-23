/** Una fila del listado de categorías. */
export interface CategoriaResumen {
  id: number;
  nombre: string;
  descripcion: string | null;
  color: string;
  /** Cuántos productos la usan. Decide si se puede dar de baja. */
  productos: number;
  activo: boolean;
}

/** La ficha, para el formulario. */
export interface CategoriaDetalle {
  id: number;
  nombre: string;
  descripcion: string | null;
  color: string;
  activo: boolean;
}

/** Lo que se envía al crear o editar. */
export interface GuardarCategoria {
  nombre: string;
  descripcion: string | null;
  color: string;
  activo: boolean;
}

/**
 * Paleta de la aplicación.
 *
 * Es una lista cerrada y no un selector de color libre: con doce colores
 * escogidos para leerse sobre blanco, el listado conserva un aspecto
 * coherente por muchas categorías que cree cada negocio. Un selector libre
 * acaba, sin falta, en amarillo sobre blanco.
 */
export const COLORES = [
  { valor: '#10b981', nombre: 'Verde' },
  { valor: '#0ea5e9', nombre: 'Celeste' },
  { valor: '#3b82f6', nombre: 'Azul' },
  { valor: '#6366f1', nombre: 'Índigo' },
  { valor: '#a855f7', nombre: 'Morado' },
  { valor: '#ec4899', nombre: 'Rosa' },
  { valor: '#ef4444', nombre: 'Rojo' },
  { valor: '#f97316', nombre: 'Naranja' },
  { valor: '#f59e0b', nombre: 'Ámbar' },
  { valor: '#84cc16', nombre: 'Lima' },
  { valor: '#14b8a6', nombre: 'Turquesa' },
  { valor: '#64748b', nombre: 'Gris' },
] as const;
