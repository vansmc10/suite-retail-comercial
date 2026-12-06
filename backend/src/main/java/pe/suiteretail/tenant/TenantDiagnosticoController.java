package pe.suiteretail.tenant;

import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Comprueba de punta a punta que el contexto de tenant llega a la base.
 *
 * <p>Devuelve lo que PostgreSQL ve en la conexión de esta petición. Si
 * {@code empresaEnBaseDeDatos} coincide con la del token, la cadena
 * JWT → TenantContext → TenantDataSource → RLS está funcionando.
 *
 * <p>Pensado para la puesta en marcha y para la prueba de integración que
 * verifica la cadena completa. No existe con el perfil {@code prod}: allí la
 * ruta responde 404.
 */
@Profile("!prod")
@RestController
@RequestMapping("/api/diagnostico")
public class TenantDiagnosticoController {

    private final EntityManager entityManager;

    public TenantDiagnosticoController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @GetMapping("/tenant")
    @Transactional(readOnly = true)
    public Map<String, Object> tenant() {
        Object empresaEnBase = entityManager
                .createNativeQuery("SELECT current_setting('app.empresa_id', true)")
                .getSingleResult();
        Object superadminEnBase = entityManager
                .createNativeQuery("SELECT current_setting('app.superadmin', true)")
                .getSingleResult();
        Object usuarioBase = entityManager
                .createNativeQuery("SELECT current_user")
                .getSingleResult();

        return Map.of(
                "empresaEnContexto", String.valueOf(TenantContext.empresaId()),
                "empresaEnBaseDeDatos", String.valueOf(empresaEnBase),
                "superadminEnBaseDeDatos", String.valueOf(superadminEnBase),
                "usuarioBaseDeDatos", String.valueOf(usuarioBase));
    }
}
