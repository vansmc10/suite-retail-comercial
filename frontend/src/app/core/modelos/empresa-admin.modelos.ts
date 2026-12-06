/**
 * Tipos de la consola del superadministrador. Reflejan EmpresaDtos del API.
 */

export interface Rubro {
  id: number;
  nombre: string;
  slug: string;
}

export interface Plan {
  id: number;
  nombre: string;
  slug: string;
  precio: number;
  ciclo: string;
  /** null significa sin límite. */
  maxUsuarios: number | null;
}

export interface Catalogos {
  rubros: Rubro[];
  planes: Plan[];
}

/** Una fila del listado de empresas. */
export interface EmpresaResumenAdmin {
  id: number;
  razonSocial: string;
  nombreComercial: string | null;
  ruc: string | null;
  rubro: string;
  plan: string | null;
  /** Para sugerir el monto de un cobro. */
  planPrecioMensual: number | null;
  activo: boolean;
  /** AAAA-MM-DD, o null si no vence. */
  fechaVencimiento: string | null;
  suscripcionVencida: boolean;
  usuarios: number;
}

export interface EmpresaDetalleAdmin {
  id: number;
  razonSocial: string;
  nombreComercial: string | null;
  ruc: string | null;
  rubroId: number;
  rubro: string | null;
  planId: number | null;
  plan: string | null;
  maxUsuarios: number | null;
  direccion: string | null;
  ciudad: string | null;
  telefono: string | null;
  email: string | null;
  activo: boolean;
  fechaVencimiento: string | null;
}

/** Datos de la empresa al crearla o editarla. */
export interface GuardarEmpresa {
  razonSocial: string;
  nombreComercial: string | null;
  ruc: string | null;
  rubroId: number;
  planId: number;
  direccion: string | null;
  ciudad: string | null;
  telefono: string | null;
  email: string | null;
  fechaVencimiento: string | null;
}

export interface AltaEmpresa {
  empresa: GuardarEmpresa;
  administrador: { nombre: string; email: string; clave: string };
}

/** Un módulo opcional, visto desde una empresa. */
export interface ModuloEmpresa {
  slug: string;
  nombre: string;
  grupo: string;
  /** Entra en el plan contratado. Si no, no se puede mostrar. */
  enPlan: boolean;
  /** El rubro lo trae por defecto. */
  porRubro: boolean;
  /** Hay una selección manual que manda sobre el rubro. */
  manual: boolean;
  /** Lo que la empresa ve de verdad en su menú. */
  visible: boolean;
}

export interface UsuarioEmpresa {
  id: number;
  nombre: string;
  email: string;
  cargo: string | null;
  rol: string | null;
  rolNombre: string | null;
  activo: boolean;
  /** AAAA-MM-DDTHH:MM en hora de Lima, o null si nunca entró. */
  ultimoAcceso: string | null;
}

export interface NuevoUsuario {
  nombre: string;
  email: string;
  rol: 'administrador' | 'cajero' | 'almacenero';
  cargo: string | null;
  clave: string;
}

/** Roles de sistema que se pueden asignar desde la consola. */
export const ROLES_ASIGNABLES = [
  { valor: 'administrador', nombre: 'Administrador', ayuda: 'Acceso total dentro de su empresa.' },
  { valor: 'cajero',        nombre: 'Cajero',        ayuda: 'Punto de venta, ventas, caja y clientes.' },
  { valor: 'almacenero',    nombre: 'Almacenero',    ayuda: 'Inventario, compras y proveedores.' },
] as const;
