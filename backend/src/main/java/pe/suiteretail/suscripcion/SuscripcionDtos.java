package pe.suiteretail.suscripcion;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pe.suiteretail.empresa.Empresa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Lo que entra y sale al cobrar una suscripción. */
public final class SuscripcionDtos {

    private SuscripcionDtos() { }

    /** Métodos de cobro que acepta la plataforma. */
    public static final String METODOS = "transferencia|efectivo|tarjeta|yape_plin";

    public record Generar(
            @NotNull(message = "Elige el plan que contrata.")
            Long planId,

            @NotNull(message = "Indica la duración.")
            @Min(value = 1, message = "La duración es al menos 1.")
            @Max(value = 366, message = "La duración no puede pasar de 366.")
            Integer duracion,

            @NotBlank(message = "Elige la unidad de la duración.")
            @Pattern(regexp = "dias|meses|anios", message = "La unidad debe ser días, meses o años.")
            String unidad,

            @NotNull(message = "Indica el descuento, aunque sea 0.")
            @DecimalMin(value = "0.00", message = "El descuento no puede ser negativo.")
            @Digits(integer = 8, fraction = 2, message = "El descuento admite hasta 2 decimales.")
            BigDecimal descuento,

            @NotBlank(message = "Elige el tipo de descuento.")
            @Pattern(regexp = "monto|porcentaje", message = "El descuento es un monto o un porcentaje.")
            String tipoDescuento,

            @NotBlank(message = "Elige cómo pagó.")
            @Pattern(regexp = METODOS,
                     message = "El método debe ser transferencia, efectivo, tarjeta o Yape/Plin.")
            String metodo,

            @Size(max = 255, message = "La nota no puede pasar de 255 caracteres.")
            String nota) {
    }

    /** Una suscripción emitida, para el historial y el ticket. */
    public record Vista(
            Long id,
            String numero,
            String planNombre,
            BigDecimal precioUnitario,
            int duracion,
            String unidad,
            BigDecimal subtotal,
            BigDecimal descuento,
            String tipoDescuento,
            BigDecimal descuentoMonto,
            BigDecimal total,
            OffsetDateTime fechaCompra,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String metodo,
            String nota) {

        static Vista de(Suscripcion s) {
            return new Vista(s.getId(), numero(s.getId()), s.getPlanNombre(), s.getPrecioUnitario(),
                             s.getDuracion(), s.getUnidad(), s.getSubtotal(), s.getDescuento(),
                             s.getTipoDescuento(), s.getSubtotal().subtract(s.getTotal()),
                             s.getTotal(), s.getFechaCompra(), s.getFechaInicio(),
                             s.getFechaFin(), s.getMetodo(), s.getNota());
        }

        /** Número correlativo del ticket: SUS-000042. */
        static String numero(Long id) {
            return "SUS-%06d".formatted(id);
        }
    }

    /** Datos del cliente que salen impresos en el ticket. */
    public record Cliente(Long id, String razonSocial, String nombreComercial, String ruc,
                          String direccion, String ciudad, String email) {
        static Cliente de(Empresa e) {
            return new Cliente(e.getId(), e.getRazonSocial(), e.getNombreComercial(), e.getRuc(),
                               e.getDireccion(), e.getCiudad(), e.getEmail());
        }
    }

    public record Ticket(Vista suscripcion, Cliente cliente) { }
}
