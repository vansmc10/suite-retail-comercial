package pe.suiteretail.cliente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Acceso a clientes. RLS acota todas las consultas a la empresa en curso. */
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    /**
     * Listado con búsqueda y paginación.
     *
     * <p>Busca por nombre sin tildes ni mayúsculas —  hay un índice GIN
     * trigram sobre esa expresión— y también por documento y por teléfono:
     * en el mostrador se busca al cliente por el número que uno recuerda.
     *
     * <p>Valen las tres reglas de las consultas nativas: alias en minúsculas
     * con guion bajo, ningún {@code ORDER BY} aquí, y
     * {@code CAST(:param AS tipo) IS NULL} para los filtros opcionales.
     */
    @Query(value = """
            SELECT c.id               AS id,
                   c.tipo_documento   AS tipo_documento,
                   c.numero_documento AS numero_documento,
                   c.nombre           AS nombre,
                   c.telefono         AS telefono,
                   c.email            AS email,
                   c.credito_limite   AS credito_limite,
                   c.activo           AS activo
              FROM clientes c
             WHERE c.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(c.nombre) LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR c.numero_documento ILIKE '%' || CAST(:texto AS text) || '%'
                    OR c.telefono ILIKE '%' || CAST(:texto AS text) || '%')
               AND (CAST(:soloActivos AS boolean) IS NULL OR c.activo = :soloActivos)
               AND (CAST(:soloCredito AS boolean) IS NOT TRUE OR c.credito_limite > 0)
            """,
            countQuery = """
            SELECT count(*)
              FROM clientes c
             WHERE c.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(c.nombre) LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR c.numero_documento ILIKE '%' || CAST(:texto AS text) || '%'
                    OR c.telefono ILIKE '%' || CAST(:texto AS text) || '%')
               AND (CAST(:soloActivos AS boolean) IS NULL OR c.activo = :soloActivos)
               AND (CAST(:soloCredito AS boolean) IS NOT TRUE OR c.credito_limite > 0)
            """,
            nativeQuery = true)
    Page<FilaCliente> buscar(@Param("texto") String texto,
                             @Param("soloActivos") Boolean soloActivos,
                             @Param("soloCredito") Boolean soloCredito,
                             Pageable pagina);

    /** Para el desplegable de Ventas: todos, en orden, sin paginar. */
    List<Cliente> findByEliminadoEnIsNullAndActivoTrueOrderByNombreAsc();

    Optional<Cliente> findByIdAndEliminadoEnIsNull(Long id);

    /**
     * ¿Ya hay otro cliente vivo con este documento?
     *
     * <p>La garantía real es el índice único parcial de V8; esto solo sirve
     * para dar un mensaje claro en vez de dejar que explote la restricción.
     */
    @Query("""
           select count(c) > 0 from Cliente c
            where c.numeroDocumento = :documento
              and c.eliminadoEn is null
              and (:idExcluido is null or c.id <> :idExcluido)
           """)
    boolean existeDocumento(@Param("documento") String documento,
                            @Param("idExcluido") Long idExcluido);

    /** Quién lo tiene, para nombrarlo en el error. */
    @Query("""
           select c.nombre from Cliente c
            where c.numeroDocumento = :documento
              and c.eliminadoEn is null
            order by c.id
            limit 1
           """)
    Optional<String> quienUsaElDocumento(@Param("documento") String documento);

    interface FilaCliente {
        Long getId();
        String getTipoDocumento();
        String getNumeroDocumento();
        String getNombre();
        String getTelefono();
        String getEmail();
        java.math.BigDecimal getCreditoLimite();
        boolean getActivo();
    }
}
