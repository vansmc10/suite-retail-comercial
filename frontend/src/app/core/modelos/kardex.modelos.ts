/**
 * Una línea del kardex: el libro mayor de existencias.
 *
 * `tipo` solo puede ser entrada o salida —  el kardex sabe de stock que sube
 * o que baja— y `origen` dice qué lo provocó. Esa pareja es lo que permite
 * responder «¿por qué cambió este stock?» sin ambigüedad.
 */
export interface MovimientoKardex {
  id: number;
  fecha: string;
  tipo: 'entrada' | 'salida';
  origen: string;
  /** Cómo se nombra el origen en pantalla. Lo resuelve el servidor. */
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

/** Filtros del kardex. Todos opcionales e independientes. */
export interface FiltroKardex {
  origen?: string | null;
  productoId?: number | null;
  /** Primer día incluido, en formato aaaa-mm-dd. */
  desde?: string | null;
  /** Último día incluido. El servidor lo trata como día completo. */
  hasta?: string | null;
  pagina?: number;
  tamano?: number;
}
