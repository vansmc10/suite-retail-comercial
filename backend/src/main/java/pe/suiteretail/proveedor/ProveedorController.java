package pe.suiteretail.proveedor;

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

/** API de Proveedores. */
@RestController
@RequestMapping("/api/proveedores")
public class ProveedorController {

    private static final int MAXIMO_POR_PAGINA = 200;

    /**
     * Columnas por las que se deja ordenar.
     *
     * <p>Va sin cualificar el alias: Spring Data le antepone el de la
     * consulta, así que pasar {@code p.razon_social} produciría
     * {@code p.p.razon_social}.
     */
    private static final Set<String> ORDENABLES =
            Set.of("razon_social", "numero_documento", "activo");

    private final ProveedorService servicio;

    public ProveedorController(ProveedorService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('proveedores','leer')")
    public Page<ProveedorDtos.Resumen> listar(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Boolean activos,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "25") int tamano,
            @RequestParam(defaultValue = "razon_social") String ordenarPor,
            @RequestParam(defaultValue = "asc") String direccion) {

        String columna = ORDENABLES.contains(ordenarPor) ? ordenarPor : "razon_social";
        Sort.Direction sentido = "desc".equalsIgnoreCase(direccion)
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;

        return servicio.buscar(texto, activos,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               Sort.by(sentido, columna)));
    }

    /** Lista plana para el desplegable de Compras. */
    @GetMapping("/opciones")
    @PreAuthorize("@permisos.puede('proveedores','leer')")
    public List<ProveedorDtos.Opcion> opciones() {
        return servicio.opciones();
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permisos.puede('proveedores','leer')")
    public ProveedorDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisos.puede('proveedores','crear')")
    public ProveedorDtos.Detalle crear(@Valid @RequestBody ProveedorDtos.Guardar datos) {
        return servicio.crear(datos);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permisos.puede('proveedores','editar')")
    public ProveedorDtos.Detalle actualizar(@PathVariable Long id,
                                            @Valid @RequestBody ProveedorDtos.Guardar datos) {
        return servicio.actualizar(id, datos);
    }

    /** Baja lógica: sus compras siguen nombrándolo. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisos.puede('proveedores','anular')")
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }
}
