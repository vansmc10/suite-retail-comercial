package pe.suiteretail.usuario;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Acceso a roles. */
public interface RolRepository extends JpaRepository<Rol, Long> {

    /**
     * Un rol de sistema por su slug: administrador, cajero o almacenero.
     *
     * <p>Los roles de sistema tienen {@code empresa_id} nulo y los comparten
     * todas las empresas; sus permisos vienen de V2.
     */
    Optional<Rol> findFirstByEmpresaIdIsNullAndSlug(String slug);
}
