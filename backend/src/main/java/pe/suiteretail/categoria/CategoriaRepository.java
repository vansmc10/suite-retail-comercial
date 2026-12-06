package pe.suiteretail.categoria;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Categorías. */
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    Optional<Categoria> findByIdAndEliminadoEnIsNull(Long id);

    /** Para el desplegable del formulario de productos. */
    List<Categoria> findByEliminadoEnIsNullAndActivoTrueOrderByNombreAsc();

    /** Listado con búsqueda, paginado, con cuántos productos usa cada una. */
    @Query(value = """
            SELECT c.id          AS id,
                   c.nombre      AS nombre,
                   c.descripcion AS descripcion,
                   c.color       AS color,
                   c.activo      AS activo,
                   (SELECT count(*) FROM productos p
                     WHERE p.categoria_id = c.id
                       AND p.deleted_at IS NULL) AS productos
              FROM categorias c
             WHERE c.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(c.nombre) LIKE '%' || normalizar(CAST(:texto AS text)) || '%')
               AND (CAST(:soloActivas AS boolean) IS NULL OR c.activo = :soloActivas)
            """,
            countQuery = """
            SELECT count(*)
              FROM categorias c
             WHERE c.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(c.nombre) LIKE '%' || normalizar(CAST(:texto AS text)) || '%')
               AND (CAST(:soloActivas AS boolean) IS NULL OR c.activo = :soloActivas)
            """,
            nativeQuery = true)
    Page<FilaCategoria> buscar(@Param("texto") String texto,
                               @Param("soloActivas") Boolean soloActivas,
                               Pageable pagina);

    /** ¿Hay otra categoría viva con este nombre?. */
    @Query("""
           select count(c) > 0 from Categoria c
            where lower(c.nombre) = lower(:nombre)
              and c.eliminadoEn is null
              and (:idExcluido is null or c.id <> :idExcluido)
           """)
    boolean existeNombre(@Param("nombre") String nombre,
                         @Param("idExcluido") Long idExcluido);

    /** Cuántos productos vivos usan esta categoría. */
    @Query(value = """
           SELECT count(*) FROM productos
            WHERE categoria_id = :categoriaId
              AND deleted_at IS NULL
           """, nativeQuery = true)
    long contarProductosQueLaUsan(@Param("categoriaId") Long categoriaId);

    /** Proyección del listado. */
    interface FilaCategoria {
        Long getId();
        String getNombre();
        String getDescripcion();
        String getColor();
        boolean getActivo();
        long getProductos();
    }
}
