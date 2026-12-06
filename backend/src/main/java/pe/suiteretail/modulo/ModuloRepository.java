package pe.suiteretail.modulo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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
     * <p>{@code empresa_modulo} es la selección manual que hace el
     * superadministrador del SaaS sobre los módulos opcionales. Si hay fila,
     * manda ella: {@code visible = true} añade un módulo que el rubro no trae
     * y {@code false} quita uno que sí trae. Si no hay fila, decide el rubro.
     * Por eso el LEFT JOIN con {@code COALESCE(em.visible, ...)}. Los módulos
     * de núcleo no dependen de esa selección: los lleva cualquier negocio.
     * Y nada de esto salta el plan, que sigue siendo un JOIN: no se puede
     * regalar un módulo que el cliente no contrató.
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
               AND (m.nucleo OR COALESCE(em.visible, rm.modulo_id IS NOT NULL))
             ORDER BY MIN(m.orden) OVER (PARTITION BY m.grupo), m.orden, m.nombre
            """, nativeQuery = true)
    List<Modulo> menuDe(@Param("empresaId") Long empresaId, @Param("rolId") Long rolId);

    // ------------------------------------------------------------------
    //  Consola del superadministrador: módulos de cada empresa
    // ------------------------------------------------------------------

    /**
     * Los módulos opcionales, vistos desde una empresa: si entran en su plan,
     * si su rubro los trae y qué decidió a mano el superadministrador.
     *
     * <p>Los de núcleo no salen: no se pueden quitar.
     */
    @Query(value = """
            SELECT m.slug                     AS slug,
                   m.nombre                   AS nombre,
                   m.grupo                    AS grupo,
                   (pm.modulo_id IS NOT NULL) AS en_plan,
                   (rm.modulo_id IS NOT NULL) AS por_rubro,
                   em.visible                 AS seleccion
              FROM modulos m
              JOIN empresas e ON e.id = :empresaId
              LEFT JOIN plan_modulo pm    ON pm.modulo_id = m.id
                                         AND pm.plan_id   = e.plan_id
              LEFT JOIN rubro_modulo rm   ON rm.modulo_id = m.id
                                         AND rm.rubro_id  = e.rubro_id
                                         AND rm.activo
              LEFT JOIN empresa_modulo em ON em.modulo_id  = m.id
                                         AND em.empresa_id = e.id
             WHERE m.activo
               AND NOT m.nucleo
             ORDER BY m.orden
            """, nativeQuery = true)
    List<FilaModuloEmpresa> opcionalesDeEmpresa(@Param("empresaId") Long empresaId);

    /** Borra la selección manual: la empresa vuelve a ver lo que trae su rubro. */
    @Modifying
    @Query(value = "DELETE FROM empresa_modulo WHERE empresa_id = :empresaId",
           nativeQuery = true)
    void borrarSeleccion(@Param("empresaId") Long empresaId);

    /**
     * Graba una selección manual completa: una fila por módulo opcional,
     * visible si su slug está en la lista.
     *
     * <p>Se escriben todos y no solo los que difieren del rubro, para que la
     * selección quede fija aunque después cambie el rubro: es lo que el
     * superadministrador acordó con el cliente. Llamar antes a
     * {@link #borrarSeleccion}.
     *
     * @param visibles nunca vacía: {@code IN ()} no es SQL válido. Para no
     *                 marcar ninguno, pasar una lista con un valor que no
     *                 sea un slug.
     */
    @Modifying
    @Query(value = """
            INSERT INTO empresa_modulo (empresa_id, modulo_id, visible)
            SELECT :empresaId, m.id, m.slug IN (:visibles)
              FROM modulos m
             WHERE m.activo
               AND NOT m.nucleo
            """, nativeQuery = true)
    void grabarSeleccion(@Param("empresaId") Long empresaId,
                         @Param("visibles") List<String> visibles);

    /** Rubros activos, para el formulario de empresa. */
    @Query(value = """
            SELECT id AS id, nombre AS nombre, slug AS slug
              FROM rubros
             WHERE activo
             ORDER BY nombre
            """, nativeQuery = true)
    List<FilaRubro> rubros();

    /** Planes activos, en el orden comercial. */
    @Query(value = """
            SELECT id           AS id,
                   nombre       AS nombre,
                   slug         AS slug,
                   precio       AS precio,
                   ciclo        AS ciclo,
                   max_usuarios AS max_usuarios
              FROM planes
             WHERE activo
             ORDER BY orden, precio
            """, nativeQuery = true)
    List<FilaPlan> planes();

    @Query(value = "SELECT count(*) > 0 FROM rubros WHERE id = :id AND activo",
           nativeQuery = true)
    boolean existeRubro(@Param("id") Long id);

    @Query(value = "SELECT count(*) > 0 FROM planes WHERE id = :id AND activo",
           nativeQuery = true)
    boolean existePlan(@Param("id") Long id);

    interface FilaModuloEmpresa {
        String getSlug();
        String getNombre();
        String getGrupo();
        boolean getEnPlan();
        boolean getPorRubro();
        /** {@code null} si no hay selección manual para este módulo. */
        Boolean getSeleccion();
    }

    interface FilaRubro {
        Long getId();
        String getNombre();
        String getSlug();
    }

    interface FilaPlan {
        Long getId();
        String getNombre();
        String getSlug();
        java.math.BigDecimal getPrecio();
        String getCiclo();
        Integer getMaxUsuarios();
    }

    /** Proyección de la consulta de permisos. */
    interface FilaPermiso {
        String getSlug();
        boolean getLeer();
        boolean getCrear();
        boolean getEditar();
        boolean getAnular();
    }
}
