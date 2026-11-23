package pe.suiteretail.compra;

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
 * API de Compras.
 *
 * <p>No hay PUT ni DELETE, y no es un descuido. Una compra registrada movió
 * stock y ocupa un correlativo: editarla cambiaría el almacén por la puerta
 * de atrás, y borrarla dejaría un hueco en la numeración. Lo que hay es
 * anular, que devuelve el stock y deja el documento marcado.
 */
@RestController
@RequestMapping("/api/compras")
public class CompraController {

    private static final int MAXIMO_POR_PAGINA = 200;

    private final CompraService servicio;

    public CompraController(CompraService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisos.puede('compras','crear')")
    public CompraDtos.Resultado registrar(@Valid @RequestBody CompraDtos.Guardar datos) {
        return servicio.registrar(datos);
    }

    /**
     * Anula una compra y devuelve su mercadería.
     *
     * <p>Es POST sobre un subrecurso y no DELETE porque no se borra nada: se
     * registra un hecho nuevo —  que esta compra quedó sin efecto— y se
     * escriben los movimientos de kardex que lo revierten.
     */
    @PostMapping("/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisos.puede('compras','anular')")
    public void anular(@PathVariable Long id) {
        servicio.anular(id);
    }

    @GetMapping
    @PreAuthorize("@permisos.puede('compras','leer')")
    public Page<CompraDtos.Resumen> listar(
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "25") int tamano) {

        // Siempre por fecha descendente: en un registro de documentos, lo
        // último es lo que se mira.
        return servicio.buscar(proveedorId, estado, desde, hasta,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               Sort.by(Sort.Direction.DESC, "fecha")));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permisos.puede('compras','leer')")
    public CompraDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }
}
