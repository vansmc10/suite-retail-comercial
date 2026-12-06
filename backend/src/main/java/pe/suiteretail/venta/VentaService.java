package pe.suiteretail.venta;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.cliente.Cliente;
import pe.suiteretail.cliente.ClienteRepository;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.empresa.EmpresaRepository;
import pe.suiteretail.inventario.InventarioService;
import pe.suiteretail.inventario.KardexRepository;
import pe.suiteretail.inventario.Origen;
import pe.suiteretail.producto.Producto;
import pe.suiteretail.producto.ProductoRepository;
import pe.suiteretail.security.UsuarioAutenticado;
import pe.suiteretail.tenant.TenantContext;
import pe.suiteretail.usuario.UsuarioRepository;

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
import java.util.UUID;

/** Registro y anulación de ventas. */
@Service
public class VentaService {
    /** Una serie por tipo de comprobante, cada una con su propio correlativo. */
    private static final Map<String, String> SERIES = Map.of(
            "ticket", "T001",
            "boleta", "B001",
            "factura", "F001");

    private static final ZoneId ZONA = ZoneId.systemDefault();

    private final VentaRepository ventas;
    private final VentaDetalleRepository detalles;
    private final ProductoRepository productos;
    private final ClienteRepository clientes;
    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final InventarioService inventario;
    private final KardexRepository kardex;

    public VentaService(VentaRepository ventas,
                        VentaDetalleRepository detalles,
                        ProductoRepository productos,
                        ClienteRepository clientes,
                        EmpresaRepository empresas,
                        UsuarioRepository usuarios,
                        InventarioService inventario,
                        KardexRepository kardex) {
        this.ventas = ventas;
        this.detalles = detalles;
        this.productos = productos;
        this.clientes = clientes;
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.inventario = inventario;
        this.kardex = kardex;
    }

    @Transactional
    public VentaDtos.Resultado registrar(VentaDtos.Guardar datos) {
        String clave = claveDe(datos);

        var yaRegistrada = ventas.findByClaveIdempotencia(clave);
        if (yaRegistrada.isPresent()) {
            Venta v = yaRegistrada.get();
            return new VentaDtos.Resultado(v.getId(), v.referencia(), v.getTotal(),
                    v.getVuelto(), detalles.findByVentaIdOrderByIdAsc(v.getId()).size(), true);
        }

        Long almacenId = kardex.idAlmacenPrincipal();
        if (almacenId == null) {
            throw new ReglaNegocioException(
                    "No hay ningún almacén configurado. Crea uno antes de vender.");
        }

        String tipo = datos.tipoComprobante() == null ? "ticket" : datos.tipoComprobante();
        String metodo = datos.metodoPago() == null ? "efectivo" : datos.metodoPago();

        Cliente cliente = cargarCliente(datos.clienteId());
        comprobarComprobante(tipo, cliente);

        Map<Long, Producto> catalogo = cargarProductos(datos.lineas());
        BigDecimal tasaIgv = tasaIgv();

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal descuentoTotal = BigDecimal.ZERO;
        BigDecimal baseGravada = BigDecimal.ZERO;

        for (VentaDtos.LineaGuardar linea : datos.lineas()) {
            Producto producto = catalogo.get(linea.productoId());
            BigDecimal importe = importeDe(linea, producto);

            total = total.add(importe);
            descuentoTotal = descuentoTotal.add(descuentoDe(linea));

            if ("10".equals(producto.getTipoAfectacionIgv())) {
                baseGravada = baseGravada.add(importe);
            }
        }

        BigDecimal igv = igvContenidoEn(baseGravada, tasaIgv);
        BigDecimal subtotal = total.subtract(igv);

        BigDecimal recibido = datos.montoRecibido() == null
                ? BigDecimal.ZERO
                : datos.montoRecibido();
        BigDecimal vuelto = calcularVuelto(metodo, recibido, total);

        String serie = SERIES.get(tipo);
        ventas.tomarTurnoDeNumeracion("ventas:" + TenantContext.empresaId() + ":" + serie);
        long numero = ventas.siguienteNumero(serie);

        Venta venta = ventas.save(Venta.registrar(
                TenantContext.empresaId(), almacenId, usuarioActual(),
                cliente == null ? null : cliente.getId(),
                cliente == null ? null : cliente.getNombre(),
                cliente == null ? null : cliente.getTipoDocumento(),
                cliente == null ? null : cliente.getNumeroDocumento(),
                serie, numero, tipo,
                OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS),
                metodo, recibido, vuelto, clave));

