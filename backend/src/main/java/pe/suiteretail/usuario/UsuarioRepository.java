package pe.suiteretail.usuario;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    /** Busca por correo para el login. */
    @Query(value = "SELECT * FROM app_usuario_para_login(:email)", nativeQuery = true)
    Optional<Usuario> buscarPorEmailParaLogin(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> bloquearPorId(@Param("id") Long id);

    Optional<Usuario> findByIdAndEliminadoEnIsNull(Long id);

    /** El usuario, solo si es de esa empresa. */
    Optional<Usuario> findByIdAndEmpresaIdAndEliminadoEnIsNull(Long id, Long empresaId);

    /** Los usuarios de una empresa, con su rol, para la ficha de la consola. */
    @Query(value = """
            SELECT u.id         AS id,
                   u.nombre     AS nombre,
                   u.email      AS email,
                   u.cargo      AS cargo,
                   r.slug       AS rol,
                   r.nombre     AS rol_nombre,
                   u.activo     AS activo,
                   to_char(u.ultimo_acceso_at AT TIME ZONE 'America/Lima',
                           'YYYY-MM-DD"T"HH24:MI') AS ultimo_acceso
              FROM users u
              LEFT JOIN roles r ON r.id = u.rol_id
             WHERE u.empresa_id = :empresaId
               AND u.deleted_at IS NULL
             ORDER BY u.id
            """, nativeQuery = true)
    List<FilaUsuario> listarDeEmpresa(@Param("empresaId") Long empresaId);

    /** ¿Hay ya un usuario vivo con este correo, en cualquier empresa?. */
    @Query(value = """
            SELECT count(*) > 0
              FROM users
             WHERE lower(email) = lower(:email)
               AND deleted_at IS NULL
            """, nativeQuery = true)
    boolean existeEmail(@Param("email") String email);

    @Query(value = """
            SELECT count(*)
              FROM users
             WHERE empresa_id = :empresaId
               AND deleted_at IS NULL
               AND activo
            """, nativeQuery = true)
    long contarActivos(@Param("empresaId") Long empresaId);

    @Query(value = """
            SELECT count(*)
              FROM users u
              JOIN roles r ON r.id = u.rol_id
             WHERE u.empresa_id = :empresaId
               AND u.deleted_at IS NULL
               AND u.activo
               AND r.slug = 'administrador'
            """, nativeQuery = true)
    long contarAdministradoresActivos(@Param("empresaId") Long empresaId);

    interface FilaUsuario {
        Long getId();
        String getNombre();
        String getEmail();
        String getCargo();
        String getRol();
        String getRolNombre();
        boolean getActivo();
        String getUltimoAcceso();
    }
}
