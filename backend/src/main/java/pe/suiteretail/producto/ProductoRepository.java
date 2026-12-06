package pe.suiteretail.producto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

/** Acceso a productos. */
public interface ProductoRepository extends JpaRepository<Producto, Long> {
    /** Listado con búsqueda, paginado, incluyendo el stock total. */
    @Query(value = """
            SELECT p.id            AS id,
                   p.codigo        AS codigo,
                   p.codigo_barras AS codigo_barras,
                   p.nombre        AS nombre,
                   p.precio_venta  AS precio_venta,
                   p.precio_compra AS precio_compra,
                   p.activo        AS activo,
                   c.nombre        AS categoria,
                   u.abreviatura   AS unidad,
                   u.codigo_sunat  AS unidad_sunat,
                   p.stock_minimo                 AS stock_minimo,
                   p.tipo_afectacion_igv          AS tipo_afectacion_igv,
                   COALESCE(s.stock_total, 0)     AS stock,
                   COALESCE(s.bajo_minimo, false) AS bajo_minimo
              FROM productos p
              LEFT JOIN categorias c        ON c.id = p.categoria_id
              LEFT JOIN unidades u          ON u.id = p.unidad_id
              LEFT JOIN vw_stock_producto s ON s.producto_id = p.id
             WHERE p.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(p.nombre) LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR p.codigo        ILIKE '%' || CAST(:texto AS text) || '%'
                    OR p.codigo_barras ILIKE '%' || CAST(:texto AS text) || '%')
               AND (CAST(:categoriaId AS bigint) IS NULL OR p.categoria_id = :categoriaId)
               AND (CAST(:soloActivos AS boolean) IS NULL OR p.activo = :soloActivos)
               AND (CAST(:soloBajoMinimo AS boolean) IS NOT TRUE
                    OR COALESCE(s.bajo_minimo, false))
            """,
            countQuery = """
            SELECT count(*)
              FROM productos p
              LEFT JOIN vw_stock_producto s ON s.producto_id = p.id
             WHERE p.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(p.nombre) LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR p.codigo        ILIKE '%' || CAST(:texto AS text) || '%'
                    OR p.codigo_barras ILIKE '%' || CAST(:texto AS text) || '%')
               AND (CAST(:categoriaId AS bigint) IS NULL OR p.categoria_id = :categoriaId)
               AND (CAST(:soloActivos AS boolean) IS NULL OR p.activo = :soloActivos)
               AND (CAST(:soloBajoMinimo AS boolean) IS NOT TRUE
                    OR COALESCE(s.bajo_minimo, false))
            """,
            nativeQuery = true)
    Page<FilaProducto> buscar(@Param("texto") String texto,
                              @Param("categoriaId") Long categoriaId,
                              @Param("soloActivos") Boolean soloActivos,
                              @Param("soloBajoMinimo") Boolean soloBajoMinimo,
                              Pageable pagina);

    /** Un producto vivo por id. */
    Optional<Producto> findByIdAndEliminadoEnIsNull(Long id);

    /** ¿Ya hay otro producto con este código?. */
    @Query("""
           select count(p) > 0 from Producto p
            where lower(p.codigo) = lower(:codigo)
              and p.eliminadoEn is null
              and (:idExcluido is null or p.id <> :idExcluido)
           """)
    boolean existeCodigo(@Param("codigo") String codigo,
                         @Param("idExcluido") Long idExcluido);

    /** El otro producto que ya usa este código de barras, si lo hay. */
    @Query("""
           select p from Producto p
            where lower(p.codigoBarras) = lower(:codigoBarras)
              and p.eliminadoEn is null
              and (:idExcluido is null or p.id <> :idExcluido)
           """)
    Optional<Producto> otroConCodigoBarras(@Param("codigoBarras") String codigoBarras,
                                           @Param("idExcluido") Long idExcluido);

    /** Proyección del listado. */
    interface FilaProducto {
        Long getId();
        String getCodigo();
        String getCodigoBarras();
        String getNombre();
        BigDecimal getPrecioVenta();
        BigDecimal getPrecioCompra();
        boolean getActivo();
        String getCategoria();
        String getUnidad();
        /** Código SUNAT (catálogo 03). */
        String getUnidadSunat();
        BigDecimal getStock();
        BigDecimal getStockMinimo();
        boolean getBajoMinimo();
        /** Catálogo 07 de SUNAT. */
        String getTipoAfectacionIgv();
    }
}
