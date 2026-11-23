package pe.suiteretail.dashboard;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Pantalla de inicio.
 *
 * <p>Solo lectura, un único endpoint. A diferencia de Productos o
 * Categorías no hay más acciones que mirar, así que el único permiso en
 * juego es el de lectura del módulo {@code dashboard} — que todos los roles
 * de sistema tienen.
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService servicio;

    public DashboardController(DashboardService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('dashboard','leer')")
    public DashboardDtos.Resumen resumen() {
        return servicio.resumen();
    }
}
