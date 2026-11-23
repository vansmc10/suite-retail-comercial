package pe.suiteretail.empresa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {

    /**
     * Carga la empresa durante el login.
     *
     * <p>Se ejecuta después de que {@code AuthService} haya fijado el contexto
     * de empresa, así que pasa por las políticas RLS como cualquier otra
     * consulta: devuelve la empresa del usuario o nada.
     */
    @Query(value = "SELECT * FROM empresas WHERE id = :id AND deleted_at IS NULL",
           nativeQuery = true)
    Optional<Empresa> buscarParaLogin(@Param("id") Long id);
}
