package pe.suiteretail.plan;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Consola del superadministrador: los planes que vende la plataforma. */
@RestController
@RequestMapping("/api/admin/planes")
@PreAuthorize("hasRole('SUPERADMIN')")
public class PlanController {

    private final PlanService servicio;

    public PlanController(PlanService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<PlanDtos.Resumen> listar() {
        return servicio.listar();
    }

    /** Todos los módulos del sistema, para marcar los de un plan. */
    @GetMapping("/modulos")
    public List<PlanDtos.Modulo> modulos() {
        return servicio.catalogoDeModulos();
    }

    @GetMapping("/{id}")
    public PlanDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlanDtos.Detalle crear(@Valid @RequestBody PlanDtos.Guardar datos) {
        return servicio.crear(datos);
    }

    @PutMapping("/{id}")
    public PlanDtos.Detalle actualizar(@PathVariable Long id,
                                       @Valid @RequestBody PlanDtos.Guardar datos) {
        return servicio.actualizar(id, datos);
    }

    @PatchMapping("/{id}/estado")
    public PlanDtos.Detalle cambiarEstado(@PathVariable Long id,
                                          @Valid @RequestBody PlanDtos.Estado estado) {
        return servicio.cambiarEstado(id, estado.activo());
    }
}
