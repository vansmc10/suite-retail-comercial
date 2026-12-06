package pe.suiteretail.producto;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import pe.suiteretail.categoria.Categoria;
import pe.suiteretail.common.EntidadAuditable;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/** Producto del catálogo. */
@Entity
@Table(name = "productos")
@DynamicUpdate
public class Producto extends EntidadAuditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Empresa dueña del producto. */
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    /** La clave foránea real en la base es compuesta ({@code (empresa_id, categoria_id)} contra {@code (empresa_id, id)} de categorías) así que apuntar a una categoría de otra empresa es imposible por construcción, no por disciplina del código. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id")
    private Unidad unidad;

    /** Proveedor habitual. */
    @Column(name = "proveedor_id")
    private Long proveedorId;

    @Column(nullable = false, length = 60)
    private String codigo;

    @Column(name = "codigo_barras", length = 60)
    private String codigoBarras;

    @Column(nullable = false, length = 255)
    private String nombre;

    @Column(length = 255)
    private String descripcion;

    @Column(name = "precio_compra", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioCompra = BigDecimal.ZERO;

    @Column(name = "precio_venta", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioVenta = BigDecimal.ZERO;

    @Column(name = "stock_minimo", nullable = false, precision = 14, scale = 3)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    /** Catálogo 07 de SUNAT. */
    @Column(name = "tipo_afectacion_igv", nullable = false, length = 2)
    private String tipoAfectacionIgv = "10";

    @Column(name = "imagen_key", length = 255)
    private String imagenKey;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "deleted_at")
    private OffsetDateTime eliminadoEn;

    protected Producto() { }

    /** Crea un producto para una empresa. */
    public static Producto nuevo(Long empresaId, String codigo, String nombre) {
        Producto p = new Producto();
        p.empresaId = empresaId;
        p.codigo = codigo;
        p.nombre = nombre;
        return p;
    }

    /** Cambia los datos editables. */
    public void actualizar(String nombre,
                           String descripcion,
                           Categoria categoria,
                           Unidad unidad,
                           Long proveedorId,
                           String codigoBarras,
                           BigDecimal precioCompra,
                           BigDecimal precioVenta,
                           BigDecimal stockMinimo,
                           String tipoAfectacionIgv,
                           boolean activo) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.categoria = categoria;
        this.unidad = unidad;
        this.proveedorId = proveedorId;
        this.codigoBarras = (codigoBarras == null || codigoBarras.isBlank()) ? null : codigoBarras;
        this.precioCompra = precioCompra;
        this.precioVenta = precioVenta;
        this.stockMinimo = stockMinimo;
        this.tipoAfectacionIgv = tipoAfectacionIgv;
        this.activo = activo;
    }

    /** Baja lógica. */
    public void eliminar() {
        this.eliminadoEn = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.activo = false;
    }

    public boolean estaEliminado() {
        return eliminadoEn != null;
    }

    /** Cambia solo el precio de compra. */
    public void ajustarPrecioCompra(BigDecimal nuevoCosto) {
        this.precioCompra = nuevoCosto;
    }

    public Long getId()                 { return id; }
    public Long getEmpresaId()          { return empresaId; }
    public Categoria getCategoria()     { return categoria; }
    public Unidad getUnidad()           { return unidad; }
    public Long getProveedorId()        { return proveedorId; }
    public String getCodigo()           { return codigo; }
    public String getCodigoBarras()     { return codigoBarras; }
    public String getNombre()           { return nombre; }
    public String getDescripcion()      { return descripcion; }
    public BigDecimal getPrecioCompra() { return precioCompra; }
    public BigDecimal getPrecioVenta()  { return precioVenta; }
    public BigDecimal getStockMinimo()  { return stockMinimo; }
    public String getTipoAfectacionIgv(){ return tipoAfectacionIgv; }
    public String getImagenKey()        { return imagenKey; }
    public boolean isActivo()           { return activo; }
    public OffsetDateTime getEliminadoEn() { return eliminadoEn; }
}
