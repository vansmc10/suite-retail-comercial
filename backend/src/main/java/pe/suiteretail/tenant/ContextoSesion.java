package pe.suiteretail.tenant;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

/**
 * Fija el contexto de empresa dentro de una transacción ya empezada.
 *
 * <p>Lo normal es que {@link TenantDataSource} lo fije al tomar la conexión
 * del pool, porque para entonces el filtro JWT ya sabe de qué empresa es la
 * petición. El login es la excepción: empieza sin saberlo —  averiguarlo es
 * justamente lo que hace— y necesita fijarlo a mitad de camino, en cuanto
 * verifica la contraseña y antes de leer la empresa y el rol.
 *
 * <p>Se usa {@code set_config(..., true)}, que es <em>local a la
 * transacción</em>: PostgreSQL lo revierte solo al hacer commit o rollback.
 * Así la conexión vuelve limpia al pool incluso si el login falla a mitad,
 * sin depender de que alguien se acuerde de deshacerlo.
 */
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
