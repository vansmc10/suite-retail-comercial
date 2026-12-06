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

/** Consulta del kardex. */
@Service
public class KardexService {
    /** Zona en la que se interpretan las fechas que elige el usuario. */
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

    /** Movimientos filtrados, lo más reciente primero. */
    @Transactional(readOnly = true)
    public Page<KardexDtos.Movimiento> movimientos(String origen,
                                                   Long productoId,
                                                   Long almacenId,
                                                   LocalDate desde,
                                                   LocalDate hasta,
                                                   Pageable pagina) {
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
