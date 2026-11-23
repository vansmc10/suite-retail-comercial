package pe.suiteretail.cliente;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

/** API de Clientes. */
@RestController
@RequestMapping("/api/clientes")
public class ClienteController {

    private static final int MAXIMO_POR_PAGINA = 200;

    /** Sin cualificar: Spring Data antepone el alias de la consulta. */
    private static final Set<String> ORDENABLES =
            Set.of("nombre", "numero_documento", "credito_limite", "activo");

    private final ClienteService servicio;

    public ClienteController(ClienteService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('clientes','leer')")
    public Page<ClienteDtos.Resumen> listar(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Boolean activos,
            @RequestParam(required = false) Boolean conCredito,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "25") int tamano,
            @RequestParam(defaultValue = "nombre") String ordenarPor,
            @RequestParam(defaultValue = "asc") String direccion) {

        String columna = ORDENABLES.contains(ordenarPor) ? ordenarPor : "nombre";
        Sort.Direction sentido = "desc".equalsIgnoreCase(direccion)
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;

        return servicio.buscar(texto, activos, conCredito,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               Sort.by(sentido, columna)));
    }

    /** Lista plana para el desplegable de Ventas. */
    @GetMapping("/opciones")
    @PreAuthorize("@permisos.puede('clientes','leer')")
    public List<ClienteDtos.Opcion> opciones() {
        return servicio.opciones();
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permisos.puede('clientes','leer')")
    public ClienteDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisos.puede('clientes','crear')")
    public ClienteDtos.Detalle crear(@Valid @RequestBody ClienteDtos.Guardar datos) {
        return servicio.crear(datos);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permisos.puede('clientes','editar')")
    public ClienteDtos.Detalle actualizar(@PathVariable Long id,
                                          @Valid @RequestBody ClienteDtos.Guardar datos) {
        return servicio.actualizar(id, datos);
    }

    /** Baja lógica: sus ventas lo siguen nombrando. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisos.puede('clientes','anular')")
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }
}
