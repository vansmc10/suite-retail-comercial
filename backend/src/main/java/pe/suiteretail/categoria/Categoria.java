package pe.suiteretail.categoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import pe.suiteretail.common.EntidadAuditable;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/** Categoría de productos. */
@Entity
@Table(name = "categorias")
@DynamicUpdate
public class Categoria extends EntidadAuditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Invariante. */
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(length = 255)
    private String descripcion;

    /** Color con el que se distingue en listados y en el punto de venta. */
    @Column(nullable = false, length = 20)
    private String color = "#10b981";

    /** Nombre del icono. */
    @Column(nullable = false, length = 60)
    private String icono = "tag";

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "deleted_at")
    private OffsetDateTime eliminadoEn;

    protected Categoria() { }

    public static Categoria nueva(Long empresaId, String nombre) {
        Categoria c = new Categoria();
        c.empresaId = empresaId;
        c.nombre = nombre;
        return c;
    }

    public void actualizar(String nombre, String descripcion, String color, boolean activo) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.color = color;
        this.activo = activo;
    }

    /** Baja lógica. */
    public void eliminar() {
        this.eliminadoEn = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.activo = false;
    }

    public Long getId()             { return id; }
    public Long getEmpresaId()      { return empresaId; }
    public String getNombre()       { return nombre; }
    public String getDescripcion()  { return descripcion; }
    public String getColor()        { return color; }
    public String getIcono()        { return icono; }
    public boolean isActivo()       { return activo; }
    public OffsetDateTime getEliminadoEn() { return eliminadoEn; }
}
