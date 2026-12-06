/** Una línea del kardex. */
export interface MovimientoKardex {
  id: number;
  fecha: string;
  tipo: 'entrada' | 'salida';
  origen: string;
  /** Cómo se nombra el origen en pantalla. */
  origenNombre: string;
  referencia: string | null;
  cantidad: number;
  stockAnterior: number;
  stockNuevo: number;
  productoCodigo: string;
  productoNombre: string;
  unidad: string | null;
  almacen: string;
  usuario: string | null;
}

/** Una opción del desplegable de orígenes. */
export interface OpcionOrigen {
  valor: string;
  etiqueta: string;
}

/** Filtros del kardex. */
export interface FiltroKardex {
  origen?: string | null;
  productoId?: number | null;
  /** Primer día incluido, en formato aaaa-mm-dd. */
  desde?: string | null;
  /** Último día incluido. */
  hasta?: string | null;
  pagina?: number;
  tamano?: number;
}
