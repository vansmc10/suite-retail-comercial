package pe.suiteretail.categoria;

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

/**
 * API del módulo de Categorías.
 *
 * <p>Mismo patrón que Productos: permisos declarados por operación, tope de
 * paginación y lista cerrada de columnas de orden.
 */
@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

    private static final int MAXIMO_POR_PAGINA = 200;

    private final CategoriaService servicio;

    public CategoriaController(CategoriaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('categorias','leer')")
    public Page<CategoriaDtos.Resumen> listar(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Boolean activas,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamano,
            @RequestParam(defaultValue = "nombre") String ordenarPor,
            @RequestParam(defaultValue = "asc") String direccion) {

        Sort orden = Sort.by(
                "desc".equalsIgnoreCase(direccion) ? Sort.Direction.DESC : Sort.Direction.ASC,
                columnaOrden(ordenarPor));

        return servicio.buscar(texto, activas,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               orden));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permisos.puede('categorias','leer')")
    public CategoriaDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisos.puede('categorias','crear')")
    public CategoriaDtos.Detalle crear(@Valid @RequestBody CategoriaDtos.Guardar datos) {
        return servicio.crear(datos);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permisos.puede('categorias','editar')")
    public CategoriaDtos.Detalle actualizar(@PathVariable Long id,
                                            @Valid @RequestBody CategoriaDtos.Guardar datos) {
        return servicio.actualizar(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisos.puede('categorias','anular')")
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }

    /**
     * Columnas por las que se permite ordenar, sin cualificar.
     *
     * <p>No se puede ordenar por número de productos: es una subconsulta del
     * SELECT, y Spring Data antepondría el alias de la tabla generando
     * {@code c.productos}, que no existe. Misma razón que el stock en
     * Productos.
     */
    private static String columnaOrden(String pedido) {
        return switch (pedido == null ? "" : pedido.toLowerCase()) {
            case "activo", "activas" -> "activo";
            default -> "nombre";
        };
    }
}
