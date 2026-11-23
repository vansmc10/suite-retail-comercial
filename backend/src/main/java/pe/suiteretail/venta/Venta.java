package pe.suiteretail.venta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import pe.suiteretail.common.EntidadAuditable;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Cabecera de una venta.
 *
 * <p>Guarda el nombre y el documento del cliente <b>copiados en el momento</b>
 * además de su id. No es redundancia: un comprobante dice a quién se le
 * emitió, y si el cliente cambia de nombre o se da de baja, la boleta del
 * mes pasado no puede cambiar con él.
 */
@Entity
@Table(name = "ventas")
@DynamicUpdate
public class Venta extends EntidadAuditable {

    public static final String PAGADA = "pagada";
    public static final String ANULADA = "anulada";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "almacen_id", nullable = false, updatable = false)
    private Long almacenId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long usuarioId;

    /** Sesión de caja. Nulo mientras no exista el módulo de Caja. */
    @Column(name = "caja_id", updatable = false)
    private Long cajaId;

    @Column(name = "cliente_id", updatable = false)
    private Long clienteId;

    @Column(nullable = false, length = 10, updatable = false)
    private String serie;

    @Column(nullable = false, updatable = false)
    private Long numero;

    @Column(name = "tipo_comprobante", nullable = false, length = 20, updatable = false)
    private String tipoComprobante = "ticket";

    @Column(name = "cliente_nombre", length = 255, updatable = false)
    private String clienteNombre;

    @Column(name = "cliente_tipo_doc", length = 20, updatable = false)
    private String clienteTipoDoc;

    @Column(name = "cliente_documento", length = 20, updatable = false)
    private String clienteDocumento;

    @Column(nullable = false, updatable = false)
    private OffsetDateTime fecha;

    @Column(nullable = false, length = 3, updatable = false)
    private String moneda = "PEN";

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal igv = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal descuento = BigDecimal.ZERO;

    @Column(name = "metodo_pago", nullable = false, length = 20, updatable = false)
    private String metodoPago = "efectivo";

    @Column(name = "monto_recibido", nullable = false, precision = 14, scale = 2,
            updatable = false)
    private BigDecimal montoRecibido = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal vuelto = BigDecimal.ZERO;

    @Column(nullable = false, length = 20)
    private String estado = PAGADA;

    /**
     * Clave que identifica el intento, no la venta.
     *
     * <p><b>Nunca puede ser nula.</b> La restricción del esquema es
     * {@code UNIQUE NULLS NOT DISTINCT}, así que dos ventas sin clave
     * chocarían entre sí: la segunda venta de la empresa fallaría. El
     * servicio genera una cuando quien llama no la manda.
     */
    @Column(name = "idempotency_key", nullable = false, length = 64, updatable = false)
    private String claveIdempotencia;

    protected Venta() { }

    public static Venta registrar(Long empresaId, Long almacenId, Long usuarioId,
                                  Long clienteId, String clienteNombre,
                                  String clienteTipoDoc, String clienteDocumento,
                                  String serie, Long numero, String tipoComprobante,
                                  OffsetDateTime fecha, String metodoPago,
                                  BigDecimal montoRecibido, BigDecimal vuelto,
                                  String claveIdempotencia) {
        Venta v = new Venta();
        v.empresaId = empresaId;
        v.almacenId = almacenId;
        v.usuarioId = usuarioId;
        v.clienteId = clienteId;
        v.clienteNombre = clienteNombre;
        v.clienteTipoDoc = clienteTipoDoc;
        v.clienteDocumento = clienteDocumento;
        v.serie = serie;
        v.numero = numero;
        v.tipoComprobante = tipoComprobante;
        v.fecha = fecha;
        v.metodoPago = metodoPago;
        // Se fijan aquí y no con un método aparte: la columna es
        // updatable = false, así que Hibernate nunca emitiría el UPDATE y
        // se quedarían en cero en la base.
        v.montoRecibido = montoRecibido;
        v.vuelto = vuelto;
        v.claveIdempotencia = claveIdempotencia;
        return v;
    }

    public void asignarImportes(BigDecimal subtotal, BigDecimal igv,
                                BigDecimal total, BigDecimal descuento) {
        this.subtotal = subtotal;
        this.igv = igv;
        this.total = total;
        this.descuento = descuento;
    }

    /**
     * Marca la venta como anulada.
     *
     * <p>El comprobante no se borra ni se edita: conserva su número y sus
     * líneas. Un correlativo con huecos no sirve para cuadrar nada, y ante
     * SUNAT un comprobante emitido se anula, no desaparece.
     */
    public void anular() {
        this.estado = ANULADA;
    }

    public boolean estaAnulada() {
        return ANULADA.equals(estado);
    }

    /** El comprobante tal como se nombra: {@code B001-15}. */
    public String referencia() {
        return serie + "-" + numero;
    }

    public Long getId()                  { return id; }
    public Long getEmpresaId()           { return empresaId; }
    public Long getAlmacenId()           { return almacenId; }
    public Long getUsuarioId()           { return usuarioId; }
    public Long getCajaId()              { return cajaId; }
    public Long getClienteId()           { return clienteId; }
    public String getSerie()             { return serie; }
    public Long getNumero()              { return numero; }
    public String getTipoComprobante()   { return tipoComprobante; }
    public String getClienteNombre()     { return clienteNombre; }
    public String getClienteTipoDoc()    { return clienteTipoDoc; }
    public String getClienteDocumento()  { return clienteDocumento; }
    public OffsetDateTime getFecha()     { return fecha; }
    public String getMoneda()            { return moneda; }
    public BigDecimal getSubtotal()      { return subtotal; }
    public BigDecimal getIgv()           { return igv; }
    public BigDecimal getTotal()         { return total; }
    public BigDecimal getDescuento()     { return descuento; }
    public String getMetodoPago()        { return metodoPago; }
    public BigDecimal getMontoRecibido() { return montoRecibido; }
    public BigDecimal getVuelto()        { return vuelto; }
    public String getEstado()            { return estado; }
    public String getClaveIdempotencia() { return claveIdempotencia; }
}
