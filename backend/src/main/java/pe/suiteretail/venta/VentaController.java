package pe.suiteretail.venta;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * API de Ventas.
 *
 * <p>Sin PUT ni DELETE: una venta emitió un comprobante, movió stock y ocupó
 * un correlativo. Se anula, no se edita ni se borra.
 */
@RestController
@RequestMapping("/api/ventas")
public class VentaController {

    private static final int MAXIMO_POR_PAGINA = 200;

    private final VentaService servicio;

    public VentaController(VentaService servicio) {
        this.servicio = servicio;
    }

    /** Registrar una venta es trabajo de cajero: exige el permiso de crear. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisos.puede('ventas','crear')")
    public VentaDtos.Resultado registrar(@Valid @RequestBody VentaDtos.Guardar datos) {
        return servicio.registrar(datos);
    }

    /**
     * Anula una venta y devuelve la mercadería.
     *
     * <p>Exige el permiso de anular, que el cajero no tiene. Era uno de los
     * huecos que este sistema cierra: quien cobra no puede deshacer un cobro.
     */
    @PostMapping("/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisos.puede('ventas','anular')")
    public void anular(@PathVariable Long id) {
        servicio.anular(id);
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('ventas','leer')")
    public Page<VentaDtos.Resumen> listar(
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "25") int tamano) {

        return servicio.buscar(clienteId, estado, tipo, desde, hasta,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               Sort.by(Sort.Direction.DESC, "fecha")));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permisos.puede('ventas','leer')")
    public VentaDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }
}
