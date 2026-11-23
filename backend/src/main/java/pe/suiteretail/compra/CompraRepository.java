package pe.suiteretail.compra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    /**
     * Toma el turno para numerar dentro de esta serie.
     *
     * <p>Sin esto, dos compras registradas a la vez podrían leer el mismo
     * «último número» y chocar contra la restricción única — y una violación
     * de restricción aborta la transacción entera, así que ni siquiera se
     * podría reintentar con elegancia. El bloqueo es de transacción: se
     * suelta solo al confirmar o deshacer, sin nada que recordar liberar.
     *
     * <p>La clave incluye la empresa porque los bloqueos consultivos son del
     * servidor entero y no pasan por RLS: sin ella, dos negocios distintos
     * se estorbarían al numerar.
     */
    @Query(value = "SELECT pg_advisory_xact_lock(hashtext(:clave))", nativeQuery = true)
    void tomarTurnoDeNumeracion(@Param("clave") String clave);

    /** El siguiente correlativo de la serie. RLS ya lo acota a la empresa. */
    @Query(value = """
            SELECT COALESCE(MAX(numero), 0) + 1 FROM compras WHERE serie = :serie
            """, nativeQuery = true)
    long siguienteNumero(@Param("serie") String serie);

    Optional<Compra> findByIdAndEstado(Long id, String estado);

    /**
     * Listado con filtros opcionales.
     *
     * <p>Valen las tres reglas de siempre: alias con guion bajo, el
     * {@code ORDER BY} lo pone Spring Data desde el {@code Pageable}, y
     * {@code CAST(:param AS tipo) IS NULL} para los filtros que pueden
     * llegar nulos.
     */
    @Query(value = """
            SELECT c.id        AS id,
                   c.serie     AS serie,
                   c.numero    AS numero,
                   c.tipo_documento      AS tipo_documento,
                   c.documento_proveedor AS documento_proveedor,
                   (c.fecha AT TIME ZONE 'UTC') AS fecha,
                   c.total     AS total,
                   c.estado    AS estado,
                   pr.razon_social AS proveedor,
                   us.nombre   AS usuario,
                   (SELECT count(*) FROM compra_detalles d WHERE d.compra_id = c.id) AS lineas
              FROM compras c
              LEFT JOIN proveedores pr ON pr.id = c.proveedor_id
              LEFT JOIN users us       ON us.id = c.user_id
             WHERE (CAST(:proveedorId AS bigint) IS NULL OR c.proveedor_id = :proveedorId)
               AND (CAST(:estado AS text) IS NULL OR c.estado = CAST(:estado AS text))
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR c.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR c.fecha <  CAST(:hasta AS timestamptz))
            """,
            countQuery = """
            SELECT count(*) FROM compras c
             WHERE (CAST(:proveedorId AS bigint) IS NULL OR c.proveedor_id = :proveedorId)
               AND (CAST(:estado AS text) IS NULL OR c.estado = CAST(:estado AS text))
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR c.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR c.fecha <  CAST(:hasta AS timestamptz))
            """,
            nativeQuery = true)
    Page<FilaCompra> buscar(@Param("proveedorId") Long proveedorId,
                            @Param("estado") String estado,
                            @Param("desde") OffsetDateTime desde,
                            @Param("hasta") OffsetDateTime hasta,
                            Pageable pagina);

    interface FilaCompra {
        Long getId();
        String getSerie();
        Long getNumero();
        String getTipoDocumento();
        String getDocumentoProveedor();
        /** En UTC y sin desplazamiento; lo repone el servicio. */
        java.time.LocalDateTime getFecha();
        java.math.BigDecimal getTotal();
        String getEstado();
        String getProveedor();
        String getUsuario();
        long getLineas();
    }
}
