package pe.suiteretail.ajuste;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.inventario.InventarioService;
import pe.suiteretail.inventario.KardexRepository;
import pe.suiteretail.inventario.MovimientoKardex;
import pe.suiteretail.inventario.Origen;
import pe.suiteretail.producto.ProductoRepository;

import java.math.BigDecimal;
import java.time.ZoneOffset;

/** Ajustes manuales de inventario. */
@Service
public class AjusteService {
    private final InventarioService inventario;
    private final KardexRepository kardex;
    private final ProductoRepository productos;

    public AjusteService(InventarioService inventario,
                         KardexRepository kardex,
                         ProductoRepository productos) {
        this.inventario = inventario;
        this.kardex = kardex;
        this.productos = productos;
    }

    @Transactional
    public AjusteDtos.Resultado registrar(AjusteDtos.Guardar datos) {
        var producto = productos.findByIdAndEliminadoEnIsNull(datos.productoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", datos.productoId()));

        Long almacenId = datos.almacenId() != null
                ? datos.almacenId()
                : kardex.idAlmacenPrincipal();

        if (almacenId == null) {
            throw new ReglaNegocioException(
                    "No hay ningún almacén configurado. Crea uno antes de ajustar inventario.");
        }

        BigDecimal delta = calcularDelta(datos, almacenId);

        if (delta.signum() == 0) {
            throw new ReglaNegocioException(
                    "El conteo coincide con el stock registrado. No hay nada que ajustar.");
        }

        MovimientoKardex movimiento = inventario.mover(
                almacenId,
                producto.getId(),
                delta,
                Origen.AJUSTE,
                datos.motivo().trim(),
                null);

        return new AjusteDtos.Resultado(
                movimiento.getId(),
                producto.getNombre(),
                movimiento.getStockAnterior(),
                movimiento.getStockNuevo(),
                delta);
    }

    /** Convierte lo que dijo la persona en un delta con signo. */
    private BigDecimal calcularDelta(AjusteDtos.Guardar datos, Long almacenId) {
        return switch (datos.tipo()) {
            case ENTRADA -> datos.cantidad();
            case SALIDA  -> datos.cantidad().negate();
            case CONTEO  -> datos.cantidad()
                    .subtract(kardex.stockDe(almacenId, datos.productoId())
                                    .orElse(BigDecimal.ZERO));
        };
    }

    @Transactional(readOnly = true)
    public Page<AjusteDtos.Movimiento> historial(Long productoId, Pageable pagina) {
        return kardex.historial(Origen.AJUSTE.valor(), productoId,
                                null, null, null, pagina)
                .map(f -> new AjusteDtos.Movimiento(
                        f.getId(),
                        f.getFecha().atOffset(ZoneOffset.UTC),
                        f.getTipo(), f.getReferencia(),
                        f.getCantidad(), f.getStockAnterior(), f.getStockNuevo(),
                        f.getProductoCodigo(), f.getProductoNombre(),
                        f.getUnidad(), f.getAlmacen(), f.getUsuario()));
    }
}
