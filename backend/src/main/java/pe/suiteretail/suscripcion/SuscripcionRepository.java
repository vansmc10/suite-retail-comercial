package pe.suiteretail.suscripcion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Acceso a las suscripciones de las empresas cliente. */
public interface SuscripcionRepository extends JpaRepository<Suscripcion, Long> {

    /** El historial de una empresa, de la más reciente a la más antigua. */
    List<Suscripcion> findByEmpresaIdOrderByFechaCompraDescIdDesc(Long empresaId);
}
