package pe.suiteretail.dashboard;

import java.math.BigDecimal;
import java.util.List;

/** Lo que devuelve la pantalla de inicio. */
public final class DashboardDtos {

    private DashboardDtos() { }

    /**
     * El resumen completo.
     *
     * @param productos      productos vivos en el catálogo
     * @param inactivos      de esos, cuántos no están disponibles para vender
     * @param categorias     categorías vivas
     * @param porReponer     productos que llegaron a su stock mínimo
     * @param sinStock       productos con existencias en cero
     * @param valorCompra    lo que costó el inventario que hay ahora
     * @param valorVenta     lo que se obtendría vendiéndolo todo
     * @param margenPotencial porcentaje entre ambos, o null sin inventario
     * @param sinCategoria   productos sin clasificar
     * @param sinBarras      productos sin código de barras
     * @param reposicion     qué reponer, lo más urgente primero
     */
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
