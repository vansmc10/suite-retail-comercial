package pe.suiteretail.usuario;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /**
     * Busca por correo para el login.
     *
     * <p>Se ejecuta ANTES de conocer la empresa —  averiguarla es lo que hace
     * el login— así que no hay contexto de tenant y las políticas RLS no
     * devolverían ninguna fila. Una consulta nativa tampoco ayuda: RLS actúa
     * en el motor, no en el ORM, y se aplica igual escriba uno JPQL o SQL.
     *
     * <p>Por eso llama a {@code app_usuario_para_login}, una función
     * {@code SECURITY DEFINER} creada en la migración V4 que sí puede leer la
     * tabla sin contexto. Es el único resquicio de ese tipo en todo el
     * sistema, y está acotado a devolver como mucho una fila por correo
     * exacto: no admite filtros ni permite recorrer la tabla.
     *
     * <p>Si el mismo correo existe en varias empresas, devuelve el primero
     * por id. Con la decisión de "usuario por empresa" esto solo ocurre si
     * una persona usa el mismo correo en dos negocios distintos; en ese caso
     * el login debe pedir también la empresa.
     */
    @Query(value = "SELECT * FROM app_usuario_para_login(:email)", nativeQuery = true)
    Optional<Usuario> buscarPorEmailParaLogin(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> bloquearPorId(@Param("id") Long id);

    Optional<Usuario> findByIdAndEliminadoEnIsNull(Long id);

    // ------------------------------------------------------------------
    //  Consola del superadministrador: usuarios de cada empresa
    // ------------------------------------------------------------------

    /** El usuario, solo si es de esa empresa. Uno de otra responde 404. */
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

    /**
     * ¿Hay ya un usuario vivo con este correo, en cualquier empresa?
     *
     * <p>El esquema admite el mismo correo en empresas distintas, pero el
     * login busca solo por correo y se quedaría con el primero que encuentre.
     * Para que nadie entre por error en el negocio equivocado, la consola no
     * deja repetir un correo en toda la plataforma.
     */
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
