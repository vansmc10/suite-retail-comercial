package pe.suiteretail.pago;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Acceso a los cobros de la plataforma. */
public interface PagoRepository extends JpaRepository<Pago, Long> {

    /**
     * El historial de cobros, del más reciente al más antiguo, con el nombre
     * de la empresa. Los anulados también salen: dejan rastro.
     *
     * <p>Con {@code id} devuelve solo ese pago, ya con el nombre de su empresa.
     */
    @Query(value = """
            SELECT g.id               AS id,
                   g.empresa_id       AS empresa_id,
                   coalesce(e.nombre_comercial, e.razon_social) AS empresa,
                   g.plan_nombre      AS plan_nombre,
                   g.monto            AS monto,
                   g.periodo          AS periodo,
                   g.metodo_pago      AS metodo_pago,
                   to_char(g.fecha, 'YYYY-MM-DD') AS fecha,
                   g.nota             AS nota,
                   g.suscripcion_id   AS suscripcion_id,
                   (g.anulado_at IS NOT NULL) AS anulado,
                   g.motivo_anulacion AS motivo_anulacion
              FROM pagos g
              JOIN empresas e ON e.id = g.empresa_id
             WHERE (CAST(:periodo AS text) IS NULL OR g.periodo = CAST(:periodo AS text))
               AND (CAST(:empresaId AS bigint) IS NULL OR g.empresa_id = :empresaId)
               AND (CAST(:id AS bigint) IS NULL OR g.id = :id)
             ORDER BY g.fecha DESC, g.id DESC
            """, nativeQuery = true)
    List<FilaPago> listar(@Param("periodo") String periodo, @Param("empresaId") Long empresaId,
                          @Param("id") Long id);

    /** Los tres indicadores de la pantalla de pagos. Los anulados no suman. */
    @Query(value = """
            SELECT
              (SELECT coalesce(sum(monto), 0) FROM pagos
                WHERE anulado_at IS NULL
                  AND fecha BETWEEN CAST(:desde AS date) AND CAST(:hasta AS date)) AS cobrado_mes,
              (SELECT coalesce(sum(monto), 0) FROM pagos
                WHERE anulado_at IS NULL)                                        AS total_historico,
              (SELECT count(*) FROM pagos
                WHERE anulado_at IS NULL)                                        AS registros
            """, nativeQuery = true)
    FilaResumen resumen(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    interface FilaPago {
        Long getId();
        Long getEmpresaId();
        String getEmpresa();
        String getPlanNombre();
        BigDecimal getMonto();
        String getPeriodo();
        String getMetodoPago();
        String getFecha();
        String getNota();
        Long getSuscripcionId();
        boolean getAnulado();
        String getMotivoAnulacion();
    }

    interface FilaResumen {
        BigDecimal getCobradoMes();
        BigDecimal getTotalHistorico();
        long getRegistros();
    }
}
