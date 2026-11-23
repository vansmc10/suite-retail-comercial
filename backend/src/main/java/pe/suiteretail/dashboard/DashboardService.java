package pe.suiteretail.dashboard;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Arma el resumen de la pantalla de inicio.
 *
 * <p>Hoy todo sale del inventario, porque es lo único que existe. Cuando
 * entren Ventas y Caja, esta pantalla ganará lo que de verdad se mira cada
 * mañana —  cuánto se vendió ayer, qué hay en caja— y el inventario pasará a
 * un segundo plano. Mientras tanto no se inventan cifras de relleno: una
 * pantalla con números falsos es peor que una pantalla con pocos números.
 */
@Service
public class DashboardService {

    /** Cuántos productos por reponer se listan. Más de ocho ya no se leen. */
    private static final int MAXIMO_REPOSICION = 8;

    private final DashboardRepository consultas;

    public DashboardService(DashboardRepository consultas) {
        this.consultas = consultas;
    }

    @Transactional(readOnly = true)
    public DashboardDtos.Resumen resumen() {
        DashboardRepository.FilaResumen f = consultas.resumen();

        List<DashboardDtos.Reposicion> reposicion =
                consultas.porReponer(MAXIMO_REPOSICION).stream()
                        .map(DashboardDtos.Reposicion::de)
                        .toList();

        return new DashboardDtos.Resumen(
                f.getProductos(),
                f.getInactivos(),
                f.getCategorias(),
                f.getPorReponer(),
                f.getSinStock(),
                redondear(f.getValorCompra()),
                redondear(f.getValorVenta()),
                margen(f.getValorCompra(), f.getValorVenta()),
                f.getSinCategoria(),
                f.getSinBarras(),
                reposicion);
    }

    /**
     * Margen entre lo que costó el inventario y lo que se obtendría al
     * venderlo. Devuelve null sin inventario: un porcentaje sobre cero no
     * significa nada, y mostrar "0 %" haría creer que no se gana nada.
     */
    private static BigDecimal margen(BigDecimal compra, BigDecimal venta) {
        if (compra == null || compra.signum() <= 0) {
            return null;
        }
        return venta.subtract(compra)
                .multiply(BigDecimal.valueOf(100))
                .divide(compra, 1, RoundingMode.HALF_UP);
    }

    /** Dos decimales: son soles, no una medida científica. */
    private static BigDecimal redondear(BigDecimal valor) {
        return valor == null
                ? BigDecimal.ZERO
                : valor.setScale(2, RoundingMode.HALF_UP);
    }
}
