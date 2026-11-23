/** Una línea de la lista de reposición. */
export interface Reposicion {
  id: number;
  codigo: string;
  nombre: string;
  unidad: string | null;
  stock: number;
  stockMinimo: number;
}

/** El resumen de la pantalla de inicio. */
export interface ResumenInicio {
  productos: number;
  inactivos: number;
  categorias: number;
  porReponer: number;
  sinStock: number;
  /** Lo que costó el inventario que hay ahora. */
  valorCompra: number;
  /** Lo que se obtendría vendiéndolo todo. */
  valorVenta: number;
  /** Porcentaje entre ambos. Null cuando no hay inventario. */
  margenPotencial: number | null;
  sinCategoria: number;
  sinBarras: number;
  reposicion: Reposicion[];
}
