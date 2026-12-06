/** Una fila del listado de productos. */
export interface ProductoResumen {
  id: number;
  codigo: string;
  codigoBarras: string | null;
  nombre: string;
  categoria: string | null;
  unidad: string | null;
  /** Catálogo 03 de SUNAT. */
  unidadSunat: string | null;
  precioCompra: number;
  precioVenta: number;
  stock: number;
  /** Mínimo configurado. */
  stockMinimo: number;
  /** El stock llegó a su mínimo o por debajo. */
  bajoMinimo: boolean;
  /** Catálogo 07 de SUNAT. */
  tipoAfectacionIgv: string;
  activo: boolean;
}

/** La ficha completa, para el formulario. */
export interface ProductoDetalle {
  id: number;
  codigo: string;
  codigoBarras: string | null;
  nombre: string;
  descripcion: string | null;
  categoriaId: number | null;
  categoria: string | null;
  unidadId: number | null;
  unidad: string | null;
  proveedorId: number | null;
  precioCompra: number;
  precioVenta: number;
  stockMinimo: number;
  tipoAfectacionIgv: string;
  activo: boolean;
}

/** Lo que se envía al crear o editar. */
export interface GuardarProducto {
  codigo: string;
  codigoBarras: string | null;
  nombre: string;
  descripcion: string | null;
  categoriaId: number | null;
  unidadId: number | null;
  proveedorId: number | null;
  precioCompra: number;
  precioVenta: number;
  stockMinimo: number;
  tipoAfectacionIgv: string;
  activo: boolean;
}

/** Opción de un desplegable (categorías, unidades). */
export interface Opcion {
  id: number;
  etiqueta: string;
  codigoSunat: string | null;
}

/** Página de resultados tal como la devuelve Spring Data. */
export interface Pagina<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}

/** Catálogo 07 de SUNAT. */
export const AFECTACIONES_IGV = [
  { codigo: '10', nombre: 'Gravado' },
  { codigo: '20', nombre: 'Exonerado' },
  { codigo: '30', nombre: 'Inafecto' },
  { codigo: '21', nombre: 'Gratuito' },
] as const;

/** Unidades que se parten. */
const UNIDADES_FRACCIONABLES: ReadonlySet<string> = new Set([
  'KGM', 'GRM', 'TNE',
  'LTR', 'MLT', 'GLI',
  'MTR', 'CMT', 'MTK', 'MTQ',
]);

/** ¿Este producto se puede vender en fracciones?. */
export function admiteFraccion(producto: { unidadSunat: string | null }): boolean {
  return producto.unidadSunat != null
      && UNIDADES_FRACCIONABLES.has(producto.unidadSunat.toUpperCase());
}

/** Salto de las flechas del campo de cantidad. */
export function saltoDeCantidad(producto: { unidadSunat: string | null }): number {
  return admiteFraccion(producto) ? 0.001 : 1;
}
