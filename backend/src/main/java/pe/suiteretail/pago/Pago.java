package pe.suiteretail.pago;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import pe.suiteretail.common.EntidadAuditable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Un cobro que la plataforma recibió de una empresa cliente.
 *
 * <p>Lo crea una suscripción al emitirse, o el superadministrador a mano
 * cuando un cliente paga un mes sin renovar. No se borra: si se registró por
 * error se anula, con su motivo, y deja de sumar.
 */
@Entity
@Table(name = "pagos")
@DynamicUpdate
public class Pago extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    /** La suscripción que lo originó, si vino de una. */
    @Column(name = "suscripcion_id", updatable = false)
    private Long suscripcionId;

    @Column(name = "user_id", updatable = false)
    private Long usuarioId;

    @Column(name = "plan_nombre", length = 60, updatable = false)
    private String planNombre;

    @Column(nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal monto;

    /** El mes que paga, AAAA-MM. Puede no coincidir con la fecha del cobro. */
    @Column(nullable = false, length = 7, updatable = false)
    private String periodo;

    @Column(name = "metodo_pago", nullable = false, length = 20, updatable = false)
    private String metodoPago;

    /** Cuándo se recibió el dinero. */
    @Column(nullable = false, updatable = false)
    private LocalDate fecha;

    @Column(length = 255, updatable = false)
    private String nota;

    @Column(name = "anulado_at")
    private OffsetDateTime anuladoEn;

    @Column(name = "motivo_anulacion", length = 255)
    private String motivoAnulacion;

    protected Pago() { }

    public static Pago registrar(Long empresaId, Long suscripcionId, Long usuarioId,
                                 String planNombre, BigDecimal monto, String periodo,
                                 String metodoPago, LocalDate fecha, String nota) {
        Pago p = new Pago();
        p.empresaId = empresaId;
        p.suscripcionId = suscripcionId;
        p.usuarioId = usuarioId;
        p.planNombre = planNombre;
        p.monto = monto;
        p.periodo = periodo;
        p.metodoPago = metodoPago;
        p.fecha = fecha;
        p.nota = nota;
        return p;
    }

    public void anular(String motivo) {
        this.anuladoEn = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.motivoAnulacion = motivo;
    }

    public boolean isAnulado() {
        return anuladoEn != null;
    }

    public Long getId() { return id; }
    public Long getEmpresaId() { return empresaId; }
    public Long getSuscripcionId() { return suscripcionId; }
    public String getPlanNombre() { return planNombre; }
    public BigDecimal getMonto() { return monto; }
    public String getPeriodo() { return periodo; }
    public String getMetodoPago() { return metodoPago; }
    public LocalDate getFecha() { return fecha; }
    public String getNota() { return nota; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
}
