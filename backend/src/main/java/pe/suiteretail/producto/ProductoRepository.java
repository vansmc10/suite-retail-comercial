package pe.suiteretail.producto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Acceso a productos.
 *
 * <p>Ninguna consulta filtra por {@code empresa_id}: lo hace PostgreSQL con
 * las políticas RLS, a partir del contexto que {@code TenantDataSource} fija
 * en la conexión. Escribirlo también aquí sería duplicar la regla en dos
 * sitios y arriesgarse a que un día discrepen.
 */
public interface ProductoRepository extends JpaRepository<Producto, Long> {

    /**
     * Listado con búsqueda, paginado, incluyendo el stock total.
     *
     * <p>El stock sale de {@code vw_stock_producto} con un LEFT JOIN en la
     * misma consulta. Hacerlo así evita el problema clásico: pedir 50
     * productos y luego 50 consultas más para saber cuánto hay de cada uno.
     *
     * <p>La búsqueda usa {@code normalizar()}, que quita tildes y pasa a
     * minúsculas, de modo que "azucar" encuentra "Azúcar". Hay un índice GIN
     * trigram sobre esa misma expresión, así que la búsqueda parcial no
     * degrada a recorrido completo de la tabla.
     *
     * <p>El {@code CAST(:texto AS text)} no es un capricho: sin él PostgreSQL
     * no puede deducir el tipo del parámetro cuando llega nulo y la consulta
     * falla al prepararse.
     *
     * <p><b>Los alias van en minúsculas con guion bajo</b>, no en camelCase.
     * Para una consulta nativa, Spring Data busca el alias exacto del método
     * de la proyección ({@code codigoBarras}) y, si no lo encuentra, reintenta
     * con su forma de guiones bajos ({@code codigo_barras}). Nunca prueba en
     * minúsculas — y PostgreSQL convierte a minúsculas todo alias que no vaya
     * entrecomillado, así que un {@code AS codigoBarras} llega como
     * {@code codigobarras} y no casa con ninguna de las dos formas.
     *
     * <p><b>El ORDER BY no está aquí</b>: lo añade Spring Data a partir del
     * {@code Pageable}, anteponiendo el alias de la consulta a cada propiedad.
     * Por eso {@code ProductoController} pasa nombres de columna SIN cualificar
     * —  {@code precio_venta}, no {@code p.precio_venta}— o saldría
     * {@code order by p.p.precio_venta}.
     */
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

    /** Un producto vivo por id. RLS garantiza que sea de la empresa en curso. */
    Optional<Producto> findByIdAndEliminadoEnIsNull(Long id);

    /**
     * ¿Ya hay otro producto con este código?
     *
     * <p>La base tiene {@code UNIQUE (empresa_id, codigo)}, que es la garantía
     * real. Esto solo sirve para devolver un mensaje claro en vez de dejar
     * que explote una violación de restricción.
     */
    @Query("""
           select count(p) > 0 from Producto p
            where lower(p.codigo) = lower(:codigo)
              and p.eliminadoEn is null
              and (:idExcluido is null or p.id <> :idExcluido)
           """)
    boolean existeCodigo(@Param("codigo") String codigo,
                         @Param("idExcluido") Long idExcluido);

    /**
     * El otro producto que ya usa este código de barras, si lo hay.
     *
     * <p>Devuelve la entidad y no un booleano para poder decir en el mensaje
     * de error cuál es, que es lo que el usuario necesita saber para
     * resolverlo.
     */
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
        /** Código SUNAT (catálogo 03): NIU, KGM, LTR… Dice si se vende entero. */
        String getUnidadSunat();
        BigDecimal getStock();
        BigDecimal getStockMinimo();
        boolean getBajoMinimo();
        /** Catálogo 07 de SUNAT. Lo necesita Compras para calcular el IGV. */
        String getTipoAfectacionIgv();
    }
}
