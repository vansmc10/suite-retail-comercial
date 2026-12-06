package pe.suiteretail.usuario;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Acceso a roles. */
public interface RolRepository extends JpaRepository<Rol, Long> {
    /** Un rol de sistema por su slug. */
    Optional<Rol> findFirstByEmpresaIdIsNullAndSlug(String slug);
}