        venta.asignarImportes(subtotal, igv, total, descuentoTotal);

        for (VentaDtos.LineaGuardar linea : datos.lineas()) {
            Producto producto = catalogo.get(linea.productoId());

            detalles.save(VentaDetalle.de(
                    TenantContext.empresaId(), venta.getId(), producto.getId(),
                    producto.getCodigo(), producto.getNombre(),
                    "NIU", producto.getTipoAfectacionIgv(),
                    linea.cantidad(), producto.getPrecioVenta(),
                    descuentoDe(linea), importeDe(linea, producto)));

            try {
                inventario.mover(almacenId, producto.getId(), linea.cantidad().negate(),
                                 Origen.VENTA, venta.referencia(), venta.getId());
            } catch (ReglaNegocioException e) {
                throw new ReglaNegocioException(
                        "No hay stock de '" + producto.getNombre() + "'. " + e.getMessage());
            }
        }

        return new VentaDtos.Resultado(venta.getId(), venta.referencia(), total,
                                       vuelto, datos.lineas().size(), false);
    }

    /** Anula una venta y devuelve la mercadería al almacén. */
    @Transactional
    public void anular(Long id) {
        Venta venta = ventas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta", id));

        if (venta.estaAnulada()) {
            throw new ReglaNegocioException(
                    "La venta " + venta.referencia() + " ya estaba anulada.");
        }

        for (VentaDetalle linea : detalles.findByVentaIdOrderByIdAsc(id)) {
            inventario.mover(venta.getAlmacenId(), linea.getProductoId(),
                             linea.getCantidad(), Origen.ANULACION,
                             "Anulación " + venta.referencia(), venta.getId());
        }

        venta.anular();
    }

    @Transactional(readOnly = true)
    public Page<VentaDtos.Resumen> buscar(Long clienteId, String estado, String tipo,
                                          LocalDate desde, LocalDate hasta,
                                          Pageable pagina) {
        String estadoValido = Venta.PAGADA.equals(estado) || Venta.ANULADA.equals(estado)
                ? estado : null;
        String tipoValido = tipo != null && SERIES.containsKey(tipo) ? tipo : null;

        return ventas.buscar(clienteId, estadoValido, tipoValido,
                        desde == null ? null : instanteDe(desde),
                        hasta == null ? null : instanteDe(hasta.plusDays(1)),
                        pagina)
                .map(f -> new VentaDtos.Resumen(
                        f.getId(), f.getSerie(), f.getNumero(),
                        f.getSerie() + "-" + f.getNumero(),
                        f.getTipoComprobante(),
                        f.getFecha().atOffset(ZoneOffset.UTC),
                        f.getTotal(), f.getEstado(), f.getMetodoPago(),
                        f.getCliente(), f.getUsuario(), f.getLineas()));
    }

    @Transactional(readOnly = true)
    public VentaDtos.Detalle obtener(Long id) {
        Venta venta = ventas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta", id));

        String usuario = usuarios.findById(venta.getUsuarioId())
                .map(u -> u.getNombre()).orElse(null);

        List<VentaDtos.Linea> lineas = detalles.findByVentaIdOrderByIdAsc(id)
                .stream().map(VentaDtos.Linea::de).toList();

        return new VentaDtos.Detalle(
                venta.getId(), venta.referencia(), venta.getTipoComprobante(),
                venta.getFecha(), venta.getClienteId(), venta.getClienteNombre(),
                venta.getClienteTipoDoc(), venta.getClienteDocumento(),
                venta.getMoneda(), venta.getSubtotal(), venta.getIgv(),
                venta.getTotal(), venta.getDescuento(), venta.getMetodoPago(),
                venta.getMontoRecibido(), venta.getVuelto(), venta.getEstado(),
                usuario, lineas);
    }

    /** La clave del intento. */
    private static String claveDe(VentaDtos.Guardar datos) {
        String clave = datos.claveIdempotencia();
        return clave == null || clave.isBlank()
                ? UUID.randomUUID().toString()
                : clave.trim();
    }

    private Cliente cargarCliente(Long clienteId) {
        if (clienteId == null) {
            return null;
        }
        return clientes.findByIdAndEliminadoEnIsNull(clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cliente", clienteId));
    }

    /** Reglas del comprobante frente al cliente. */
    private static void comprobarComprobante(String tipo, Cliente cliente) {
        if (!"factura".equals(tipo)) {
            return;
        }
        if (cliente == null) {
            throw new ReglaNegocioException(
                    "Una factura necesita un cliente con RUC. Elige el cliente o "
                    + "emite una boleta.");
        }
        if (!"RUC".equals(cliente.getTipoDocumento()) || cliente.getNumeroDocumento() == null) {
            throw new ReglaNegocioException(
                    "'" + cliente.getNombre() + "' no tiene RUC registrado. Una factura "
                    + "exige RUC; para una persona corresponde una boleta.");
        }
    }

    private Map<Long, Producto> cargarProductos(List<VentaDtos.LineaGuardar> lineas) {
        Map<Long, Producto> catalogo = new LinkedHashMap<>();
        List<Long> faltantes = new ArrayList<>();

        for (VentaDtos.LineaGuardar linea : lineas) {
            if (catalogo.containsKey(linea.productoId())) {
                continue;
            }
            productos.findByIdAndEliminadoEnIsNull(linea.productoId())
                    .ifPresentOrElse(p -> catalogo.put(p.getId(), p),
                                     () -> faltantes.add(linea.productoId()));
        }

        if (!faltantes.isEmpty()) {
            throw new RecursoNoEncontradoException("Producto", faltantes.getFirst());
        }
        return catalogo;
    }

    private static BigDecimal descuentoDe(VentaDtos.LineaGuardar linea) {
        return linea.descuento() == null ? BigDecimal.ZERO : linea.descuento();
    }

    /** Lo que se cobra por la línea, con el IGV ya dentro. */
    private static BigDecimal importeDe(VentaDtos.LineaGuardar linea, Producto producto) {
        BigDecimal bruto = linea.cantidad().multiply(producto.getPrecioVenta())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal importe = bruto.subtract(descuentoDe(linea));

        if (importe.signum() < 0) {
            throw new ReglaNegocioException(
                    "El descuento de '" + producto.getNombre() + "' es mayor que su importe.");
        }
        return importe;
    }

    /** El IGV contenido en un importe que ya lo incluye. */
    private static BigDecimal igvContenidoEn(BigDecimal importe, BigDecimal tasa) {
        BigDecimal factor = BigDecimal.ONE.add(tasa.divide(new BigDecimal("100"), 6,
                                                           RoundingMode.HALF_UP));
        BigDecimal valorVenta = importe.divide(factor, 2, RoundingMode.HALF_UP);
        return importe.subtract(valorVenta);
    }

    /** El vuelto, solo en efectivo. */
    private static BigDecimal calcularVuelto(String metodo, BigDecimal recibido,
                                             BigDecimal total) {
        if (!"efectivo".equals(metodo)) {
            return BigDecimal.ZERO;
        }
        if (recibido.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (recibido.compareTo(total) < 0) {
            throw new ReglaNegocioException(
                    "El monto recibido (" + recibido.toPlainString() + ") es menor que el "
                    + "total (" + total.toPlainString() + ").");
        }
        return recibido.subtract(total);
    }

    private BigDecimal tasaIgv() {
        return empresas.findById(TenantContext.empresaId())
                .map(e -> e.getIgv())
                .orElse(new BigDecimal("18.00"));
    }

    private static OffsetDateTime instanteDe(LocalDate dia) {
        return dia.atStartOfDay(ZONA).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS);
    }

    private static Long usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            return u.id();
        }
        throw new ReglaNegocioException("No hay sesión para registrar la venta.");
    }
}
