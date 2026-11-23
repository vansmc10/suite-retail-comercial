package pe.suiteretail.modulo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ModuloRepository extends JpaRepository<Modulo, Long> {

    /**
     * Permisos de un rol sobre cada módulo.
     *
     * <p>Ni {@code modulos} ni {@code rol_permisos} tienen {@code empresa_id},
     * así que no llevan RLS: son catálogo del sistema. El aislamiento aquí lo
     * da el propio {@code rol_id}, que sale del token firmado.
     */
    @Query(value = """
            SELECT m.slug         AS slug,
                   rp.puede_leer  AS leer,
                   rp.puede_crear AS crear,
                   rp.puede_editar AS editar,
                   rp.puede_anular AS anular
              FROM rol_permisos rp
              JOIN modulos m ON m.id = rp.modulo_id
             WHERE rp.rol_id = :rolId
            """, nativeQuery = true)
    List<FilaPermiso> permisosDe(@Param("rolId") Long rolId);

    /**
     * Módulos que esta empresa ve en el menú, con este rol.
     *
     * <p>Un módulo aparece si se cumplen las cuatro condiciones a la vez:
     * <ol>
     *   <li>está activo en el catálogo;</li>
     *   <li>o es de núcleo, o el rubro de la empresa lo añade;</li>
     *   <li>entra en el plan contratado;</li>
     *   <li>el rol del usuario tiene permiso de lectura sobre él.</li>
     * </ol>
     *
     * <p>Sobre la segunda: {@code modulos.nucleo} marca lo que lleva cualquier
     * negocio —  caja, ventas, productos, clientes— y {@code rubro_modulo}
     * guarda solo los añadidos propios de cada rubro: lotes para un
     * minimarket, series y garantías para una tienda de electrónica, rutas
     * para un distribuidor. Son una unión, no una intersección; tratarlas
     * como intersección deja el menú con un único módulo, que es justo el
     * error que esta consulta tuvo en su primera versión.
     *
     * <p>{@code empresa_modulo} es una tabla de excepciones: si no hay fila,
     * el módulo se muestra; si la hay con {@code visible = false}, la empresa
     * lo ha ocultado a mano. Por eso el LEFT JOIN con COALESCE y no un JOIN.
     *
     * <p>La lectura de {@code empresas} pasa por RLS, así que un rol_id de
     * otra empresa no serviría de nada: el JOIN se quedaría sin fila.
     *
     * <p><b>El orden de los grupos sale de los datos, no del alfabeto.</b>
     * {@code MIN(orden) OVER (PARTITION BY grupo)} coloca cada grupo donde
     * cae su primer módulo, de modo que el menú queda Principal, Ventas,
     * Inventario, Comercial, Análisis, Administración: el recorrido real de
     * un día de trabajo. Ordenar por {@code grupo} a secas lo dejaba
     * alfabético, con Administración arriba y el Dashboard enterrado.
     */
    @Query(value = """
            SELECT m.*
              FROM modulos m
              JOIN empresas e      ON e.id = :empresaId
              JOIN plan_modulo pm  ON pm.modulo_id = m.id
                                  AND pm.plan_id   = e.plan_id
              JOIN rol_permisos rp ON rp.modulo_id = m.id
                                  AND rp.rol_id    = :rolId
                                  AND rp.puede_leer
              LEFT JOIN rubro_modulo rm ON rm.modulo_id = m.id
                                       AND rm.rubro_id  = e.rubro_id
                                       AND rm.activo
              LEFT JOIN empresa_modulo em ON em.modulo_id  = m.id
                                         AND em.empresa_id = e.id
             WHERE m.activo
               AND (m.nucleo OR rm.modulo_id IS NOT NULL)
               AND COALESCE(em.visible, true)
             ORDER BY MIN(m.orden) OVER (PARTITION BY m.grupo), m.orden, m.nombre
            """, nativeQuery = true)
    List<Modulo> menuDe(@Param("empresaId") Long empresaId, @Param("rolId") Long rolId);

    /** Todo el catálogo activo. Solo lo usa el superadministrador del SaaS. */
    List<Modulo> findByActivoTrueOrderByGrupoAscOrdenAsc();

    /** Proyección de la consulta de permisos. */
    interface FilaPermiso {
        String getSlug();
        boolean getLeer();
        boolean getCrear();
        boolean getEditar();
        boolean getAnular();
    }
}
