package pe.suiteretail.dashboard;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import pe.suiteretail.producto.Producto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Consultas de resumen para la pantalla de inicio.
 *
 * <p>Extiende {@code Repository} a secas y no {@code JpaRepository}: esto no
 * es el repositorio de una entidad, es un sitio donde viven dos consultas de
 * lectura. Heredar un CRUD completo solo ofrecería métodos que nadie debe
 * llamar desde aquí.
 *
 * <p>Como en el resto del sistema, ninguna consulta filtra por empresa: lo
 * hace PostgreSQL con las políticas RLS.
 */
public interface DashboardRepository extends Repository<Producto, Long> {

    /**
     * Todas las cifras en una sola consulta.
     *
     * <p>Son nueve subconsultas, pero un único viaje a la base. La
     * alternativa —  nueve métodos de repositorio llamados desde el
     * servicio— significa nueve idas y vueltas para pintar una pantalla que
     * se abre en cada inicio de sesión.
     */
    @Query(value = """
            SELECT
              (SELECT count(*) FROM productos
                WHERE deleted_at IS NULL)                        AS productos,
              (SELECT count(*) FROM productos
                WHERE deleted_at IS NULL AND NOT activo)         AS inactivos,
              (SELECT count(*) FROM categorias
                WHERE deleted_at IS NULL)                        AS categorias,
              (SELECT count(*) FROM vw_stock_producto
                WHERE bajo_minimo)                               AS por_reponer,
              (SELECT count(*) FROM vw_stock_producto
                WHERE stock_total = 0)                           AS sin_stock,
              (SELECT COALESCE(SUM(ap.stock * p.precio_compra), 0)
                 FROM almacen_producto ap
                 JOIN productos p ON p.id = ap.producto_id
                WHERE p.deleted_at IS NULL)                      AS valor_compra,
              (SELECT COALESCE(SUM(ap.stock * p.precio_venta), 0)
                 FROM almacen_producto ap
                 JOIN productos p ON p.id = ap.producto_id
                WHERE p.deleted_at IS NULL)                      AS valor_venta,
              (SELECT count(*) FROM productos
                WHERE deleted_at IS NULL AND categoria_id IS NULL)   AS sin_categoria,
              (SELECT count(*) FROM productos
                WHERE deleted_at IS NULL AND codigo_barras IS NULL)  AS sin_barras
            """, nativeQuery = true)
    FilaResumen resumen();

    /**
     * Lo que hay que reponer, lo más urgente primero.
     *
     * <p>Ordenado por la distancia relativa al mínimo y no por el stock
     * absoluto: tener 3 yogures con un mínimo de 8 aprieta más que tener 40
     * galletas con un mínimo de 40, aunque el segundo número sea mayor.
     */
    @Query(value = """
            SELECT p.id       AS id,
                   p.codigo   AS codigo,
                   p.nombre   AS nombre,
                   u.abreviatura AS unidad,
                   s.stock_total AS stock,
                   s.stock_minimo AS stock_minimo
              FROM vw_stock_producto s
              JOIN productos p ON p.id = s.producto_id
              LEFT JOIN unidades u ON u.id = p.unidad_id
             WHERE s.bajo_minimo
               AND p.activo
             ORDER BY CASE WHEN s.stock_minimo > 0
                           THEN s.stock_total / s.stock_minimo
                           ELSE 0 END,
                      p.nombre
             LIMIT :limite
            """, nativeQuery = true)
    List<FilaReposicion> porReponer(int limite);

    /** Proyección de las cifras del resumen. */
    interface FilaResumen {
        long getProductos();
        long getInactivos();
        long getCategorias();
        long getPorReponer();
        long getSinStock();
        BigDecimal getValorCompra();
        BigDecimal getValorVenta();
        long getSinCategoria();
        long getSinBarras();
    }

    /** Proyección de la lista de reposición. */
    interface FilaReposicion {
        Long getId();
        String getCodigo();
        String getNombre();
        String getUnidad();
        BigDecimal getStock();
        BigDecimal getStockMinimo();
    }
}
