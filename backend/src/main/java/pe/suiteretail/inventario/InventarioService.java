package pe.suiteretail.inventario;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.security.UsuarioAutenticado;
import pe.suiteretail.tenant.TenantContext;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/**
 * El único sitio del sistema que mueve stock.
 *
 * <p><b>Ningún otro servicio debe escribir en {@code almacen_producto}.</b>
 * Ventas, Compras, Devoluciones, Traslados y Ajustes pasan todos por aquí,
 * cambiando únicamente el {@link Origen} y la referencia al documento que lo
 * provocó. Esa es la regla que mantiene el kardex completo: si alguien mueve
 * stock por su cuenta, el libro mayor deja de explicar el stock actual y
 * nadie puede saber en qué momento se descuadró.
 *
 * <p>Cada movimiento hace dos cosas en la misma transacción: cambia el stock
 * y escribe su línea de kardex. O las dos, o ninguna.
 */
@Service
public class InventarioService {

    private final KardexRepository kardex;

    public InventarioService(KardexRepository kardex) {
        this.kardex = kardex;
    }

    /**
     * Mueve stock y lo anota en el kardex.
     *
     * @param cantidad con signo: positiva entra, negativa sale. Nunca cero.
     * @param referencia texto corto que explica el movimiento: el motivo de
     *                   un ajuste, el número de una factura
     * @param referenciaId id del documento que lo provocó, si existe
     * @param costoUnitario costo de la unidad, cuando se conoce (compras)
     * @return la línea de kardex recién escrita
     */
    @Transactional
    public MovimientoKardex mover(Long almacenId,
                                  Long productoId,
                                  BigDecimal cantidad,
                                  Origen origen,
                                  String referencia,
                                  Long referenciaId,
                                  BigDecimal costoUnitario) {

        if (cantidad == null || cantidad.signum() == 0) {
            throw new ReglaNegocioException("La cantidad del movimiento no puede ser cero.");
        }

        kardex.asegurarFilaDeStock(almacenId, productoId);

        // El UPDATE lleva la condición de no-negativo en su propio WHERE, así
        // que un movimiento imposible no afecta a ninguna fila en vez de
        // hacer saltar el CHECK. Ver aplicarDelta: una restricción violada
        // aborta la transacción y después ya no se puede ni consultar el
        // stock para explicar qué pasó.
        int filas = kardex.aplicarDelta(almacenId, productoId, cantidad);

        if (filas == 0) {
            // No se tocó la fila: o no existe, o el resultado no cabía. La
            // transacción sigue sana, así que se puede preguntar cuál de las
            // dos cosas fue.
            BigDecimal disponible = kardex.stockDe(almacenId, productoId).orElse(null);

            if (disponible == null) {
                throw new ReglaNegocioException(
                        "No se encontró el producto en ese almacén.");
            }
            throw new ReglaNegocioException(
                    "No hay stock suficiente: se intentó sacar "
                    + cantidad.abs().stripTrailingZeros().toPlainString()
                    + " y solo hay " + disponible.stripTrailingZeros().toPlainString() + ".");
        }

        // Lectura dentro de la misma transacción, con la fila ya bloqueada
        // por el UPDATE de arriba: ninguna otra venta puede meterse aquí.
        BigDecimal stockNuevo = kardex.stockDe(almacenId, productoId)
                .orElseThrow(() -> new IllegalStateException(
                        "La fila de stock desapareció tras actualizarla."));
        BigDecimal stockAnterior = stockNuevo.subtract(cantidad);
        String tipo = cantidad.signum() > 0 ? "entrada" : "salida";

        return kardex.save(MovimientoKardex.registrar(
                TenantContext.empresaId(),
                almacenId,
                productoId,
                usuarioActual(),
                tipo,
                origen,
                referencia,
                referenciaId,
                cantidad.abs(),
                stockAnterior,
                stockNuevo,
                costoUnitario,
                OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS)));
    }

    /** Atajo para los movimientos que no llevan costo. */
    @Transactional
    public MovimientoKardex mover(Long almacenId, Long productoId, BigDecimal cantidad,
                                  Origen origen, String referencia, Long referenciaId) {
        return mover(almacenId, productoId, cantidad, origen, referencia, referenciaId, null);
    }

    private static Long usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            return u.id();
        }
        return null;
    }
}
