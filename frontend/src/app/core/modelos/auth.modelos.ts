/** Tipos del contrato con el backend. Reflejan RespuestaLogin del API. */

export interface EmpresaResumen {
  id: number;
  razonSocial: string;
  nombreComercial?: string;
  moneda: string;
  simboloMoneda: string;
  colorMarca: string;
  igv: number;
}

export interface Perfil {
  id: number;
  nombre: string;
  email: string;
  cargo?: string;
  rol?: string;
  superadmin: boolean;
  empresa?: EmpresaResumen;
}

export interface RespuestaLogin {
  token: string;
  expiraEnSegundos: number;
  usuario: Perfil;
}

export interface Credenciales {
  email: string;
  password: string;
}

/** Error uniforme del backend (RFC 7807). */
export interface ProblemDetail {
  title?: string;
  detail?: string;
  status?: number;
  errores?: Record<string, string>;
  referencia?: string;
}
