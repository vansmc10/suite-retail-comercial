package pe.suiteretail.producto;

import jakarta.validation.Valid;
import pe.suiteretail.categoria.CategoriaRepository;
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

/** API del módulo de Productos. */
@RestController
@RequestMapping("/api/productos")
public class ProductoController {
    private static final int MAXIMO_POR_PAGINA = 200;

    private final ProductoService servicio;
    private final CategoriaRepository categorias;
    private final UnidadRepository unidades;

    public ProductoController(ProductoService servicio,
                              CategoriaRepository categorias,
                              UnidadRepository unidades) {
        this.servicio = servicio;
        this.categorias = categorias;
        this.unidades = unidades;
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('productos','leer')")
    public Page<ProductoDtos.Resumen> listar(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Boolean activos,
            @RequestParam(required = false) Boolean bajoMinimo,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano,
            @RequestParam(defaultValue = "nombre") String ordenarPor,
            @RequestParam(defaultValue = "asc") String direccion) {
        Sort orden = Sort.by(
                "desc".equalsIgnoreCase(direccion) ? Sort.Direction.DESC : Sort.Direction.ASC,
                columnaOrden(ordenarPor));

        return servicio.buscar(texto, categoriaId, activos, bajoMinimo,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               orden));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permisos.puede('productos','leer')")
    public ProductoDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisos.puede('productos','crear')")
    public ProductoDtos.Detalle crear(@Valid @RequestBody ProductoDtos.Guardar datos) {
        return servicio.crear(datos);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permisos.puede('productos','editar')")
    public ProductoDtos.Detalle actualizar(@PathVariable Long id,
                                           @Valid @RequestBody ProductoDtos.Guardar datos) {
        return servicio.actualizar(id, datos);
    }

    /** Baja lógica. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisos.puede('productos','anular')")
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }

    /** Categorías activas, para el desplegable del formulario. */
    @GetMapping("/categorias")
    @PreAuthorize("@permisos.puede('productos','leer')")
    public List<Opcion> categorias() {
        return categorias.findByEliminadoEnIsNullAndActivoTrueOrderByNombreAsc().stream()
                .map(c -> new Opcion(c.getId(), c.getNombre(), null))
                .toList();
    }

    /** Unidades activas, con su código SUNAT para mostrarlo en el formulario. */
    @GetMapping("/unidades")
    @PreAuthorize("@permisos.puede('productos','leer')")
    public List<Opcion> unidades() {
        return unidades.findByActivoTrueOrderByNombreAsc().stream()
                .map(u -> new Opcion(u.getId(),
                                     u.getNombre() + " (" + u.getAbreviatura() + ")",
                                     u.getCodigoSunat()))
                .toList();
    }

    /** Solo se permite ordenar por columnas conocidas. */
    private static String columnaOrden(String pedido) {
        return switch (pedido == null ? "" : pedido.toLowerCase()) {
            case "codigo"       -> "codigo";
            case "precioventa"  -> "precio_venta";
            case "preciocompra" -> "precio_compra";
            case "activo"       -> "activo";
            default             -> "nombre";
        };
    }

    /** Par id/etiqueta para los desplegables. */
    public record Opcion(Long id, String etiqueta, String codigoSunat) { }
}
