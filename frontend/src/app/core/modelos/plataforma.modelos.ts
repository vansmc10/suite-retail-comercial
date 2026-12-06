/**
 * Tipos de la parte comercial de la consola SaaS: planes, suscripciones,
 * pagos y tablero. Reflejan PlanDtos, SuscripcionDtos, PagoDtos y
 * PlataformaDtos del API.
 */

export type Ciclo = 'mensual' | 'trimestral' | 'semestral' | 'anual';
export type Unidad = 'dias' | 'meses' | 'anios';
export type TipoDescuento = 'monto' | 'porcentaje';
export type MetodoPago = 'transferencia' | 'efectivo' | 'tarjeta' | 'yape_plin';

export const CICLOS: { valor: Ciclo; nombre: string; meses: number }[] = [
  { valor: 'mensual',    nombre: 'Mensual',    meses: 1 },
  { valor: 'trimestral', nombre: 'Trimestral', meses: 3 },
  { valor: 'semestral',  nombre: 'Semestral',  meses: 6 },
  { valor: 'anual',      nombre: 'Anual',      meses: 12 },
];

export const METODOS: { valor: MetodoPago; nombre: string }[] = [
  { valor: 'transferencia', nombre: 'Transferencia' },
  { valor: 'efectivo',      nombre: 'Efectivo' },
  { valor: 'tarjeta',       nombre: 'Tarjeta' },
  { valor: 'yape_plin',     nombre: 'Yape / Plin' },
];

export function nombreDeMetodo(valor: string): string {
  return METODOS.find((m) => m.valor === valor)?.nombre ?? valor;
}

export function nombreDeCiclo(valor: string): string {
  return CICLOS.find((c) => c.valor === valor)?.nombre.toLowerCase() ?? valor;
}

// ------------------------------------------------------------------ Planes

export interface PlanResumen {
  id: number;
  nombre: string;
  slug: string;
  precio: number;
  ciclo: Ciclo;
  precioMensual: number;
  descripcion: string | null;
  maxUsuarios: number | null;
  orden: number;
  activo: boolean;
  modulos: number;
  empresas: number;
}

export interface PlanDetalle {
  id: number;
  nombre: string;
  slug: string;
  precio: number;
  ciclo: Ciclo;
  descripcion: string | null;
  maxUsuarios: number | null;
  orden: number;
  activo: boolean;
  modulos: string[];
}

export interface GuardarPlan {
  nombre: string;
  slug: string | null;
  precio: number;
  ciclo: Ciclo;
  descripcion: string | null;
  maxUsuarios: number | null;
  orden: number;
  activo: boolean;
  modulos: string[];
}

export interface ModuloCatalogo {
  slug: string;
  nombre: string;
  grupo: string;
  nucleo: boolean;
}

// ----------------------------------------------------------- Suscripciones

export interface GenerarSuscripcion {
  planId: number;
  duracion: number;
  unidad: Unidad;
  descuento: number;
  tipoDescuento: TipoDescuento;
  metodo: MetodoPago;
  nota: string | null;
}

export interface Suscripcion {
  id: number;
  /** SUS-000042 */
  numero: string;
  planNombre: string;
  /** Precio mensual del plan al contratar. */
  precioUnitario: number;
  duracion: number;
  unidad: Unidad;
  subtotal: number;
  /** El valor escrito: soles o porcentaje según tipoDescuento. */
  descuento: number;
  tipoDescuento: TipoDescuento;
  /** Lo descontado en soles. */
  descuentoMonto: number;
  total: number;
  fechaCompra: string;
  fechaInicio: string;
  fechaFin: string;
  metodo: string;
  nota: string | null;
}

export interface Ticket {
  suscripcion: Suscripcion;
  cliente: {
    id: number;
    razonSocial: string;
    nombreComercial: string | null;
    ruc: string | null;
    direccion: string | null;
    ciudad: string | null;
    email: string | null;
  };
}

// ------------------------------------------------------------------- Pagos

