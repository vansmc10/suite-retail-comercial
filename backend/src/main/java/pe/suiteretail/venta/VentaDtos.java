package pe.suiteretail.venta;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/** Lo que entra y sale del módulo de Ventas. */
public final class VentaDtos {
    private VentaDtos() { }

    /** Una línea de la venta que se está registrando. */
    public record LineaGuardar(
            @NotNull(message = "Cada línea necesita un producto.")
            Long productoId,

            @NotNull(message = "La cantidad es obligatoria.")
            @DecimalMin(value = "0.001", message = "La cantidad debe ser mayor que cero.")
            @Digits(integer = 11, fraction = 3,
                    message = "La cantidad admite como mucho tres decimales.")
            BigDecimal cantidad,

            /** Rebaja sobre esta línea, en dinero. */
            @DecimalMin(value = "0.00", message = "El descuento no puede ser negativo.")
            @Digits(integer = 12, fraction = 2,
                    message = "El descuento admite como mucho dos decimales.")
            BigDecimal descuento) {
    }

    /** Lo que llega al registrar una venta. */
    public record Guardar(
            Long clienteId,

            @Pattern(regexp = "ticket|boleta|factura",
                     message = "El comprobante debe ser ticket, boleta o factura.")
            String tipoComprobante,

            @Pattern(regexp = "efectivo|tarjeta|yape_plin|transferencia",
                     message = "Método de pago no admitido.")
            String metodoPago,

            /** Lo que puso el cliente. */
            @DecimalMin(value = "0.00", message = "El monto recibido no puede ser negativo.")
            BigDecimal montoRecibido,

            /** Identifica el intento, no la venta. */
            @Size(max = 64, message = "La clave no puede pasar de 64 caracteres.")
            String claveIdempotencia,

            @NotEmpty(message = "La venta necesita al menos una línea.")
            List<@Valid LineaGuardar> lineas) {
    }

    /** Una fila del listado. */
    public record Resumen(
            Long id,
            String serie,
            Long numero,
            String referencia,
            String tipoComprobante,
            OffsetDateTime fecha,
            BigDecimal total,
            String estado,
            String metodoPago,
            String cliente,
            String usuario,
            long lineas) {
    }

    /** Una línea, ya guardada. */
    public record Linea(
            Long id,
            Long productoId,
            String codigo,
            String descripcion,
            BigDecimal cantidad,
            BigDecimal precioUnitario,
            BigDecimal descuento,
            BigDecimal subtotal) {
        static Linea de(VentaDetalle d) {
            return new Linea(d.getId(), d.getProductoId(), d.getCodigo(),
                             d.getDescripcion(), d.getCantidad(),
                             d.getPrecioUnitario(), d.getDescuento(), d.getSubtotal());
        }
    }

    /** El comprobante completo. */
    public record Detalle(
            Long id,
            String referencia,
            String tipoComprobante,
            OffsetDateTime fecha,
            Long clienteId,
            String clienteNombre,
            String clienteTipoDoc,
            String clienteDocumento,
            String moneda,
            BigDecimal subtotal,
            BigDecimal igv,
            BigDecimal total,
            BigDecimal descuento,
            String metodoPago,
            BigDecimal montoRecibido,
            BigDecimal vuelto,
            String estado,
            String usuario,
            List<Linea> lineas) {
    }

    /** Lo que se devuelve al registrar. */
    public record Resultado(
            Long id,
            String referencia,
            BigDecimal total,
            BigDecimal vuelto,
            int lineas,
            boolean repetida) {
    }
}
