package pe.suiteretail.kardex;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Lo que sale del módulo de Kardex. */
public final class KardexDtos {
    private KardexDtos() { }

    /** Una línea del libro mayor de existencias. */
    public record Movimiento(
            Long id,
            OffsetDateTime fecha,
            String tipo,
            String origen,
            /** Etiqueta del origen para mostrar; se resuelve en el servicio. */
            String origenNombre,
            String referencia,
            BigDecimal cantidad,
            BigDecimal stockAnterior,
            BigDecimal stockNuevo,
            String productoCodigo,
            String productoNombre,
            String unidad,
            String almacen,
            String usuario) {
    }

    /** Una opción del desplegable de orígenes. */
    public record OpcionOrigen(String valor, String etiqueta) {
    }
}