export interface Pago {
  id: number;
  empresaId: number;
  empresa: string;
  planNombre: string | null;
  monto: number;
  /** AAAA-MM */
  periodo: string;
  metodoPago: string;
  fecha: string;
  nota: string | null;
  suscripcionId: number | null;
  anulado: boolean;
  motivoAnulacion: string | null;
}

export interface ResumenPagos {
  cobradoMes: number;
  totalHistorico: number;
  registros: number;
}

export interface RegistrarPago {
  empresaId: number;
  monto: number;
  periodo: string;
  metodoPago: MetodoPago;
  fecha: string;
  nota: string | null;
}

// ------------------------------------------------------------------ Tablero

export interface Cantidad {
  etiqueta: string;
  cantidad: number;
}

export interface Tablero {
  empresas: number;
  activas: number;
  inactivas: number;
  vencidas: number;
  usuarios: number;
  mrr: number;
  cobradoMes: number;
  porPlan: Cantidad[];
  porRubro: Cantidad[];
  recientes: {
    id: number; nombre: string; rubro: string; plan: string | null;
    activo: boolean; usuarios: number; alta: string;
  }[];
  porVencer: { id: number; nombre: string; plan: string | null; vence: string; vencida: boolean }[];
  topVentas: { id: number; nombre: string; ventas: number; total: number }[];
}

// ------------------------------------------------------------------ Cálculo

/**
 * El mismo cálculo que hace el backend, para el resumen en vivo del
 * formulario. Lo que vale es lo que devuelve el servidor; esto solo anticipa.
 */
export function calcularSuscripcion(precioMensual: number, duracion: number, unidad: Unidad,
                                    descuento: number, tipo: TipoDescuento,
                                    venceAhora: string | null, hoy: string) {
  const redondear = (n: number) => Math.round(n * 100) / 100;
  const subtotal = redondear(
    unidad === 'anios' ? precioMensual * duracion * 12
    : unidad === 'dias' ? precioMensual * duracion / 30
    : precioMensual * duracion);
  const rebaja = redondear(tipo === 'porcentaje' ? subtotal * descuento / 100 : descuento);
  const inicio = venceAhora && venceAhora > hoy ? venceAhora : hoy;
  return {
    subtotal,
    rebaja,
    total: redondear(subtotal - rebaja),
    inicio,
    fin: sumar(inicio, duracion, unidad),
    descuentoInvalido: tipo === 'porcentaje' ? descuento > 100 : descuento > subtotal,
  };
}

/** Suma días, meses o años a una fecha AAAA-MM-DD, como java.time. */
function sumar(iso: string, cantidad: number, unidad: Unidad): string {
  const [a, m, d] = iso.split('-').map(Number);
  if (unidad === 'dias') {
    const f = new Date(Date.UTC(a, m - 1, d + cantidad));
    return f.toISOString().slice(0, 10);
  }
  const meses = unidad === 'anios' ? cantidad * 12 : cantidad;
  const total = (m - 1) + meses;
  const anio = a + Math.floor(total / 12);
  const mes = total % 12;
  // Como plusMonths: si el día no existe en el mes destino, el último del mes.
  const ultimo = new Date(Date.UTC(anio, mes + 1, 0)).getUTCDate();
  const f = new Date(Date.UTC(anio, mes, Math.min(d, ultimo)));
  return f.toISOString().slice(0, 10);
}

/** Hoy en hora local, AAAA-MM-DD. */
export function hoyIso(): string {
  const f = new Date();
  const mm = String(f.getMonth() + 1).padStart(2, '0');
  const dd = String(f.getDate()).padStart(2, '0');
  return `${f.getFullYear()}-${mm}-${dd}`;
}

/** 2026-12-31 → 31/12/2026. */
export function fechaCorta(iso: string | null): string {
  if (!iso) return '';
  const [a, m, d] = iso.slice(0, 10).split('-');
  return `${d}/${m}/${a}`;
}
