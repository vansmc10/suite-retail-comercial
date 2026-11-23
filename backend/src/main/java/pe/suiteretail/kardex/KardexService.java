package pe.suiteretail.kardex;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.inventario.KardexRepository;
import pe.suiteretail.inventario.Origen;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Consulta del kardex: el libro mayor de existencias.
 *
 * <p>Este servicio solo lee. El kardex no se escribe desde aquí ni desde
 * ninguna otra parte que no sea {@code InventarioService}, que es el único
 * autorizado a mover stock. Un libro mayor con dos escribientes deja de
 * explicar nada.
 */
@Service
public class KardexService {

    /**
     * Zona en la que se interpretan las fechas que elige el usuario.
     *
     * <p>Cuando alguien filtra «del 1 al 26» se refiere a sus días, no a
     * días UTC. Se usa la zona del servidor porque hoy todos los negocios
     * están en el mismo país; el día que haya empresas en husos distintos,
     * esto pasa a ser un dato de la empresa.
     */
    private static final ZoneId ZONA = ZoneId.systemDefault();

    private static final Map<String, String> ETIQUETAS =
            Arrays.stream(Origen.values())
                  .collect(Collectors.toUnmodifiableMap(Origen::valor, Origen::etiqueta));

    private final KardexRepository kardex;

    public KardexService(KardexRepository kardex) {
        this.kardex = kardex;
    }

    /** Los orígenes posibles, para armar el desplegable del filtro. */
    public List<KardexDtos.OpcionOrigen> origenes() {
        return Arrays.stream(Origen.values())
                .map(o -> new KardexDtos.OpcionOrigen(o.valor(), o.etiqueta()))
                .toList();
    }

    /**
     * Movimientos filtrados, lo más reciente primero.
     *
     * @param desde primer día incluido, o nulo
     * @param hasta último día incluido, o nulo. Se convierte en un límite
     *              exclusivo sumándole un día, de modo que «hasta el 26»
     *              incluya todo el 26 y no solo su primer instante.
     */
    @Transactional(readOnly = true)
    public Page<KardexDtos.Movimiento> movimientos(String origen,
                                                   Long productoId,
                                                   Long almacenId,
                                                   LocalDate desde,
                                                   LocalDate hasta,
                                                   Pageable pagina) {

        // Un origen desconocido se trata como "sin filtro" en vez de como un
        // error: el listado es una consulta, y devolver un 400 porque alguien
        // escribió mal un parámetro en la URL no ayuda a nadie.
        String origenValido = Origen.desde(origen).map(Origen::valor).orElse(null);

        OffsetDateTime inicio = desde == null ? null : instante(desde);
        OffsetDateTime fin = hasta == null ? null : instante(hasta.plusDays(1));

        return kardex.historial(origenValido, productoId, almacenId, inicio, fin, pagina)
                .map(KardexService::aMovimiento);
    }

    private static OffsetDateTime instante(LocalDate dia) {
        return dia.atStartOfDay(ZONA).toOffsetDateTime();
    }

    private static KardexDtos.Movimiento aMovimiento(KardexRepository.FilaMovimiento f) {
        String origen = f.getOrigen();
        return new KardexDtos.Movimiento(
                f.getId(),
                // La consulta la devuelve en UTC sin desplazamiento.
                f.getFecha().atOffset(ZoneOffset.UTC),
                f.getTipo(),
                origen,
                ETIQUETAS.getOrDefault(origen, origen),
                f.getReferencia(),
                f.getCantidad(),
                f.getStockAnterior(),
                f.getStockNuevo(),
                f.getProductoCodigo(),
                f.getProductoNombre(),
                f.getUnidad(),
                f.getAlmacen(),
                f.getUsuario());
    }
}
