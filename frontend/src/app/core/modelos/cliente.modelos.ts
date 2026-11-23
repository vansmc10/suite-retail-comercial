/** Una fila del listado de clientes. */
export interface ClienteResumen {
  id: number;
  tipoDocumento: string;
  numeroDocumento: string | null;
  nombre: string;
  telefono: string | null;
  email: string | null;
  /** Cuánto se le fía. Cero significa que solo compra al contado. */
  creditoLimite: number;
  activo: boolean;
}

/** La ficha completa, para el formulario. */
export interface ClienteDetalle extends ClienteResumen {
  direccion: string | null;
}

/** Lo que se envía al crear o editar. */
export interface GuardarCliente {
  tipoDocumento: string;
  numeroDocumento: string | null;
  nombre: string;
  telefono: string | null;
  email: string | null;
  direccion: string | null;
  creditoLimite: number;
  activo: boolean;
}

/** Opción del desplegable que usará Ventas. */
export interface OpcionCliente {
  id: number;
  etiqueta: string;
  numeroDocumento: string | null;
  creditoLimite: number;
}

/**
 * Documentos admitidos, con los dígitos que exige cada uno.
 *
 * `digitos` en null significa que no se valida la longitud: un carné de
 * extranjería o un pasaporte no tienen un formato único, y exigirles uno
 * sería inventarse una regla y rechazar documentos legítimos.
 */
export const TIPOS_DOCUMENTO_CLIENTE = [
  { valor: 'DNI',       nombre: 'DNI',                  digitos: 8 },
  { valor: 'RUC',       nombre: 'RUC',                  digitos: 11 },
  { valor: 'CE',        nombre: 'Carné de extranjería', digitos: null },
  { valor: 'PASAPORTE', nombre: 'Pasaporte',            digitos: null },
  { valor: 'OTRO',      nombre: 'Otro',                 digitos: null },
] as const;
