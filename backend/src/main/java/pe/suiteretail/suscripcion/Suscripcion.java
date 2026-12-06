package pe.suiteretail.suscripcion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.suiteretail.common.EntidadAuditable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Una contratación de la plataforma: qué plan, por cuánto tiempo, con qué
 * descuento y cuánto se cobró.
 *
 * <p>Es un comprobante: una vez emitida no cambia. Por eso guarda copia del
 * nombre del plan y de su precio, para que el ticket de hace un año siga
 * diciendo lo mismo aunque el plan cambie de precio.
 */
@Entity
@Table(name = "suscripciones")
public class Suscripcion extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    /** Quién la registró: el superadministrador. */
    @Column(name = "user_id", updatable = false)
    private Long usuarioId;

    @Column(name = "plan_id", updatable = false)
    private Long planId;

    @Column(name = "plan_nombre", nullable = false, length = 60, updatable = false)
    private String planNombre;

    /** Precio mensual del plan al momento de contratar. */
    @Column(name = "precio_unitario", nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal precioUnitario;

    @Column(nullable = false, updatable = false)
    private int duracion;

    @Column(nullable = false, length = 10, updatable = false)
    private String unidad;

    /** El valor escrito: un monto en soles o un porcentaje, según {@link #tipoDescuento}. */
    @Column(nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal descuento;

    @Column(name = "tipo_descuento", nullable = false, length = 12, updatable = false)
    private String tipoDescuento;

    @Column(nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal total;

    @Column(name = "fecha_compra", nullable = false, updatable = false)
    private OffsetDateTime fechaCompra;

    @Column(name = "fecha_inicio", nullable = false, updatable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin", nullable = false, updatable = false)
    private LocalDate fechaFin;

    @Column(nullable = false, length = 20, updatable = false)
    private String metodo;

    @Column(length = 255, updatable = false)
    private String nota;

    protected Suscripcion() { }

    /** Un comprobante se emite con todos sus datos de una vez. */
    public static Suscripcion emitir(Long empresaId, Long usuarioId, Long planId, String planNombre,
                                     BigDecimal precioUnitario, int duracion, String unidad,
                                     BigDecimal descuento, String tipoDescuento,
                                     BigDecimal subtotal, BigDecimal total,
                                     OffsetDateTime fechaCompra, LocalDate fechaInicio,
                                     LocalDate fechaFin, String metodo, String nota) {
        Suscripcion s = new Suscripcion();
        s.empresaId = empresaId;
        s.usuarioId = usuarioId;
        s.planId = planId;
        s.planNombre = planNombre;
        s.precioUnitario = precioUnitario;
        s.duracion = duracion;
        s.unidad = unidad;
        s.descuento = descuento;
        s.tipoDescuento = tipoDescuento;
        s.subtotal = subtotal;
        s.total = total;
        s.fechaCompra = fechaCompra;
        s.fechaInicio = fechaInicio;
        s.fechaFin = fechaFin;
        s.metodo = metodo;
        s.nota = nota;
        return s;
    }

    public Long getId() { return id; }
    public Long getEmpresaId() { return empresaId; }
    public Long getPlanId() { return planId; }
    public String getPlanNombre() { return planNombre; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public int getDuracion() { return duracion; }
    public String getUnidad() { return unidad; }
    public BigDecimal getDescuento() { return descuento; }
    public String getTipoDescuento() { return tipoDescuento; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTotal() { return total; }
    public OffsetDateTime getFechaCompra() { return fechaCompra; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public String getMetodo() { return metodo; }
    public String getNota() { return nota; }
}
