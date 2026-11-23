package pe.suiteretail.venta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Una línea de la venta.
 *
 * <p>Copia del producto todo lo que el comprobante necesita decir: código,
 * descripción, unidad SUNAT y afectación de IGV. Un comprobante emitido no
 * puede cambiar porque alguien editó el catálogo después.
 */
@Entity
@Table(name = "venta_detalles")
public class VentaDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "venta_id", nullable = false, updatable = false)
    private Long ventaId;

    @Column(name = "producto_id", updatable = false)
    private Long productoId;

    @Column(length = 60, updatable = false)
    private String codigo;

    @Column(nullable = false, length = 255, updatable = false)
    private String descripcion;

    @Column(name = "unidad_sunat", nullable = false, length = 3, updatable = false)
    private String unidadSunat = "NIU";

    @Column(name = "tipo_afectacion_igv", nullable = false, length = 2, updatable = false)
    private String tipoAfectacionIgv = "10";

    @Column(nullable = false, precision = 14, scale = 3, updatable = false)
    private BigDecimal cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 14, scale = 4,
            updatable = false)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal descuento = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal subtotal;

    protected VentaDetalle() { }

    public static VentaDetalle de(Long empresaId, Long ventaId, Long productoId,
                                  String codigo, String descripcion, String unidadSunat,
                                  String tipoAfectacionIgv, BigDecimal cantidad,
                                  BigDecimal precioUnitario, BigDecimal descuento,
                                  BigDecimal subtotal) {
        VentaDetalle d = new VentaDetalle();
        d.empresaId = empresaId;
        d.ventaId = ventaId;
        d.productoId = productoId;
        d.codigo = codigo;
        d.descripcion = descripcion;
        d.unidadSunat = unidadSunat;
        d.tipoAfectacionIgv = tipoAfectacionIgv;
        d.cantidad = cantidad;
        d.precioUnitario = precioUnitario;
        d.descuento = descuento;
        d.subtotal = subtotal;
        return d;
    }

    public Long getId()                  { return id; }
    public Long getVentaId()             { return ventaId; }
    public Long getProductoId()          { return productoId; }
    public String getCodigo()            { return codigo; }
    public String getDescripcion()       { return descripcion; }
    public String getUnidadSunat()       { return unidadSunat; }
    public String getTipoAfectacionIgv() { return tipoAfectacionIgv; }
    public BigDecimal getCantidad()      { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getDescuento()     { return descuento; }
    public BigDecimal getSubtotal()      { return subtotal; }
}
