package pe.suiteretail.pago;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Lo que entra y sale de la pantalla de pagos. */
public final class PagoDtos {

    private PagoDtos() { }

    public record Fila(Long id, Long empresaId, String empresa, String planNombre,
                       BigDecimal monto, String periodo, String metodoPago, LocalDate fecha,
                       String nota, Long suscripcionId, boolean anulado, String motivoAnulacion) {

        static Fila de(PagoRepository.FilaPago f) {
            return new Fila(f.getId(), f.getEmpresaId(), f.getEmpresa(), f.getPlanNombre(),
                            f.getMonto(), f.getPeriodo(), f.getMetodoPago(),
                            LocalDate.parse(f.getFecha()), f.getNota(), f.getSuscripcionId(),
                            f.getAnulado(), f.getMotivoAnulacion());
        }
    }

    public record Resumen(BigDecimal cobradoMes, BigDecimal totalHistorico, long registros) { }

    public record Registrar(
            @NotNull(message = "Elige la empresa que pagó.")
            Long empresaId,

            @NotNull(message = "Indica el monto.")
            @DecimalMin(value = "0.01", message = "El monto tiene que ser mayor que cero.")
            @Digits(integer = 8, fraction = 2, message = "El monto admite hasta 2 decimales.")
            BigDecimal monto,

            @NotBlank(message = "Indica el periodo que paga.")
            @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$",
                     message = "El periodo va como año-mes, por ejemplo 2026-07.")
            String periodo,

            @NotBlank(message = "Elige cómo pagó.")
            @Pattern(regexp = "transferencia|efectivo|tarjeta|yape_plin",
                     message = "El método debe ser transferencia, efectivo, tarjeta o Yape/Plin.")
            String metodoPago,

            @NotNull(message = "Indica la fecha en que se recibió el dinero.")
            @PastOrPresent(message = "La fecha del cobro no puede ser futura.")
            LocalDate fecha,

            @Size(max = 255, message = "La nota no puede pasar de 255 caracteres.")
            String nota) {
    }

    public record Anular(
            @NotBlank(message = "Escribe por qué se anula.")
            @Size(max = 255, message = "El motivo no puede pasar de 255 caracteres.")
            String motivo) {
    }
}
