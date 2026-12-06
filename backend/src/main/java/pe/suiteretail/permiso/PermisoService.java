package pe.suiteretail.permiso;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import pe.suiteretail.modulo.ModuloRepository;
import pe.suiteretail.security.UsuarioAutenticado;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Responde a "¿puede este usuario hacer esto en este módulo?". */
@Service("permisos")
public class PermisoService {
    /** Cuánto se fía de lo cacheado antes de volver a preguntar. */
    private static final Duration VIGENCIA = Duration.ofMinutes(1);

    private final ModuloRepository modulos;
    private final Map<Long, Entrada> cache = new ConcurrentHashMap<>();

    private record Entrada(Map<String, Permisos> porModulo, Instant expira) {
        boolean vigente() {
            return Instant.now().isBefore(expira);
        }
    }

    public PermisoService(ModuloRepository modulos) {
        this.modulos = modulos;
    }

    /** Comprueba un permiso para el usuario de la petición en curso. */
    public boolean puede(String moduloSlug, String accion) {
        return permisosSobre(moduloSlug).permite(Permisos.Accion.desde(accion));
    }

    /** Los cuatro permisos del usuario actual sobre un módulo. */
    public Permisos permisosSobre(String moduloSlug) {
        UsuarioAutenticado usuario = actual();
        if (usuario == null) {
            return Permisos.NINGUNO;
        }
        if (usuario.superadmin()) {
            return Permisos.NINGUNO;
        }
        if (usuario.rolId() == null) {
            return Permisos.NINGUNO;
        }
        return permisosDeRol(usuario.rolId()).getOrDefault(moduloSlug, Permisos.NINGUNO);
    }

    /** Todos los permisos del usuario actual, para pintar el menú. */
    public Map<String, Permisos> permisosDelUsuarioActual() {
        UsuarioAutenticado usuario = actual();
        if (usuario == null || usuario.superadmin() || usuario.rolId() == null) {
            return Map.of();
        }
        return permisosDeRol(usuario.rolId());
    }

    /** Olvida lo cacheado de un rol. */
    public void invalidar(Long rolId) {
        cache.remove(rolId);
    }

    private Map<String, Permisos> permisosDeRol(Long rolId) {
        Entrada entrada = cache.get(rolId);
        if (entrada != null && entrada.vigente()) {
            return entrada.porModulo();
        }

        Map<String, Permisos> leidos = new HashMap<>();
        for (var fila : modulos.permisosDe(rolId)) {
            leidos.put(fila.getSlug(), new Permisos(
                    fila.getLeer(), fila.getCrear(), fila.getEditar(), fila.getAnular()));
        }

        Map<String, Permisos> inmutable = Map.copyOf(leidos);
        cache.put(rolId, new Entrada(inmutable, Instant.now().plus(VIGENCIA)));
        return inmutable;
    }

    private UsuarioAutenticado actual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            return u;
        }
        return null;
    }
}
