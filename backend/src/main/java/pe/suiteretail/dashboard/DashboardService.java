package pe.suiteretail.dashboard;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Arma el resumen de la pantalla de inicio. */
@Service
public class DashboardService {
    /** Cuántos productos por reponer se listan. */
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

    /** Margen entre lo que costó el inventario y lo que se obtendría al venderlo. */
    private static BigDecimal margen(BigDecimal compra, BigDecimal venta) {
        if (compra == null || compra.signum() <= 0) {
            return null;
        }
        return venta.subtract(compra)
                .multiply(BigDecimal.valueOf(100))
                .divide(compra, 1, RoundingMode.HALF_UP);
    }

    /** Dos decimales. */
    private static BigDecimal redondear(BigDecimal valor) {
        return valor == null
                ? BigDecimal.ZERO
                : valor.setScale(2, RoundingMode.HALF_UP);
    }
}
