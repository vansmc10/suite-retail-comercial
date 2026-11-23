package pe.suiteretail.compra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Una línea de la compra.
 *
 * <p>Guarda el código y la descripción del producto <b>copiados en el
 * momento</b>, no solo su id. No es redundancia: si el producto se renombra
 * o se da de baja, la compra del año pasado tiene que seguir diciendo qué se
 * compró y con qué nombre figuraba entonces. Un documento que cambia de
 * contenido cuando se edita el catálogo no sirve para cuadrar nada.
 */
@Entity
@Table(name = "compra_detalles")
public class CompraDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "compra_id", nullable = false, updatable = false)
    private Long compraId;

    /** Puede quedar en nulo si el producto se borra físicamente algún día. */
    @Column(name = "producto_id", updatable = false)
    private Long productoId;

    @Column(length = 60, updatable = false)
    private String codigo;

    @Column(nullable = false, length = 255, updatable = false)
    private String descripcion;

    @Column(nullable = false, precision = 14, scale = 3, updatable = false)
    private BigDecimal cantidad;

    @Column(name = "costo_unitario", nullable = false, precision = 14, scale = 4,
            updatable = false)
    private BigDecimal costoUnitario;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal subtotal;

    protected CompraDetalle() { }

    public static CompraDetalle de(Long empresaId, Long compraId, Long productoId,
                                   String codigo, String descripcion,
                                   BigDecimal cantidad, BigDecimal costoUnitario,
                                   BigDecimal subtotal) {
        CompraDetalle d = new CompraDetalle();
        d.empresaId = empresaId;
        d.compraId = compraId;
        d.productoId = productoId;
        d.codigo = codigo;
        d.descripcion = descripcion;
        d.cantidad = cantidad;
        d.costoUnitario = costoUnitario;
        d.subtotal = subtotal;
        return d;
    }

    public Long getId()                 { return id; }
    public Long getCompraId()           { return compraId; }
    public Long getProductoId()         { return productoId; }
    public String getCodigo()           { return codigo; }
    public String getDescripcion()      { return descripcion; }
    public BigDecimal getCantidad()     { return cantidad; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public BigDecimal getSubtotal()     { return subtotal; }
}
