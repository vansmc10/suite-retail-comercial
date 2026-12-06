package pe.suiteretail.suscripcion;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Consola del superadministrador: cobrar suscripciones y reimprimir tickets. */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SUPERADMIN')")
public class SuscripcionController {

    private final SuscripcionService servicio;

    public SuscripcionController(SuscripcionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/empresas/{empresaId}/suscripciones")
    public List<SuscripcionDtos.Vista> historial(@PathVariable Long empresaId) {
        return servicio.historial(empresaId);
    }

    /** Cobra una suscripción: devuelve el ticket listo para imprimir. */
    @PostMapping("/empresas/{empresaId}/suscripciones")
    @ResponseStatus(HttpStatus.CREATED)
    public SuscripcionDtos.Ticket generar(@PathVariable Long empresaId,
                                          @Valid @RequestBody SuscripcionDtos.Generar datos) {
        return servicio.generar(empresaId, datos);
    }

    @GetMapping("/suscripciones/{id}/ticket")
    public SuscripcionDtos.Ticket ticket(@PathVariable Long id) {
        return servicio.ticket(id);
    }
}
