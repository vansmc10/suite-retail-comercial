package pe.suiteretail.proveedor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Acceso a proveedores. */
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {
    /** Listado con búsqueda y paginación. */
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

    /** Proveedores vivos y activos, por orden alfabético. */
    List<Proveedor> findByEliminadoEnIsNullAndActivoTrueOrderByRazonSocialAsc();

    /** Un proveedor vivo por id. */
    Optional<Proveedor> findByIdAndEliminadoEnIsNull(Long id);

    /** ¿Ya hay otro proveedor vivo con este documento?. */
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
