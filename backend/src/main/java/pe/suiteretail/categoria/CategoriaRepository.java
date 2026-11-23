package pe.suiteretail.categoria;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Categorías.
 *
 * <p>Ninguna consulta filtra por empresa: lo hace PostgreSQL con las
 * políticas RLS, a partir del contexto que fija {@code TenantDataSource}.
 */
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    Optional<Categoria> findByIdAndEliminadoEnIsNull(Long id);

    /** Para el desplegable del formulario de productos. */
    List<Categoria> findByEliminadoEnIsNullAndActivoTrueOrderByNombreAsc();

    /**
     * Listado con búsqueda, paginado, con cuántos productos usa cada una.
     *
     * <p>El recuento va en la misma consulta por el motivo de siempre: pedir
     * veinte categorías y luego veinte consultas más para contar sus
     * productos es el problema N+1 de manual.
     *
     * <p>Alias en minúsculas con guion bajo, y el ORDER BY fuera de la
     * consulta: lo añade Spring Data desde el Pageable anteponiendo el alias
     * {@code c}, así que el controlador pasa nombres sin cualificar.
     */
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

    /**
     * ¿Hay otra categoría viva con este nombre?
     *
     * <p>Sin distinguir mayúsculas, igual que el índice único de la base
     * (migración V6): "Bebidas" y "bebidas" son la misma para cualquiera que
     * mire la lista. Esto existe solo para dar un mensaje claro; la garantía
     * real es el índice.
     */
    @Query("""
           select count(c) > 0 from Categoria c
            where lower(c.nombre) = lower(:nombre)
              and c.eliminadoEn is null
              and (:idExcluido is null or c.id <> :idExcluido)
           """)
    boolean existeNombre(@Param("nombre") String nombre,
                         @Param("idExcluido") Long idExcluido);

    /**
     * Cuántos productos vivos usan esta categoría.
     *
     * <p>Decide si se puede dar de baja. La clave foránea está declarada
     * {@code ON DELETE SET NULL}, pero aquí no se borran filas, así que esa
     * cláusula nunca actúa: sin esta comprobación, los productos quedarían
     * apuntando a una categoría invisible.
     */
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
