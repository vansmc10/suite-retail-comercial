/** Una fila del listado de productos. */
export interface ProductoResumen {
  id: number;
  codigo: string;
  codigoBarras: string | null;
  nombre: string;
  categoria: string | null;
  unidad: string | null;
  /** Catálogo 03 de SUNAT: NIU, KGM, LTR… Dice si la cantidad se fracciona. */
  unidadSunat: string | null;
  precioCompra: number;
  precioVenta: number;
  stock: number;
  /** Mínimo configurado. Se muestra junto al stock: "6 / 25" dice de un
      vistazo cuánto falta, que es lo que se va a comprar. */
  stockMinimo: number;
  /** El stock llegó a su mínimo o por debajo: toca reponer. */
  bajoMinimo: boolean;
  /** Catálogo 07 de SUNAT. Compras lo usa para calcular el IGV en vivo. */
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

/**
 * Catálogo 07 de SUNAT. No es una lista decorativa: este código viaja en el
 * XML de la factura electrónica y determina cómo se calcula el IGV.
 */
export const AFECTACIONES_IGV = [
  { codigo: '10', nombre: 'Gravado' },
  { codigo: '20', nombre: 'Exonerado' },
  { codigo: '30', nombre: 'Inafecto' },
  { codigo: '21', nombre: 'Gratuito' },
] as const;

/**
 * Unidades que se parten.
 *
 * <p>Medio kilo de queso es media venta normal; media lata de leche no
 * existe. Solo estas admiten fracciones; cualquier otra —  y la que venga
 * sin unidad asignada— cuenta de uno en uno, que es el caso común en un
 * minimarket.
 *
 * <p>Son códigos del catálogo 03 de SUNAT, no la abreviatura que escribe
 * el usuario: «KG» y «Kg.» son el mismo KGM, y la abreviatura la puede
 * teclear como quiera.
 */
const UNIDADES_FRACCIONABLES: ReadonlySet<string> = new Set([
  'KGM', 'GRM', 'TNE',          // peso
  'LTR', 'MLT', 'GLI',          // volumen
  'MTR', 'CMT', 'MTK', 'MTQ',   // longitud, área, volumen
]);

/** ¿Este producto se puede vender en fracciones? */
export function admiteFraccion(producto: { unidadSunat: string | null }): boolean {
  return producto.unidadSunat != null
      && UNIDADES_FRACCIONABLES.has(producto.unidadSunat.toUpperCase());
}

/**
 * Salto de las flechas del campo de cantidad.
 *
 * <p>Ojo con el `min` que acompañe a esto: en HTML el escalón no se cuenta
 * desde cero sino desde el `min`, así que `min="0.001"` con `step="1"` da
 * la serie 0.001, 1.001, 2.001… El `min` tiene que ser múltiplo del salto.
 */
export function saltoDeCantidad(producto: { unidadSunat: string | null }): number {
  return admiteFraccion(producto) ? 0.001 : 1;
}
