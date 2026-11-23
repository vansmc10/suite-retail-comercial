package pe.suiteretail.compra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.empresa.EmpresaRepository;
import pe.suiteretail.inventario.InventarioService;
import pe.suiteretail.inventario.KardexRepository;
import pe.suiteretail.inventario.Origen;
import pe.suiteretail.producto.Producto;
import pe.suiteretail.producto.ProductoRepository;
import pe.suiteretail.proveedor.ProveedorRepository;
import pe.suiteretail.security.UsuarioAutenticado;
import pe.suiteretail.tenant.TenantContext;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registro y anulación de compras.
 *
 * <p>Como Ajustes, este servicio no toca el stock por su cuenta: se lo pide a
 * {@link InventarioService}. Cada línea entra como un movimiento de kardex con
 * origen {@code compra} y su costo unitario, de modo que el kardex siga
 * explicando el stock actual sin que este módulo reimplemente la regla.
 */
@Service
public class CompraService {

    /** Serie interna. Mientras no haya varias cajas o almacenes, basta una. */
    private static final String SERIE = "C001";

    /**
     * Cuánto puede discrepar el total del documento del calculado.
     *
     * <p>Un sol. Por encima de eso no es un redondeo: es un error de captura
     * o un documento que no corresponde a este detalle, y guardarlo dejaría
     * una compra cuyas cifras no se explican entre sí.
     */
    private static final BigDecimal TOLERANCIA = new BigDecimal("1.00");

    private static final ZoneId ZONA = ZoneId.systemDefault();

    private final CompraRepository compras;
    private final CompraDetalleRepository detalles;
    private final ProductoRepository productos;
    private final ProveedorRepository proveedores;
    private final EmpresaRepository empresas;
    private final InventarioService inventario;
    private final KardexRepository kardex;

    public CompraService(CompraRepository compras,
                         CompraDetalleRepository detalles,
                         ProductoRepository productos,
                         ProveedorRepository proveedores,
                         EmpresaRepository empresas,
                         InventarioService inventario,
                         KardexRepository kardex) {
        this.compras = compras;
        this.detalles = detalles;
        this.productos = productos;
        this.proveedores = proveedores;
        this.empresas = empresas;
        this.inventario = inventario;
        this.kardex = kardex;
    }

    // ------------------------------------------------------------- registro

    @Transactional
    public CompraDtos.Resultado registrar(CompraDtos.Guardar datos) {
        Long almacenId = kardex.idAlmacenPrincipal();
        if (almacenId == null) {
            throw new ReglaNegocioException(
                    "No hay ningún almacén configurado. Crea uno antes de registrar compras.");
        }

        if (datos.proveedorId() != null
                && proveedores.findByIdAndEliminadoEnIsNull(datos.proveedorId()).isEmpty()) {
            throw new RecursoNoEncontradoException("Proveedor", datos.proveedorId());
        }

        // Los productos, de una vez: una consulta por línea sería N+1 sobre
        // un documento que puede tener cincuenta renglones.
        Map<Long, Producto> catalogo = cargarProductos(datos.lineas());

        BigDecimal tasaIgv = tasaIgv();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal baseGravada = BigDecimal.ZERO;

        for (CompraDtos.LineaGuardar linea : datos.lineas()) {
            Producto producto = catalogo.get(linea.productoId());
            BigDecimal importe = importeDe(linea);
            subtotal = subtotal.add(importe);

            // Solo lo gravado (catálogo 07 de SUNAT, código 10) paga IGV.
            if ("10".equals(producto.getTipoAfectacionIgv())) {
                baseGravada = baseGravada.add(importe);
            }
        }

        BigDecimal igv = baseGravada.multiply(tasaIgv)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(igv);

        if (datos.totalDocumento() != null) {
            total = conciliarConElDocumento(subtotal, total, datos.totalDocumento());
            igv = total.subtract(subtotal);
        }

        // --- cabecera ---
        compras.tomarTurnoDeNumeracion("compras:" + TenantContext.empresaId() + ":" + SERIE);
        long numero = compras.siguienteNumero(SERIE);

        // Sin fecha indicada se usa el instante real y no la medianoche de
        // hoy: dos compras del mismo día tienen que poder ordenarse entre sí.
        // Con fecha indicada manda el día impreso en el documento.
        OffsetDateTime fecha = datos.fecha() == null
                ? OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS)
                : instanteDe(datos.fecha());

