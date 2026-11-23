package pe.suiteretail.proveedor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Acceso a proveedores.
 *
 * <p>Ninguna consulta filtra por empresa: lo hace PostgreSQL con las
 * políticas RLS a partir del contexto de la conexión.
 */
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    /**
     * Listado con búsqueda y paginación.
     *
     * <p>Busca por razón social sin tildes ni mayúsculas —  hay un índice GIN
     * trigram sobre esa misma expresión— y también por número de documento,
     * porque quien tiene la factura delante busca por el RUC.
     *
     * <p>Valen las tres reglas de las consultas nativas: alias en minúsculas
     * con guion bajo, ningún {@code ORDER BY} aquí (lo añade Spring Data
     * desde el {@code Pageable}, con el alias de la consulta delante) y
     * {@code CAST(:param AS tipo) IS NULL} para los filtros opcionales.
     */
    @Query(value = """
            SELECT p.id               AS id,
                   p.tipo_documento   AS tipo_documento,
                   p.numero_documento AS numero_documento,
                   p.razon_social     AS razon_social,
                   p.contacto         AS contacto,
                   p.telefono         AS telefono,
                   p.email            AS email,
                   p.activo           AS activo
              FROM proveedores p
             WHERE p.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(p.razon_social) LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR p.numero_documento ILIKE '%' || CAST(:texto AS text) || '%')
               AND (CAST(:soloActivos AS boolean) IS NULL OR p.activo = :soloActivos)
            """,
            countQuery = """
            SELECT count(*)
              FROM proveedores p
             WHERE p.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(p.razon_social) LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR p.numero_documento ILIKE '%' || CAST(:texto AS text) || '%')
               AND (CAST(:soloActivos AS boolean) IS NULL OR p.activo = :soloActivos)
            """,
            nativeQuery = true)
    Page<FilaProveedor> buscar(@Param("texto") String texto,
                               @Param("soloActivos") Boolean soloActivos,
                               Pageable pagina);

    /**
     * Proveedores vivos y activos, por orden alfabético.
     *
     * <p>Para el desplegable de Compras. Es una consulta derivada y no la
     * paginada de arriba porque un desplegable no tiene páginas: o están
     * todos o la lista miente por omisión.
     */
    List<Proveedor> findByEliminadoEnIsNullAndActivoTrueOrderByRazonSocialAsc();

    /** Un proveedor vivo por id. RLS garantiza que sea de la empresa en curso. */
    Optional<Proveedor> findByIdAndEliminadoEnIsNull(Long id);

    /**
     * ¿Ya hay otro proveedor vivo con este documento?
     *
     * <p>La garantía real es el índice único parcial de la migración V7.
     * Esto solo sirve para devolver un mensaje claro en vez de dejar que
     * explote una violación de restricción.
     */
    @Query("""
           select count(p) > 0 from Proveedor p
            where p.numeroDocumento = :documento
              and p.eliminadoEn is null
              and (:idExcluido is null or p.id <> :idExcluido)
           """)
    boolean existeDocumento(@Param("documento") String documento,
                            @Param("idExcluido") Long idExcluido);

    /** El otro proveedor que ya usa ese documento, para nombrarlo en el error. */
    @Query("""
           select p.razonSocial from Proveedor p
            where p.numeroDocumento = :documento
              and p.eliminadoEn is null
            order by p.id
            limit 1
           """)
    Optional<String> quienUsaElDocumento(@Param("documento") String documento);

    interface FilaProveedor {
        Long getId();
        String getTipoDocumento();
        String getNumeroDocumento();
        String getRazonSocial();
        String getContacto();
        String getTelefono();
        String getEmail();
        boolean getActivo();
    }
}
