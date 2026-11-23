package pe.suiteretail.compra;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Lo que entra y sale del módulo de Compras. */
public final class CompraDtos {

    private CompraDtos() { }

    // ---------------------------------------------------------------- entrada

    /** Una línea de la compra que se está registrando. */
    public record LineaGuardar(
            @NotNull(message = "Cada línea necesita un producto.")
            Long productoId,

            @NotNull(message = "La cantidad es obligatoria.")
            @DecimalMin(value = "0.001", message = "La cantidad debe ser mayor que cero.")
            @Digits(integer = 11, fraction = 3,
                    message = "La cantidad admite como mucho tres decimales.")
            BigDecimal cantidad,

            @NotNull(message = "El costo unitario es obligatorio.")
            @DecimalMin(value = "0.0000", message = "El costo no puede ser negativo.")
            @Digits(integer = 10, fraction = 4,
                    message = "El costo admite como mucho cuatro decimales.")
            BigDecimal costoUnitario,

            /**
             * Si llega en {@code true}, el precio de compra del producto se
             * actualiza con este costo. Es una casilla por línea y no un
             * automatismo: un costo mal tecleado corrompería el margen del
             * producto sin que nadie se enterase.
             */
            Boolean actualizarPrecio) {
    }

    /** Lo que llega al registrar una compra. */
    public record Guardar(
            Long proveedorId,

            @Pattern(regexp = "factura|boleta|nota|guia|otro",
                     message = "Tipo de documento no reconocido.")
            String tipoDocumento,

            @Size(max = 30, message = "El documento del proveedor no puede pasar de 30 caracteres.")
            String documentoProveedor,

            /** Si no llega, se toma la fecha de hoy. */
            LocalDate fecha,

            @Size(max = 255, message = "La observación no puede pasar de 255 caracteres.")
            String observacion,

            /**
             * Total impreso en el documento del proveedor.
             *
             * <p>Opcional. Si llega y difiere del calculado por un redondeo,
             * manda este y el IGV se ajusta para que las tres cifras cuadren.
             * Una diferencia grande no es un redondeo y se rechaza.
             */
            @DecimalMin(value = "0.00", message = "El total no puede ser negativo.")
            BigDecimal totalDocumento,

            @NotEmpty(message = "La compra necesita al menos una línea.")
            List<@Valid LineaGuardar> lineas) {
    }

    // ---------------------------------------------------------------- salida

    /** Una fila del listado. */
    public record Resumen(
            Long id,
            String serie,
            Long numero,
            String referencia,
            String tipoDocumento,
            String documentoProveedor,
            OffsetDateTime fecha,
            BigDecimal total,
            String estado,
            String proveedor,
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
            BigDecimal costoUnitario,
            BigDecimal subtotal) {

        static Linea de(CompraDetalle d) {
            return new Linea(d.getId(), d.getProductoId(), d.getCodigo(),
                             d.getDescripcion(), d.getCantidad(),
                             d.getCostoUnitario(), d.getSubtotal());
        }
    }

    /** La compra completa, con su detalle. */
    public record Detalle(
            Long id,
            String referencia,
            String tipoDocumento,
            String documentoProveedor,
            OffsetDateTime fecha,
            Long proveedorId,
            String proveedor,
            String moneda,
            BigDecimal subtotal,
            BigDecimal igv,
            BigDecimal total,
            String estado,
            String observacion,
            List<Linea> lineas) {
    }

    /**
     * Lo que se devuelve al registrar.
     *
     * <p>Lleva cuántos productos cambiaron de precio de compra, porque es la
     * consecuencia menos evidente de la operación y conviene decirla.
     */
    public record Resultado(
            Long id,
            String referencia,
            BigDecimal total,
            int lineas,
            int preciosActualizados) {
    }
}
