/** Una fila del listado de proveedores. */
export interface ProveedorResumen {
  id: number;
  tipoDocumento: string;
  numeroDocumento: string | null;
  razonSocial: string;
  contacto: string | null;
  telefono: string | null;
  email: string | null;
  activo: boolean;
}

/** La ficha completa, para el formulario. */
export interface ProveedorDetalle extends ProveedorResumen {
  direccion: string | null;
}

/** Lo que se envía al crear o editar. */
export interface GuardarProveedor {
  tipoDocumento: string;
  numeroDocumento: string | null;
  razonSocial: string;
  contacto: string | null;
  telefono: string | null;
  email: string | null;
  direccion: string | null;
  activo: boolean;
}

/** Opción del desplegable que usará Compras. */
export interface OpcionProveedor {
  id: number;
  etiqueta: string;
  numeroDocumento: string | null;
}

/**
 * Tipos de documento admitidos, con los dígitos que exige cada uno.
 *
 * `digitos` en null significa que no se valida la longitud: un carné de
 * extranjería o un documento extranjero no tienen un formato único.
 */
export const TIPOS_DOCUMENTO = [
  { valor: 'RUC',  nombre: 'RUC',                   digitos: 11 },
  { valor: 'DNI',  nombre: 'DNI',                   digitos: 8 },
  { valor: 'CE',   nombre: 'Carné de extranjería',  digitos: null },
  { valor: 'OTRO', nombre: 'Otro',                  digitos: null },
] as const;
