package pe.suiteretail.venta;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    /**
     * Toma el turno para numerar dentro de esta serie.
     *
     * <p>Igual que en Compras: sin esto, dos ventas simultáneas podrían leer
     * el mismo «último número» y chocar contra la restricción única — y una
     * violación aborta la transacción entera. La clave lleva la empresa
     * porque los bloqueos consultivos no pasan por RLS.
     */
    @Query(value = "SELECT pg_advisory_xact_lock(hashtext(:clave))", nativeQuery = true)
    void tomarTurnoDeNumeracion(@Param("clave") String clave);

    /** El siguiente correlativo de la serie. RLS lo acota a la empresa. */
    @Query(value = """
            SELECT COALESCE(MAX(numero), 0) + 1 FROM ventas WHERE serie = :serie
            """, nativeQuery = true)
    long siguienteNumero(@Param("serie") String serie);

    /**
     * La venta que ya se registró con esta clave, si la hay.
     *
     * <p>Es lo que hace que un doble clic no cobre dos veces: en vez de
     * dejar que explote la restricción única, se devuelve la venta que ya
     * existía como si la petición hubiera sido la primera.
     */
    Optional<Venta> findByClaveIdempotencia(String claveIdempotencia);

    @Query(value = """
            SELECT v.id      AS id,
                   v.serie   AS serie,
                   v.numero  AS numero,
                   v.tipo_comprobante AS tipo_comprobante,
                   (v.fecha AT TIME ZONE 'UTC') AS fecha,
                   v.total   AS total,
                   v.estado  AS estado,
                   v.metodo_pago AS metodo_pago,
                   COALESCE(v.cliente_nombre, 'Público general') AS cliente,
                   us.nombre AS usuario,
                   (SELECT count(*) FROM venta_detalles d WHERE d.venta_id = v.id) AS lineas
              FROM ventas v
              LEFT JOIN users us ON us.id = v.user_id
             WHERE (CAST(:clienteId AS bigint) IS NULL OR v.cliente_id = :clienteId)
               AND (CAST(:estado AS text) IS NULL OR v.estado = CAST(:estado AS text))
               AND (CAST(:tipo AS text) IS NULL OR v.tipo_comprobante = CAST(:tipo AS text))
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR v.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR v.fecha <  CAST(:hasta AS timestamptz))
            """,
            countQuery = """
            SELECT count(*) FROM ventas v
             WHERE (CAST(:clienteId AS bigint) IS NULL OR v.cliente_id = :clienteId)
               AND (CAST(:estado AS text) IS NULL OR v.estado = CAST(:estado AS text))
               AND (CAST(:tipo AS text) IS NULL OR v.tipo_comprobante = CAST(:tipo AS text))
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR v.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR v.fecha <  CAST(:hasta AS timestamptz))
            """,
            nativeQuery = true)
    Page<FilaVenta> buscar(@Param("clienteId") Long clienteId,
                           @Param("estado") String estado,
                           @Param("tipo") String tipo,
                           @Param("desde") OffsetDateTime desde,
                           @Param("hasta") OffsetDateTime hasta,
                           Pageable pagina);

    interface FilaVenta {
        Long getId();
        String getSerie();
        Long getNumero();
        String getTipoComprobante();
        /** En UTC y sin desplazamiento; lo repone el servicio. */
        java.time.LocalDateTime getFecha();
        java.math.BigDecimal getTotal();
        String getEstado();
        String getMetodoPago();
        String getCliente();
        String getUsuario();
        long getLineas();
    }
}
