package pe.suiteretail.empresa;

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

@Entity
@Table(name = "empresas")
public class Empresa extends EntidadAuditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "razon_social", nullable = false)
    private String razonSocial;

    @Column(name = "nombre_comercial")
    private String nombreComercial;

    @Column(length = 11)
    private String ruc;

    @Column(name = "rubro_id", nullable = false)
    private Long rubroId;

    @Column(name = "plan_id")
    private Long planId;

    private String direccion;

    @Column(length = 80)
    private String ciudad;

    @Column(length = 30)
    private String telefono;

    private String email;

    @Column(nullable = false, length = 3)
    private String moneda;

    @Column(name = "simbolo_moneda", nullable = false, length = 5)
    private String simboloMoneda;

    @Column(name = "color_marca", nullable = false, length = 20)
    private String colorMarca;

    /** Tasa de IGV de la empresa, en porcentaje (18.00). */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal igv;

    @Column(name = "logo_key")
    private String logoKey;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "deleted_at")
    private OffsetDateTime eliminadoEn;

    protected Empresa() { }

    /** Empresa nueva, tal como la da de alta el superadministrador del SaaS. */
    public static Empresa nueva(String razonSocial, Long rubroId, Long planId) {
        Empresa e = new Empresa();
        e.razonSocial = razonSocial;
        e.rubroId = rubroId;
        e.planId = planId;
        e.moneda = "PEN";
        e.simboloMoneda = "S/";
        e.colorMarca = "#10b981";
        e.igv = new BigDecimal("18.00");
        e.activo = true;
        return e;
    }

    /** Datos que administra el superadministrador. */
    public void actualizar(String razonSocial, String nombreComercial, String ruc,
                           Long rubroId, Long planId, String direccion, String ciudad,
                           String telefono, String email, LocalDate fechaVencimiento) {
        this.razonSocial = razonSocial;
        this.nombreComercial = nombreComercial;
        this.ruc = ruc;
        this.rubroId = rubroId;
        this.planId = planId;
        this.direccion = direccion;
        this.ciudad = ciudad;
        this.telefono = telefono;
        this.email = email;
        this.fechaVencimiento = fechaVencimiento;
    }

    /** Activa o desactiva el acceso de la empresa. */
    public void cambiarEstado(boolean activo) {
        this.activo = activo;
    }

    /** Aplica una suscripción recién cobrada. */
    public void renovar(Long planId, LocalDate vence) {
        this.planId = planId;
        this.fechaVencimiento = vence;
    }

    /** ¿La suscripción sigue vigente? Sin fecha = sin vencimiento. */
    public boolean suscripcionVigente() {
        return fechaVencimiento == null || !fechaVencimiento.isBefore(LocalDate.now());
    }

    public Long getId() { return id; }
    public String getRazonSocial() { return razonSocial; }
    public String getNombreComercial() { return nombreComercial; }
    public String getRuc() { return ruc; }
    public Long getRubroId() { return rubroId; }
    public Long getPlanId() { return planId; }
    public String getDireccion() { return direccion; }
    public String getCiudad() { return ciudad; }
    public String getTelefono() { return telefono; }
    public String getEmail() { return email; }
    public String getMoneda() { return moneda; }
    public String getSimboloMoneda() { return simboloMoneda; }
    public String getColorMarca() { return colorMarca; }
    public BigDecimal getIgv() { return igv; }
    public String getLogoKey() { return logoKey; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public boolean isActivo() { return activo; }
}
