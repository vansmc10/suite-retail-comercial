package pe.suiteretail.plan;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

/** Acceso a los planes de la plataforma y a sus módulos. */
public interface PlanRepository extends JpaRepository<Plan, Long> {

    boolean existsBySlug(String slug);

    /**
     * Los planes con cuántos módulos incluyen y cuántas empresas vivas los
     * tienen contratados: es lo que muestra cada tarjeta.
     */
    @Query(value = """
            SELECT p.id           AS id,
                   p.nombre       AS nombre,
                   p.slug         AS slug,
                   p.precio       AS precio,
                   p.ciclo        AS ciclo,
                   p.descripcion  AS descripcion,
                   p.max_usuarios AS max_usuarios,
                   p.orden        AS orden,
                   p.activo       AS activo,
                   (SELECT count(*) FROM plan_modulo pm
                     WHERE pm.plan_id = p.id)                   AS modulos,
                   (SELECT count(*) FROM empresas e
                     WHERE e.plan_id = p.id
                       AND e.deleted_at IS NULL)                AS empresas
              FROM planes p
             ORDER BY p.orden, p.precio, p.nombre
            """, nativeQuery = true)
    List<FilaPlan> listarConCifras();

    /** Los slugs de los módulos que incluye un plan. */
    @Query(value = """
            SELECT m.slug
              FROM plan_modulo pm
              JOIN modulos m ON m.id = pm.modulo_id
             WHERE pm.plan_id = :planId
             ORDER BY m.orden
            """, nativeQuery = true)
    List<String> modulosDe(@Param("planId") Long planId);

    /** Todo el catálogo de módulos, para marcar los de un plan. */
    @Query(value = """
            SELECT slug AS slug, nombre AS nombre, grupo AS grupo, nucleo AS nucleo
              FROM modulos
             WHERE activo
             ORDER BY orden
            """, nativeQuery = true)
    List<FilaModulo> catalogoDeModulos();

    @Modifying
    @Query(value = "DELETE FROM plan_modulo WHERE plan_id = :planId", nativeQuery = true)
    void quitarModulos(@Param("planId") Long planId);

    /** Llamar antes a {@link #quitarModulos}. {@code slugs} nunca vacía. */
    @Modifying
    @Query(value = """
            INSERT INTO plan_modulo (plan_id, modulo_id)
            SELECT :planId, m.id
              FROM modulos m
             WHERE m.activo
               AND m.slug IN (:slugs)
            """, nativeQuery = true)
    void asignarModulos(@Param("planId") Long planId, @Param("slugs") List<String> slugs);

    interface FilaPlan {
        Long getId();
        String getNombre();
        String getSlug();
        BigDecimal getPrecio();
        String getCiclo();
        String getDescripcion();
        Integer getMaxUsuarios();
        int getOrden();
        boolean getActivo();
        long getModulos();
        long getEmpresas();
    }

    interface FilaModulo {
        String getSlug();
        String getNombre();
        String getGrupo();
        boolean getNucleo();
    }
}
