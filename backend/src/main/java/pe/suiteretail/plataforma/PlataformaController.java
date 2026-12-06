package pe.suiteretail.plataforma;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Consola del superadministrador: el tablero de toda la plataforma. */
@RestController
@RequestMapping("/api/admin/dashboard")
@PreAuthorize("hasRole('SUPERADMIN')")
public class PlataformaController {

    private final PlataformaService servicio;

    public PlataformaController(PlataformaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public PlataformaDtos.Tablero tablero() {
        return servicio.tablero();
    }
}
