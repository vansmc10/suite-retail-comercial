package pe.suiteretail.pago;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Consola del superadministrador: cobros de la plataforma. */
@RestController
@RequestMapping("/api/admin/pagos")
@PreAuthorize("hasRole('SUPERADMIN')")
public class PagoController {

    private final PagoService servicio;

    public PagoController(PagoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<PagoDtos.Fila> listar(@RequestParam(required = false) String periodo,
                                      @RequestParam(required = false) Long empresaId) {
        return servicio.listar(periodo, empresaId);
    }

    @GetMapping("/resumen")
    public PagoDtos.Resumen resumen() {
        return servicio.resumen();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PagoDtos.Fila registrar(@Valid @RequestBody PagoDtos.Registrar datos) {
        return servicio.registrar(datos);
    }

    @PatchMapping("/{id}/anular")
    public PagoDtos.Fila anular(@PathVariable Long id, @Valid @RequestBody PagoDtos.Anular datos) {
        return servicio.anular(id, datos);
    }
}