        Compra compra = compras.save(Compra.registrar(
                TenantContext.empresaId(), almacenId, usuarioActual(),
                datos.proveedorId(), SERIE, numero,
                datos.tipoDocumento() == null ? "factura" : datos.tipoDocumento(),
                enBlancoComoNulo(datos.documentoProveedor()),
                fecha,
                enBlancoComoNulo(datos.observacion())));

        compra.asignarImportes(subtotal, igv, total);

        // --- líneas, stock y precios ---
        int preciosActualizados = 0;

        for (CompraDtos.LineaGuardar linea : datos.lineas()) {
            Producto producto = catalogo.get(linea.productoId());
            BigDecimal importe = importeDe(linea);

            detalles.save(CompraDetalle.de(
                    TenantContext.empresaId(), compra.getId(), producto.getId(),
                    producto.getCodigo(), producto.getNombre(),
                    linea.cantidad(), linea.costoUnitario(), importe));

            // La mercadería entra. El kardex queda escrito en esta misma
            // transacción: o la compra y el stock, o ninguno de los dos.
            inventario.mover(almacenId, producto.getId(), linea.cantidad(),
                             Origen.COMPRA, compra.referencia(), compra.getId(),
                             linea.costoUnitario());

            if (Boolean.TRUE.equals(linea.actualizarPrecio())
                    && producto.getPrecioCompra().compareTo(linea.costoUnitario()) != 0) {
                producto.ajustarPrecioCompra(linea.costoUnitario());
                preciosActualizados++;
            }
        }

