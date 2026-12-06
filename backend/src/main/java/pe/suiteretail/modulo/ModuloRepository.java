package pe.suiteretail.modulo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ModuloRepository extends JpaRepository<Modulo, Long> {
    /** Permisos de un rol sobre cada módulo. */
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

    /** Módulos que esta empresa ve en el menú, con este rol. */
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

    /** Los módulos opcionales, vistos desde una empresa. */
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

    /** Borra la selección manual. */
    @Modifying
    @Query(value = "DELETE FROM empresa_modulo WHERE empresa_id = :empresaId",
           nativeQuery = true)
    void borrarSeleccion(@Param("empresaId") Long empresaId);

    /** Graba una selección manual completa. */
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
