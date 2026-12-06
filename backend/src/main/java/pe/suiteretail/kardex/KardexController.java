package pe.suiteretail.kardex;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** API del kardex. */
@RestController
@RequestMapping("/api/kardex")
public class KardexController {
    private static final int MAXIMO_POR_PAGINA = 200;

    private final KardexService servicio;

    public KardexController(KardexService servicio) {
        this.servicio = servicio;
    }

    /** Los orígenes posibles, para el desplegable del filtro. */
    @GetMapping("/origenes")
    @PreAuthorize("@permisos.puede('kardex','leer')")
    public List<KardexDtos.OpcionOrigen> origenes() {
        return servicio.origenes();
    }

    /** Movimientos filtrados. */
    @GetMapping
    @PreAuthorize("@permisos.puede('kardex','leer')")
    public Page<KardexDtos.Movimiento> movimientos(
            @RequestParam(required = false) String origen,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamano) {
        return servicio.movimientos(origen, productoId, almacenId, desde, hasta,
                PageRequest.of(Math.max(pagina, 0),
                               Math.clamp(tamano, 1, MAXIMO_POR_PAGINA),
                               Sort.by(Sort.Direction.DESC, "fecha")));
    }
}