        return new CompraDtos.Resultado(compra.getId(), compra.referencia(),
                                        total, datos.lineas().size(), preciosActualizados);
    }

    // ------------------------------------------------------------ anulación

    /**
     * Anula una compra y devuelve el stock que había entrado.
     *
     * <p>Puede fallar, y es correcto que falle: si la mercadería ya se vendió,
     * devolverla dejaría el stock en negativo. El mensaje nombra el producto
     * porque es lo que hay que ir a mirar.
     */
    @Transactional
    public void anular(Long id) {
        Compra compra = compras.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Compra", id));

        if (compra.estaAnulada()) {
            throw new ReglaNegocioException(
                    "La compra " + compra.referencia() + " ya estaba anulada.");
        }

        for (CompraDetalle linea : detalles.findByCompraIdOrderByIdAsc(id)) {
            try {
                inventario.mover(compra.getAlmacenId(), linea.getProductoId(),
                                 linea.getCantidad().negate(), Origen.ANULACION,
                                 "Anulación " + compra.referencia(), compra.getId());
            } catch (ReglaNegocioException e) {
                throw new ReglaNegocioException(
                        "No se puede anular " + compra.referencia() + ": de '"
                        + linea.getDescripcion() + "' ya no queda lo que entró. "
                        + e.getMessage());
            }
        }

        compra.anular();
    }

    // -------------------------------------------------------------- consulta

    @Transactional(readOnly = true)
    public Page<CompraDtos.Resumen> buscar(Long proveedorId, String estado,
                                           LocalDate desde, LocalDate hasta,
                                           Pageable pagina) {
        String estadoValido = Compra.REGISTRADA.equals(estado) || Compra.ANULADA.equals(estado)
                ? estado
                : null;

        return compras.buscar(proveedorId, estadoValido,
                        desde == null ? null : instanteDe(desde),
                        // Límite exclusivo: «hasta el 26» incluye todo el 26.
                        hasta == null ? null : instanteDe(hasta.plusDays(1)),
                        pagina)
                .map(f -> new CompraDtos.Resumen(
                        f.getId(), f.getSerie(), f.getNumero(),
                        f.getSerie() + "-" + f.getNumero(),
                        f.getTipoDocumento(), f.getDocumentoProveedor(),
                        f.getFecha().atOffset(ZoneOffset.UTC),
                        f.getTotal(), f.getEstado(), f.getProveedor(),
                        f.getUsuario(), f.getLineas()));
    }

    @Transactional(readOnly = true)
    public CompraDtos.Detalle obtener(Long id) {
        Compra compra = compras.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Compra", id));

        String proveedor = compra.getProveedorId() == null ? null
                : proveedores.findById(compra.getProveedorId())
                        .map(p -> p.getRazonSocial())
                        .orElse(null);

        List<CompraDtos.Linea> lineas = detalles.findByCompraIdOrderByIdAsc(id)
                .stream().map(CompraDtos.Linea::de).toList();

        return new CompraDtos.Detalle(
                compra.getId(), compra.referencia(), compra.getTipoDocumento(),
                compra.getDocumentoProveedor(), compra.getFecha(),
                compra.getProveedorId(), proveedor, compra.getMoneda(),
                compra.getSubtotal(), compra.getIgv(), compra.getTotal(),
                compra.getEstado(), compra.getObservacion(), lineas);
    }

    // ------------------------------------------------------------- auxiliares

    private Map<Long, Producto> cargarProductos(List<CompraDtos.LineaGuardar> lineas) {
        Map<Long, Producto> catalogo = new LinkedHashMap<>();
        List<Long> faltantes = new ArrayList<>();

        for (CompraDtos.LineaGuardar linea : lineas) {
            if (catalogo.containsKey(linea.productoId())) {
                continue;
            }
            productos.findByIdAndEliminadoEnIsNull(linea.productoId())
                    .ifPresentOrElse(p -> catalogo.put(p.getId(), p),
                                     () -> faltantes.add(linea.productoId()));
        }

        if (!faltantes.isEmpty()) {
            // Con RLS, un producto de otra empresa tampoco aparece: el 404 es
            // la respuesta correcta y además no confirma que exista.
            throw new RecursoNoEncontradoException("Producto", faltantes.getFirst());
        }
        return catalogo;
    }

    private static BigDecimal importeDe(CompraDtos.LineaGuardar linea) {
        return linea.cantidad().multiply(linea.costoUnitario())
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal tasaIgv() {
        return empresas.findById(TenantContext.empresaId())
                .map(e -> e.getIgv())
                .orElse(new BigDecimal("18.00"));
    }

    /**
     * Acepta el total del documento si la diferencia es de redondeo.
     *
     * @return el total que se guardará
     */
    private static BigDecimal conciliarConElDocumento(BigDecimal subtotal,
                                                      BigDecimal calculado,
                                                      BigDecimal delDocumento) {
        BigDecimal diferencia = delDocumento.subtract(calculado).abs();

        if (diferencia.compareTo(TOLERANCIA) > 0) {
            throw new ReglaNegocioException(
                    "El total del documento (" + delDocumento.toPlainString()
                    + ") no cuadra con el detalle (" + calculado.toPlainString()
                    + "). Revisa las cantidades y los costos antes de guardar.");
        }
        if (delDocumento.compareTo(subtotal) < 0) {
            throw new ReglaNegocioException(
                    "El total del documento no puede ser menor que la suma de las líneas.");
        }
        return delDocumento;
    }

    private static OffsetDateTime instanteDe(LocalDate dia) {
        return dia.atStartOfDay(ZONA).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS);
    }

    private static String enBlancoComoNulo(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }

    private static Long usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            return u.id();
        }
        throw new ReglaNegocioException("No hay sesión para registrar la compra.");
    }
}
