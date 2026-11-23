package pe.suiteretail.usuario;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
