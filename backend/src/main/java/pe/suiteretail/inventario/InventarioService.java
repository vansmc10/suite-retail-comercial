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

/** El único sitio del sistema que mueve stock. */
@Service
public class InventarioService {
    private final KardexRepository kardex;

    public InventarioService(KardexRepository kardex) {
        this.kardex = kardex;
    }

    /** Mueve stock y lo anota en el kardex. */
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

        int filas = kardex.aplicarDelta(almacenId, productoId, cantidad);

        if (filas == 0) {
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
