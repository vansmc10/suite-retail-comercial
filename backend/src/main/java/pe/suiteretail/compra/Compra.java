package pe.suiteretail.compra;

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
 * Cabecera de una compra de mercadería.
 *
 * <p>No tiene asociaciones JPA con sus líneas ni con el proveedor, igual que
 * el resto de entidades del sistema: las claves foráneas son compuestas
 * {@code (empresa_id, id)} y se navegan por repositorio. Mapearlas como
 * asociaciones obligaría a claves embebidas por todas partes a cambio de
 * nada.
 *
 * <p><b>No hay estado borrador.</b> El esquema solo admite {@code registrada}
 * y {@code anulada}, y es deliberado: una compra existe cuando la mercadería
 * entró. Guardar una compra «a medias» que no mueve stock sería un documento
 * que miente sobre el almacén.
 */
@Entity
@Table(name = "compras")
@DynamicUpdate
public class Compra extends EntidadAuditable {

    public static final String REGISTRADA = "registrada";
    public static final String ANULADA = "anulada";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "almacen_id", nullable = false, updatable = false)
    private Long almacenId;

    /** Quién la registró. No cambia aunque después la anule otra persona. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private Long usuarioId;

    @Column(name = "proveedor_id", updatable = false)
    private Long proveedorId;

    /** Correlativo interno, único por empresa junto con el número. */
    @Column(nullable = false, length = 10, updatable = false)
    private String serie;

    @Column(nullable = false, updatable = false)
    private Long numero;

    @Column(name = "tipo_documento", nullable = false, length = 20, updatable = false)
    private String tipoDocumento = "factura";

    /**
     * El número impreso en el documento del proveedor.
     *
     * <p>Es distinto de {@code serie}/{@code numero}: aquel es el correlativo
     * de esta empresa, este es el de quien vendió. Cuando alguien busca «la
     * factura F001-2345», busca este.
     */
    @Column(name = "documento_proveedor", length = 30, updatable = false)
    private String documentoProveedor;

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

    @Column(nullable = false, length = 20)
    private String estado = REGISTRADA;

    @Column(length = 255, updatable = false)
    private String observacion;

    protected Compra() { }

    public static Compra registrar(Long empresaId, Long almacenId, Long usuarioId,
                                   Long proveedorId, String serie, Long numero,
                                   String tipoDocumento, String documentoProveedor,
                                   OffsetDateTime fecha, String observacion) {
        Compra c = new Compra();
        c.empresaId = empresaId;
        c.almacenId = almacenId;
        c.usuarioId = usuarioId;
        c.proveedorId = proveedorId;
        c.serie = serie;
        c.numero = numero;
        c.tipoDocumento = tipoDocumento;
        c.documentoProveedor = documentoProveedor;
        c.fecha = fecha;
        c.observacion = observacion;
        return c;
    }

    /** Fija los importes una vez calculado el detalle. */
    public void asignarImportes(BigDecimal subtotal, BigDecimal igv, BigDecimal total) {
        this.subtotal = subtotal;
        this.igv = igv;
        this.total = total;
    }

    /**
     * Marca la compra como anulada.
     *
     * <p>El documento no se borra ni se edita: queda con su número y sus
     * líneas, marcado. Un correlativo con huecos es un correlativo que no
     * sirve para cuadrar nada.
     */
    public void anular() {
        this.estado = ANULADA;
    }

    public boolean estaAnulada() {
        return ANULADA.equals(estado);
    }

    /** El documento tal como se nombra: {@code C001-15}. */
    public String referencia() {
        return serie + "-" + numero;
    }

    public Long getId()                   { return id; }
    public Long getEmpresaId()            { return empresaId; }
    public Long getAlmacenId()            { return almacenId; }
    public Long getUsuarioId()            { return usuarioId; }
    public Long getProveedorId()          { return proveedorId; }
    public String getSerie()              { return serie; }
    public Long getNumero()               { return numero; }
    public String getTipoDocumento()      { return tipoDocumento; }
    public String getDocumentoProveedor() { return documentoProveedor; }
    public OffsetDateTime getFecha()      { return fecha; }
    public String getMoneda()             { return moneda; }
    public BigDecimal getSubtotal()       { return subtotal; }
    public BigDecimal getIgv()            { return igv; }
    public BigDecimal getTotal()          { return total; }
    public String getEstado()             { return estado; }
    public String getObservacion()        { return observacion; }
}
