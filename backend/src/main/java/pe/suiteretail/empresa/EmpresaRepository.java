package pe.suiteretail.empresa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Acceso a empresas. */
public interface EmpresaRepository extends JpaRepository<Empresa, Long> {
    /** Carga la empresa durante el login. */
    @Query(value = "SELECT * FROM empresas WHERE id = :id AND deleted_at IS NULL",
           nativeQuery = true)
    Optional<Empresa> buscarParaLogin(@Param("id") Long id);

    Optional<Empresa> findByIdAndEliminadoEnIsNull(Long id);

    /** Listado de la consola SaaS, con el nombre del rubro y del plan y cuántos usuarios tiene cada empresa. */
    @Query(value = """
            SELECT e.id                AS id,
                   e.razon_social      AS razon_social,
                   e.nombre_comercial  AS nombre_comercial,
                   e.ruc               AS ruc,
                   r.nombre            AS rubro,
                   p.nombre            AS plan,
                   round(p.precio / CASE p.ciclo
                                      WHEN 'trimestral' THEN 3
                                      WHEN 'semestral'  THEN 6
                                      WHEN 'anual'      THEN 12
                                      ELSE 1 END, 2) AS plan_precio_mensual,
                   e.activo            AS activo,
                   to_char(e.fecha_vencimiento, 'YYYY-MM-DD') AS fecha_vencimiento,
                   (SELECT count(*)
                      FROM users u
                     WHERE u.empresa_id = e.id
                       AND u.deleted_at IS NULL) AS usuarios
              FROM empresas e
              JOIN rubros r      ON r.id = e.rubro_id
              LEFT JOIN planes p ON p.id = e.plan_id
             WHERE e.deleted_at IS NULL
               AND (CAST(:texto AS text) IS NULL
                    OR normalizar(e.razon_social) LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR normalizar(coalesce(e.nombre_comercial, ''))
                           LIKE '%' || normalizar(CAST(:texto AS text)) || '%'
                    OR e.ruc LIKE '%' || CAST(:texto AS text) || '%')
               AND (CAST(:activas AS boolean) IS NULL OR e.activo = :activas)
             ORDER BY coalesce(e.nombre_comercial, e.razon_social)
            """, nativeQuery = true)
    List<FilaEmpresa> listarParaConsola(@Param("texto") String texto,
                                        @Param("activas") Boolean activas);

    /** ¿Otra empresa viva usa ya este RUC?. */
    @Query(value = """
            SELECT count(*) > 0
              FROM empresas
             WHERE ruc = :ruc
               AND deleted_at IS NULL
               AND (CAST(:idExcluido AS bigint) IS NULL OR id <> :idExcluido)
            """, nativeQuery = true)
    boolean existeRuc(@Param("ruc") String ruc, @Param("idExcluido") Long idExcluido);

    /** Nombres para mostrar en la ficha. */
    @Query(value = """
            SELECT r.nombre AS rubro, p.nombre AS plan, p.max_usuarios AS max_usuarios
              FROM empresas e
              JOIN rubros r      ON r.id = e.rubro_id
              LEFT JOIN planes p ON p.id = e.plan_id
             WHERE e.id = :id
            """, nativeQuery = true)
    Optional<FilaPlan> rubroYPlanDe(@Param("id") Long id);

    /** Todo negocio necesita al menos un almacén. */
    @Modifying
    @Query(value = """
            INSERT INTO almacenes (empresa_id, nombre, direccion, principal)
            VALUES (:empresaId, 'Tienda Principal', CAST(:direccion AS varchar), true)
            """, nativeQuery = true)
    void crearAlmacenPrincipal(@Param("empresaId") Long empresaId,
                               @Param("direccion") String direccion);

    /** Unidades de medida con su código SUNAT (catálogo 03). */
    @Modifying
    @Query(value = """
            INSERT INTO unidades (empresa_id, nombre, abreviatura, codigo_sunat)
            SELECT :empresaId, u.nombre, u.abrev, u.sunat
              FROM (VALUES ('Unidad','UND','NIU'),
                           ('Kilogramo','KG','KGM'),
                           ('Litro','L','LTR'),
                           ('Metro','M','MTR'),
                           ('Caja','CJA','BX'),
                           ('Docena','DOC','DZN')) AS u(nombre, abrev, sunat)
            """, nativeQuery = true)
    void crearUnidadesBase(@Param("empresaId") Long empresaId);

    /** Series y correlativos iniciales, todos en cero. */
    @Modifying
    @Query(value = """
            INSERT INTO correlativos (empresa_id, tipo, serie, ultimo, longitud)
            SELECT :empresaId, c.tipo, c.serie, 0, c.longitud
              FROM (VALUES ('venta','B001',8),
                           ('venta','F001',8),
                           ('compra','C001',8),
                           ('devolucion','',8),
                           ('nota_credito','BC01',8),
                           ('nota_credito','FC01',8),
                           ('pedido','',5),
                           ('traslado','',5),
                           ('ruta','',5),
                           ('orden_importacion','',5)) AS c(tipo, serie, longitud)
            """, nativeQuery = true)
    void crearCorrelativos(@Param("empresaId") Long empresaId);

    /** Facturación electrónica. */
    @Modifying
    @Query(value = """
            INSERT INTO facturacion_configs (empresa_id, habilitada, proveedor, entorno,
                                             ruc, razon_social, nombre_comercial,
                                             direccion_fiscal)
            SELECT e.id, false, 'ninguno', 'beta',
                   e.ruc, e.razon_social, e.nombre_comercial, e.direccion
              FROM empresas e
             WHERE e.id = :empresaId
            """, nativeQuery = true)
    void crearConfigFacturacion(@Param("empresaId") Long empresaId);

    /** Una fila del listado de la consola. */
    interface FilaEmpresa {
        Long getId();
        String getRazonSocial();
        String getNombreComercial();
        String getRuc();
        String getRubro();
        String getPlan();
        java.math.BigDecimal getPlanPrecioMensual();
        boolean getActivo();
        String getFechaVencimiento();
        long getUsuarios();
    }

    interface FilaPlan {
        String getRubro();
        String getPlan();
        Integer getMaxUsuarios();
    }
}
