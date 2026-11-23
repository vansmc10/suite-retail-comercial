package pe.suiteretail.ajuste;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Lo que entra y sale del módulo de Ajustes de inventario. */
public final class AjusteDtos {

    private AjusteDtos() { }

    /**
     * Qué clase de ajuste se está haciendo.
     *
     * <p>{@code CONTEO} existe porque es el caso real más frecuente: alguien
     * cuenta el estante, encuentra 37 donde el sistema dice 40, y lo que
     * sabe es el número contado — no la diferencia. Pedirle que calcule el
     * -3 de cabeza es pedirle que se equivoque.
     */
    public enum Tipo {
        ENTRADA, SALIDA, CONTEO
    }

    /** Lo que llega al registrar un ajuste. */
    public record Guardar(
            @NotNull(message = "Indica si entra, sale o es un conteo.")
            Tipo tipo,

            @NotNull(message = "El producto es obligatorio.")
            Long productoId,

            /** Para ENTRADA y SALIDA es la diferencia; para CONTEO, lo contado. */
            @NotNull(message = "La cantidad es obligatoria.")
            @DecimalMin(value = "0.000", message = "La cantidad no puede ser negativa.")
            @Digits(integer = 11, fraction = 3,
                    message = "La cantidad admite como mucho tres decimales.")
            BigDecimal cantidad,

            // Cabe en movimientos_kardex.referencia, que es varchar(50). Es
            // obligatorio: un ajuste sin motivo es un descuadre sin explicar,
            // y dentro de seis meses nadie recordará por qué se hizo.
            @NotBlank(message = "Explica el motivo del ajuste.")
            @Size(max = 50, message = "El motivo no puede pasar de 50 caracteres.")
            String motivo,

            /** Opcional: si no llega, se usa el almacén principal. */
            Long almacenId) {
    }

    /** Una línea del historial de ajustes. */
    public record Movimiento(
            Long id,
            OffsetDateTime fecha,
            String tipo,
            String motivo,
            BigDecimal cantidad,
            BigDecimal stockAnterior,
            BigDecimal stockNuevo,
            String productoCodigo,
            String productoNombre,
            String unidad,
            String almacen,
            String usuario) {
    }

    /** Lo que se devuelve tras registrar un ajuste. */
    public record Resultado(
            Long movimientoId,
            String producto,
            BigDecimal stockAnterior,
            BigDecimal stockNuevo,
            BigDecimal diferencia) {
    }
}
