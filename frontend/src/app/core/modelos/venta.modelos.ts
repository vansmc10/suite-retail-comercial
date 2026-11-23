/** Una fila del listado de ventas. */
export interface VentaResumen {
  id: number;
  serie: string;
  numero: number;
  /** Cómo se nombra el comprobante: B001-15. */
  referencia: string;
  tipoComprobante: 'ticket' | 'boleta' | 'factura';
  fecha: string;
  total: number;
  estado: 'pagada' | 'anulada';
  metodoPago: string;
  cliente: string;
  usuario: string | null;
  lineas: number;
}

/** Una línea ya guardada. */
export interface LineaVenta {
  id: number;
  productoId: number | null;
  codigo: string | null;
  descripcion: string;
  cantidad: number;
  precioUnitario: number;
  descuento: number;
  subtotal: number;
}

/** El comprobante completo. */
export interface VentaDetalle {
  id: number;
  referencia: string;
  tipoComprobante: 'ticket' | 'boleta' | 'factura';
  fecha: string;
  clienteId: number | null;
  clienteNombre: string | null;
  clienteTipoDoc: string | null;
  clienteDocumento: string | null;
  moneda: string;
  subtotal: number;
  igv: number;
  total: number;
  descuento: number;
  metodoPago: string;
  montoRecibido: number;
  vuelto: number;
  estado: 'pagada' | 'anulada';
  usuario: string | null;
  lineas: LineaVenta[];
}

/** Una línea de lo que se está cobrando. */
export interface LineaGuardarVenta {
  productoId: number;
  cantidad: number;
  descuento?: number;
}

/** Lo que se envía al registrar una venta. */
export interface GuardarVenta {
  clienteId: number | null;
  tipoComprobante: string;
  metodoPago: string;
  montoRecibido: number | null;
  /**
   * Identifica el intento, no la venta. Si llega repetida, el servidor
   * devuelve la venta ya registrada en vez de cobrar dos veces.
   */
  claveIdempotencia: string;
  lineas: LineaGuardarVenta[];
}

/** Lo que devuelve el backend al registrar. */
export interface ResultadoVenta {
  id: number;
  referencia: string;
  total: number;
  vuelto: number;
  lineas: number;
  /** El servidor reconoció la clave: no se cobró de nuevo. */
  repetida: boolean;
}

export const TIPOS_COMPROBANTE = [
  { valor: 'ticket',  nombre: 'Ticket',  exigeRuc: false },
  { valor: 'boleta',  nombre: 'Boleta',  exigeRuc: false },
  { valor: 'factura', nombre: 'Factura', exigeRuc: true },
] as const;

/** El crédito queda fuera hasta que exista cuentas por cobrar. */
export const METODOS_PAGO = [
  { valor: 'efectivo',      nombre: 'Efectivo' },
  { valor: 'tarjeta',       nombre: 'Tarjeta' },
  { valor: 'yape_plin',     nombre: 'Yape / Plin' },
  { valor: 'transferencia', nombre: 'Transferencia' },
] as const;
