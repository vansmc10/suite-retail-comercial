package pe.suiteretail.plataforma;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import pe.suiteretail.empresa.Empresa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Consultas del tablero de la plataforma.
 *
 * <p>Como {@code DashboardRepository}, extiende {@code Repository} a secas:
 * no es el repositorio de una entidad, sino un sitio para consultas de
 * lectura. Corren con el contexto de superadministrador, así que la RLS deja
 * ver todas las empresas: es justo lo que este tablero necesita.
 */
public interface PlataformaRepository extends Repository<Empresa, Long> {

    /**
     * Las cifras de las tarjetas, en un solo viaje a la base.
     *
     * <p>El MRR suma el precio mensual equivalente del plan de cada empresa
     * activa: un plan anual de S/ 1,200 cuenta S/ 100 al mes.
     */
    @Query(value = """
            SELECT
              (SELECT count(*) FROM empresas WHERE deleted_at IS NULL)              AS empresas,
              (SELECT count(*) FROM empresas WHERE deleted_at IS NULL AND activo)   AS activas,
              (SELECT count(*) FROM empresas
                WHERE deleted_at IS NULL AND activo
                  AND fecha_vencimiento < CAST(:hoy AS date))                       AS vencidas,
              (SELECT count(*) FROM users
                WHERE deleted_at IS NULL AND empresa_id IS NOT NULL)                AS usuarios,
              (SELECT coalesce(sum(round(p.precio / CASE p.ciclo
                                                       WHEN 'trimestral' THEN 3
                                                       WHEN 'semestral'  THEN 6
                                                       WHEN 'anual'      THEN 12
                                                       ELSE 1 END, 2)), 0)
                 FROM empresas e
                 JOIN planes p ON p.id = e.plan_id
                WHERE e.deleted_at IS NULL AND e.activo)                            AS mrr,
              (SELECT coalesce(sum(monto), 0) FROM pagos
                WHERE anulado_at IS NULL
                  AND fecha BETWEEN CAST(:desde AS date) AND CAST(:hasta AS date))  AS cobrado_mes
            """, nativeQuery = true)
    FilaCifras cifras(@Param("hoy") LocalDate hoy,
                      @Param("desde") LocalDate desde,
                      @Param("hasta") LocalDate hasta);

    /** Empresas por plan, en el orden comercial de los planes. */
    @Query(value = """
            SELECT coalesce(p.nombre, 'Sin plan') AS etiqueta,
                   count(*)                       AS cantidad
              FROM empresas e
              LEFT JOIN planes p ON p.id = e.plan_id
             WHERE e.deleted_at IS NULL
             GROUP BY p.nombre, p.orden
             ORDER BY p.orden NULLS LAST, p.nombre
            """, nativeQuery = true)
    List<FilaCantidad> porPlan();

    /** Empresas por rubro, el más frecuente primero. */
    @Query(value = """
            SELECT r.nombre AS etiqueta,
                   count(*) AS cantidad
              FROM empresas e
              JOIN rubros r ON r.id = e.rubro_id
             WHERE e.deleted_at IS NULL
             GROUP BY r.nombre
             ORDER BY count(*) DESC, r.nombre
            """, nativeQuery = true)
    List<FilaCantidad> porRubro();

    /** Las últimas altas. */
    @Query(value = """
            SELECT e.id                                       AS id,
                   coalesce(e.nombre_comercial, e.razon_social) AS nombre,
                   r.nombre                                   AS rubro,
                   p.nombre                                   AS plan,
                   e.activo                                   AS activo,
                   (SELECT count(*) FROM users u
                     WHERE u.empresa_id = e.id
                       AND u.deleted_at IS NULL)              AS usuarios,
                   to_char(e.created_at AT TIME ZONE 'America/Lima', 'YYYY-MM-DD') AS alta
              FROM empresas e
              JOIN rubros r      ON r.id = e.rubro_id
              LEFT JOIN planes p ON p.id = e.plan_id
             WHERE e.deleted_at IS NULL
             ORDER BY e.created_at DESC, e.id DESC
             LIMIT 5
            """, nativeQuery = true)
    List<FilaReciente> recientes();

    /**
     * Empresas activas cuya suscripción ya venció o vence pronto: son las
     * llamadas que hay que hacer esta semana.
     */
    @Query(value = """
            SELECT e.id                                       AS id,
                   coalesce(e.nombre_comercial, e.razon_social) AS nombre,
                   p.nombre                                   AS plan,
                   to_char(e.fecha_vencimiento, 'YYYY-MM-DD') AS vence,
                   (e.fecha_vencimiento < CAST(:hoy AS date)) AS vencida
              FROM empresas e
              LEFT JOIN planes p ON p.id = e.plan_id
             WHERE e.deleted_at IS NULL
               AND e.activo
               AND e.fecha_vencimiento <= CAST(:limite AS date)
             ORDER BY e.fecha_vencimiento, e.id
             LIMIT 10
            """, nativeQuery = true)
    List<FilaPorVencer> porVencer(@Param("hoy") LocalDate hoy, @Param("limite") LocalDate limite);

    /** Los clientes que más venden en el mes: los que más usan el sistema. */
    @Query(value = """
            SELECT e.id                                       AS id,
                   coalesce(e.nombre_comercial, e.razon_social) AS nombre,
                   count(v.id)                                AS ventas,
                   coalesce(sum(v.total), 0)                  AS total
              FROM ventas v
              JOIN empresas e ON e.id = v.empresa_id
             WHERE v.estado <> 'anulada'
               AND v.fecha >= CAST(:desde AS timestamptz)
               AND e.deleted_at IS NULL
             GROUP BY e.id, e.nombre_comercial, e.razon_social
             ORDER BY sum(v.total) DESC, e.id
             LIMIT 5
            """, nativeQuery = true)
    List<FilaVentas> topVentas(@Param("desde") OffsetDateTime desde);

    interface FilaCifras {
        long getEmpresas();
        long getActivas();
        long getVencidas();
        long getUsuarios();
        BigDecimal getMrr();
        BigDecimal getCobradoMes();
    }

    interface FilaCantidad {
        String getEtiqueta();
        long getCantidad();
    }

    interface FilaReciente {
        Long getId();
        String getNombre();
        String getRubro();
        String getPlan();
        boolean getActivo();
        long getUsuarios();
        String getAlta();
    }

    interface FilaPorVencer {
        Long getId();
        String getNombre();
        String getPlan();
        String getVence();
        boolean getVencida();
    }

    interface FilaVentas {
        Long getId();
        String getNombre();
        long getVentas();
        BigDecimal getTotal();
    }
}
