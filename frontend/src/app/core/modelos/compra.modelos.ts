/** Una fila del listado de compras. */
export interface CompraResumen {
  id: number;
  serie: string;
  numero: number;
  /** Cómo se nombra el documento: C001-15. */
  referencia: string;
  tipoDocumento: string;
  documentoProveedor: string | null;
  fecha: string;
  total: number;
  estado: 'registrada' | 'anulada';
  proveedor: string | null;
  usuario: string | null;
  lineas: number;
}

/** Una línea ya guardada. */
export interface LineaCompra {
  id: number;
  productoId: number | null;
  codigo: string | null;
  descripcion: string;
  cantidad: number;
  costoUnitario: number;
  subtotal: number;
}

/** La compra completa, para la vista de detalle. */
export interface CompraDetalle {
  id: number;
  referencia: string;
  tipoDocumento: string;
  documentoProveedor: string | null;
  fecha: string;
  proveedorId: number | null;
  proveedor: string | null;
  moneda: string;
  subtotal: number;
  igv: number;
  total: number;
  estado: 'registrada' | 'anulada';
  observacion: string | null;
  lineas: LineaCompra[];
}

/** Una línea de lo que se está registrando. */
export interface LineaGuardar {
  productoId: number;
  cantidad: number;
  costoUnitario: number;
  /** Si va en true, el precio de compra del producto se actualiza. */
  actualizarPrecio?: boolean;
}

/** Lo que se envía al registrar una compra. */
export interface GuardarCompra {
  proveedorId: number | null;
  tipoDocumento: string;
  documentoProveedor: string | null;
  /** aaaa-mm-dd. Si no va, el servidor usa el instante actual. */
  fecha: string | null;
  observacion: string | null;
  /** Total impreso en la factura, si difiere por redondeo. */
  totalDocumento: number | null;
  lineas: LineaGuardar[];
}

/** Lo que devuelve el backend al registrar. */
export interface ResultadoCompra {
  id: number;
  referencia: string;
  total: number;
  lineas: number;
  preciosActualizados: number;
}

/**
 * Tipos de documento de compra.
 *
 * Los valores coinciden con los que acepta el backend; cambiar uno aquí sin
 * cambiarlo allá produce un 400 que no dice gran cosa.
 */
export const TIPOS_DOCUMENTO_COMPRA = [
  { valor: 'factura', nombre: 'Factura' },
  { valor: 'boleta',  nombre: 'Boleta' },
  { valor: 'nota',    nombre: 'Nota' },
  { valor: 'guia',    nombre: 'Guía de remisión' },
  { valor: 'otro',    nombre: 'Otro' },
] as const;
