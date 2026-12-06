package pe.suiteretail.inventario;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;

public interface KardexRepository extends JpaRepository<MovimientoKardex, Long> {
    /** Asegura que exista la fila de stock de este producto en este almacén. */
    @Modifying
    @Query(value = """
            INSERT INTO almacen_producto (empresa_id, almacen_id, producto_id, stock)
            SELECT a.empresa_id, :almacenId, :productoId, 0
              FROM almacenes a
             WHERE a.id = :almacenId
            ON CONFLICT (almacen_id, producto_id) DO NOTHING
            """, nativeQuery = true)
    void asegurarFilaDeStock(@Param("almacenId") Long almacenId,
                             @Param("productoId") Long productoId);

    /** Aplica el delta, solo si el resultado no queda en negativo. */
    @Modifying
    @Query(value = """
            UPDATE almacen_producto
               SET stock = stock + :delta,
                   updated_at = now()
             WHERE almacen_id = :almacenId
               AND producto_id = :productoId
               AND stock + :delta >= 0
            """, nativeQuery = true)
    int aplicarDelta(@Param("almacenId") Long almacenId,
                     @Param("productoId") Long productoId,
                     @Param("delta") BigDecimal delta);

    /** Stock de un producto en un almacén; vacío si no tiene fila. */
    @Query(value = """
            SELECT stock FROM almacen_producto
             WHERE almacen_id = :almacenId
               AND producto_id = :productoId
            """, nativeQuery = true)
    Optional<BigDecimal> stockDe(@Param("almacenId") Long almacenId,
                                 @Param("productoId") Long productoId);

    /** Movimientos, lo más reciente primero. */
    @Query(value = """
            SELECT m.id        AS id,
                   (m.fecha AT TIME ZONE 'UTC') AS fecha,
                   m.tipo      AS tipo,
                   m.origen    AS origen,
                   m.referencia AS referencia,
                   m.cantidad  AS cantidad,
                   m.stock_anterior AS stock_anterior,
                   m.stock_nuevo    AS stock_nuevo,
                   p.codigo    AS producto_codigo,
                   p.nombre    AS producto_nombre,
                   u.abreviatura AS unidad,
                   a.nombre    AS almacen,
                   us.nombre   AS usuario
              FROM movimientos_kardex m
              JOIN productos p  ON p.id = m.producto_id
              JOIN almacenes a  ON a.id = m.almacen_id
              LEFT JOIN unidades u ON u.id = p.unidad_id
              LEFT JOIN users us   ON us.id = m.user_id
             WHERE (CAST(:origen AS text) IS NULL OR m.origen = CAST(:origen AS text))
               AND (CAST(:productoId AS bigint) IS NULL OR m.producto_id = :productoId)
               AND (CAST(:almacenId AS bigint) IS NULL OR m.almacen_id = :almacenId)
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR m.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR m.fecha <  CAST(:hasta AS timestamptz))
            """,
            countQuery = """
            SELECT count(*) FROM movimientos_kardex m
             WHERE (CAST(:origen AS text) IS NULL OR m.origen = CAST(:origen AS text))
               AND (CAST(:productoId AS bigint) IS NULL OR m.producto_id = :productoId)
               AND (CAST(:almacenId AS bigint) IS NULL OR m.almacen_id = :almacenId)
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR m.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR m.fecha <  CAST(:hasta AS timestamptz))
            """,
            nativeQuery = true)
    Page<FilaMovimiento> historial(@Param("origen") String origen,
                                   @Param("productoId") Long productoId,
                                   @Param("almacenId") Long almacenId,
                                   @Param("desde") OffsetDateTime desde,
                                   @Param("hasta") OffsetDateTime hasta,
                                   Pageable pagina);

    /** El almacén principal de la empresa. */
    @Query(value = """
            SELECT id FROM almacenes
             WHERE principal AND deleted_at IS NULL
             ORDER BY id
             LIMIT 1
            """, nativeQuery = true)
    Long idAlmacenPrincipal();

    interface FilaMovimiento {
        Long getId();
        /** En UTC y sin desplazamiento; lo repone el servicio. */
        java.time.LocalDateTime getFecha();
        String getTipo();
        String getOrigen();
        String getReferencia();
        BigDecimal getCantidad();
        BigDecimal getStockAnterior();
        BigDecimal getStockNuevo();
        String getProductoCodigo();
        String getProductoNombre();
        String getUnidad();
        String getAlmacen();
        String getUsuario();
    }
}
