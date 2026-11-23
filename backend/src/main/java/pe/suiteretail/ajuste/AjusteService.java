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

/**
 * Ajustes manuales de inventario.
 *
 * <p>Este servicio no toca el stock: se lo pide a {@link InventarioService},
 * igual que harán Compras, Ventas y Devoluciones. Lo suyo es traducir lo que
 * dice una persona —  "conté 37"— a un movimiento con su signo y su motivo.
 */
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
            // Un conteo que coincide con el sistema no es un error, pero
            // tampoco es un movimiento: anotar una línea de cero en el
            // kardex solo ensuciaría el historial.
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

    /**
     * Convierte lo que dijo la persona en un delta con signo.
     *
     * <p>Para un conteo, el delta es la diferencia entre lo contado y lo que
     * dice el sistema. Se lee el stock en el momento del cálculo, dentro de
     * la misma transacción que luego lo modifica, así que no hay hueco por
     * el que se cuele otra venta entre la lectura y la escritura.
     */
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
        // Ajustes solo muestra los suyos: el resto de filtros van en nulo.
        return kardex.historial(Origen.AJUSTE.valor(), productoId,
                                null, null, null, pagina)
                .map(f -> new AjusteDtos.Movimiento(
                        f.getId(),
                        // La consulta la devuelve en UTC sin desplazamiento.
                        f.getFecha().atOffset(ZoneOffset.UTC),
                        f.getTipo(), f.getReferencia(),
                        f.getCantidad(), f.getStockAnterior(), f.getStockNuevo(),
                        f.getProductoCodigo(), f.getProductoNombre(),
                        f.getUnidad(), f.getAlmacen(), f.getUsuario()));
    }
}
