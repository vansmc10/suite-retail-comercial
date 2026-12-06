package pe.suiteretail.modulo;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.suiteretail.permiso.PermisoService;
import pe.suiteretail.permiso.Permisos;
import pe.suiteretail.security.UsuarioAutenticado;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * El menú lateral que corresponde a quien pregunta.
 *
 * <p>No es una lista fija: cada empresa ve los módulos de su rubro que entran
 * en su plan, y de esos, solo los que su rol puede leer. Un cajero de un
 * minimarket y un almacenero de una ferretería ven menús distintos aunque
 * sea el mismo sistema.
 *
 * <p>Devuelve también los cuatro permisos de cada módulo, para que el frontend
 * pueda ocultar el botón de "Nuevo" a quien no puede crear. Eso es comodidad
 * visual, no seguridad: la comprobación de verdad está en cada endpoint, y
 * esconder un botón nunca impidió a nadie llamar a la API.
 */
@RestController
@RequestMapping("/api/me")
public class MenuController {

    private final ModuloRepository modulos;
    private final PermisoService permisos;

    public MenuController(ModuloRepository modulos, PermisoService permisos) {
        this.modulos = modulos;
        this.permisos = permisos;
    }

    @GetMapping("/menu")
    @Transactional(readOnly = true)
    public List<GrupoMenu> menu(@AuthenticationPrincipal UsuarioAutenticado usuario) {

        List<Modulo> visibles;
        Map<String, Permisos> permisosPorModulo;

        if (usuario.superadmin()) {
            // El superadministrador administra la plataforma, no opera ningún
            // negocio: su menú es el de la consola SaaS, que el frontend
            // dibuja por su cuenta. Mostrarle los módulos de negocio lo
            // llevaba a pantallas con los datos de todas las empresas
            // mezclados, porque para él la RLS no filtra.
            visibles = List.of();
            permisosPorModulo = Map.of();
        } else if (usuario.rolId() == null) {
            visibles = List.of();
            permisosPorModulo = Map.of();
        } else {
            visibles = modulos.menuDe(usuario.empresaId(), usuario.rolId());
            permisosPorModulo = permisos.permisosDelUsuarioActual();
        }

        // LinkedHashMap para conservar el orden que trae la consulta: los
        // grupos salen ya ordenados por grupo y orden, y el menú debe
        // respetarlo.
        Map<String, List<ModuloMenu>> porGrupo = new LinkedHashMap<>();
        for (Modulo m : visibles) {
            Permisos p = permisosPorModulo.getOrDefault(m.getSlug(), Permisos.NINGUNO);

            porGrupo.computeIfAbsent(m.getGrupo(), g -> new ArrayList<>())
                    .add(new ModuloMenu(
                            m.getSlug(), m.getNombre(), m.getIcono(), m.getRuta(),
                            m.isNucleo(), p));
        }

        List<GrupoMenu> grupos = new ArrayList<>();
        porGrupo.forEach((nombre, lista) -> grupos.add(new GrupoMenu(nombre, lista)));

        return grupos;
    }

    /**
     * Un grupo del menú con sus módulos.
     *
     * <p>Se devuelve un array plano y no un objeto que lo envuelva, porque es
     * lo que el frontend ya consume. Envolverlo obligaría a tocar el servicio,
     * el modelo y la plantilla del sidebar para no ganar nada.
     */
    public record GrupoMenu(String grupo, List<ModuloMenu> modulos) { }

    public record ModuloMenu(
            String slug,
            String nombre,
            String icono,
            String ruta,
            boolean nucleo,
            Permisos permisos) { }
}
