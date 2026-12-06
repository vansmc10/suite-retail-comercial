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

/** El menú lateral que corresponde a quien pregunta. */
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
            visibles = List.of();
            permisosPorModulo = Map.of();
        } else if (usuario.rolId() == null) {
            visibles = List.of();
            permisosPorModulo = Map.of();
        } else {
            visibles = modulos.menuDe(usuario.empresaId(), usuario.rolId());
            permisosPorModulo = permisos.permisosDelUsuarioActual();
        }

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

    /** Un grupo del menú con sus módulos. */
    public record GrupoMenu(String grupo, List<ModuloMenu> modulos) { }

    public record ModuloMenu(
            String slug,
            String nombre,
            String icono,
            String ruta,
            boolean nucleo,
            Permisos permisos) { }
}
