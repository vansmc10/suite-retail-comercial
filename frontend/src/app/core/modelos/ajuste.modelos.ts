/**
 * Qué clase de ajuste se está haciendo.
 *
 * `CONTEO` es el caso real más frecuente: alguien cuenta el estante,
 * encuentra 37 donde el sistema dice 40, y lo que sabe es el número
 * contado — no la diferencia. La pantalla calcula el -3 para que no tenga
 * que hacerlo de cabeza.
 */
export type TipoAjuste = 'ENTRADA' | 'SALIDA' | 'CONTEO';

/** Lo que se envía al registrar un ajuste. */
export interface GuardarAjuste {
  tipo: TipoAjuste;
  productoId: number;
  /** Para ENTRADA y SALIDA es la diferencia; para CONTEO, lo contado. */
  cantidad: number;
  motivo: string;
  /** Opcional: si no va, el backend usa el almacén principal. */
  almacenId?: number | null;
}

/** Lo que devuelve el backend tras registrar el ajuste. */
export interface ResultadoAjuste {
  movimientoId: number;
  producto: string;
  stockAnterior: number;
  stockNuevo: number;
  /** Con signo: positiva entró, negativa salió. */
  diferencia: number;
}

/**
 * Una línea del historial.
 *
 * `tipo` viene del kardex y solo puede ser 'entrada' o 'salida': el kardex
 * no sabe de conteos, porque un conteo acaba siendo una entrada o una
 * salida según de qué lado cayó la diferencia. El motivo es lo que
 * distingue un ajuste de cualquier otro movimiento.
 */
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
