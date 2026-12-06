/** Qué clase de ajuste se está haciendo. */
export type TipoAjuste = 'ENTRADA' | 'SALIDA' | 'CONTEO';

/** Lo que se envía al registrar un ajuste. */
export interface GuardarAjuste {
  tipo: TipoAjuste;
  productoId: number;
  /** Para ENTRADA y SALIDA es la diferencia; para CONTEO, lo contado. */
  cantidad: number;
  motivo: string;
  /** Opcional. */
  almacenId?: number | null;
}

/** Lo que devuelve el backend tras registrar el ajuste. */
export interface ResultadoAjuste {
  movimientoId: number;
  producto: string;
  stockAnterior: number;
  stockNuevo: number;
  /** Con signo. */
  diferencia: number;
}

/** Una línea del historial. */
export interface MovimientoAjuste {
  id: number;
  fecha: string;
  tipo: 'entrada' | 'salida';
  motivo: string | null;
  cantidad: number;
  stockAnterior: number;
  stockNuevo: number;
  productoCodigo: string;
  productoNombre: string;
  unidad: string | null;
  almacen: string;
  usuario: string | null;
}
