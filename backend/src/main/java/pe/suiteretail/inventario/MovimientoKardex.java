package pe.suiteretail.inventario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Una línea del kardex. */
@Entity
@Table(name = "movimientos_kardex")
public class MovimientoKardex {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "almacen_id", nullable = false, updatable = false)
    private Long almacenId;

    @Column(name = "producto_id", nullable = false, updatable = false)
    private Long productoId;

    /** Quién lo hizo. */
    @Column(name = "user_id", updatable = false)
    private Long usuarioId;

    /** entrada o salida. */
    @Column(nullable = false, length = 15, updatable = false)
    private String tipo;

    @Column(nullable = false, length = 25, updatable = false)
    private String origen;

    /** Texto libre. */
    @Column(length = 50, updatable = false)
    private String referencia;

    /** Id del documento que lo provocó, si lo hay. */
    @Column(name = "referencia_id", updatable = false)
    private Long referenciaId;

    /** Siempre positiva. */
    @Column(nullable = false, precision = 14, scale = 3, updatable = false)
    private BigDecimal cantidad;

    @Column(name = "stock_anterior", nullable = false, precision = 14, scale = 3, updatable = false)
    private BigDecimal stockAnterior;

    @Column(name = "stock_nuevo", nullable = false, precision = 14, scale = 3, updatable = false)
    private BigDecimal stockNuevo;

    @Column(name = "costo_unitario", precision = 14, scale = 4, updatable = false)
    private BigDecimal costoUnitario;

    @Column(nullable = false, updatable = false)
    private OffsetDateTime fecha;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime creadoEn;

    protected MovimientoKardex() { }

    static MovimientoKardex registrar(Long empresaId, Long almacenId, Long productoId,
                                      Long usuarioId, String tipo, Origen origen,
                                      String referencia, Long referenciaId,
                                      BigDecimal cantidad, BigDecimal stockAnterior,
                                      BigDecimal stockNuevo, BigDecimal costoUnitario,
                                      OffsetDateTime fecha) {
        MovimientoKardex m = new MovimientoKardex();
        m.empresaId = empresaId;
        m.almacenId = almacenId;
        m.productoId = productoId;
        m.usuarioId = usuarioId;
        m.tipo = tipo;
        m.origen = origen.valor();
        m.referencia = referencia;
        m.referenciaId = referenciaId;
        m.cantidad = cantidad;
        m.stockAnterior = stockAnterior;
        m.stockNuevo = stockNuevo;
        m.costoUnitario = costoUnitario;
        m.fecha = fecha;
        return m;
    }

    public Long getId()                 { return id; }
    public Long getAlmacenId()          { return almacenId; }
    public Long getProductoId()         { return productoId; }
    public Long getUsuarioId()          { return usuarioId; }
    public String getTipo()             { return tipo; }
    public String getOrigen()           { return origen; }
    public String getReferencia()       { return referencia; }
    public Long getReferenciaId()       { return referenciaId; }
    public BigDecimal getCantidad()     { return cantidad; }
    public BigDecimal getStockAnterior(){ return stockAnterior; }
    public BigDecimal getStockNuevo()   { return stockNuevo; }
    public BigDecimal getCostoUnitario(){ return costoUnitario; }
    public OffsetDateTime getFecha()    { return fecha; }
}
