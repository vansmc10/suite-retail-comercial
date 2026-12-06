package pe.suiteretail.plan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import pe.suiteretail.common.EntidadAuditable;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Un plan que la plataforma vende: precio por ciclo, límite de usuarios y
 * los módulos que incluye (estos en {@code plan_modulo}).
 *
 * <p>No pertenece a ninguna empresa: es catálogo de la plataforma y solo lo
 * administra el superadministrador. Como el resto de datos con historia, no
 * se borra: se desactiva, y las empresas que ya lo tienen lo conservan.
 */
@Entity
@Table(name = "planes")
@DynamicUpdate
public class Plan extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String nombre;

    /** Identificador interno. No cambia: puede estar en enlaces y en datos semilla. */
    @Column(nullable = false, length = 40, updatable = false)
    private String slug;

    /** Precio por ciclo, no por mes: un plan anual guarda el precio del año. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(nullable = false, length = 15)
    private String ciclo;

    @Column(length = 255)
    private String descripcion;

    /** Usuarios activos que admite cada empresa. Nulo = sin límite. */
    @Column(name = "max_usuarios")
    private Integer maxUsuarios;

    @Column(nullable = false)
    private int orden;

    @Column(nullable = false)
    private boolean activo = true;

    protected Plan() { }

    public static Plan nuevo(String slug) {
        Plan p = new Plan();
        p.slug = slug;
        return p;
    }

    public void actualizar(String nombre, BigDecimal precio, String ciclo, String descripcion,
                           Integer maxUsuarios, int orden, boolean activo) {
        this.nombre = nombre;
        this.precio = precio;
        this.ciclo = ciclo;
        this.descripcion = descripcion;
        this.maxUsuarios = maxUsuarios;
        this.orden = orden;
        this.activo = activo;
    }

    public void cambiarEstado(boolean activo) {
        this.activo = activo;
    }

    /** Cuántos meses cubre un ciclo de cobro. */
    public static int mesesDelCiclo(String ciclo) {
        return switch (ciclo) {
            case "trimestral" -> 3;
            case "semestral" -> 6;
            case "anual" -> 12;
            default -> 1;
        };
    }

    /**
     * El precio llevado a un mes, para comparar planes de ciclos distintos y
     * para calcular suscripciones de cualquier duración.
     */
    public BigDecimal precioMensual() {
        return precio.divide(BigDecimal.valueOf(mesesDelCiclo(ciclo)), 2, RoundingMode.HALF_UP);
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public String getSlug() { return slug; }
    public BigDecimal getPrecio() { return precio; }
    public String getCiclo() { return ciclo; }
    public String getDescripcion() { return descripcion; }
    public Integer getMaxUsuarios() { return maxUsuarios; }
    public int getOrden() { return orden; }
    public boolean isActivo() { return activo; }
}
