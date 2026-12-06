package pe.suiteretail.dashboard;

import java.math.BigDecimal;
import java.util.List;

/** Lo que devuelve la pantalla de inicio. */
public final class DashboardDtos {
    private DashboardDtos() { }

    /** El resumen completo. */
    public record Resumen(
            long productos,
            long inactivos,
            long categorias,
            long porReponer,
            long sinStock,
            BigDecimal valorCompra,
            BigDecimal valorVenta,
            BigDecimal margenPotencial,
            long sinCategoria,
            long sinBarras,
            List<Reposicion> reposicion) {
    }

    /** Una línea de la lista de reposición. */
    public record Reposicion(
            Long id,
            String codigo,
            String nombre,
            String unidad,
            BigDecimal stock,
            BigDecimal stockMinimo) {
        static Reposicion de(DashboardRepository.FilaReposicion f) {
            return new Reposicion(f.getId(), f.getCodigo(), f.getNombre(),
                                  f.getUnidad(), f.getStock(), f.getStockMinimo());
        }
    }
}
