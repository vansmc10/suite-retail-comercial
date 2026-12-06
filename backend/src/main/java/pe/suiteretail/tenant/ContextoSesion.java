package pe.suiteretail.tenant;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

/** Fija el contexto de empresa dentro de una transacción ya empezada. */
@Component
public class ContextoSesion {
    private final EntityManager entityManager;

    public ContextoSesion(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Declara que el resto de la transacción actúa como esta empresa. */
    public void fijarEmpresa(Long empresaId) {
        entityManager
                .createNativeQuery("SELECT set_config('app.empresa_id', :valor, true)")
                .setParameter("valor", empresaId == null ? "" : empresaId.toString())
                .getSingleResult();
    }

    /** Declara que el resto de la transacción actúa como superadministrador. */
    public void fijarSuperadmin() {
        entityManager
                .createNativeQuery("SELECT set_config('app.superadmin', 'on', true)")
                .getSingleResult();
    }
}
