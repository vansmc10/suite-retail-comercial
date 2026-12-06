package pe.suiteretail.ajuste;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API de Ajustes de inventario. */
@RestController
@RequestMapping("/api/ajustes")
public class AjusteController {
    private static final int MAXIMO_POR_PAGINA = 200;

    private final AjusteService servicio;

    public AjusteController(AjusteService servicio) {
        this.servicio = servicio;
    }

    /** Registra un ajuste. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisos.puede('ajustes','anular')")
    public AjusteDtos.Resultado registrar(@Valid @RequestBody AjusteDtos.Guardar datos) {
        return servicio.registrar(datos);
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('ajustes','leer')")
    public Page<AjusteDtos.Movimiento> historial(
            @RequestParam(required = false) Long productoId,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "25") int tamano) {
        return servicio.historial(productoId,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               Sort.by(Sort.Direction.DESC, "fecha")));
    }
}
