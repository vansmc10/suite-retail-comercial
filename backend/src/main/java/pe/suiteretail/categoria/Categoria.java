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

/**
 * Categoría de productos. Catálogo propio de cada empresa.
 *
 * <p>Vive en su propio paquete y no dentro de {@code producto} porque es un
 * módulo con su propia entrada de menú, sus propios permisos y sus propias
 * reglas. Que un producto la referencie no la convierte en parte de
 * Productos.
 */
@Entity
@Table(name = "categorias")
@DynamicUpdate
public class Categoria extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Invariante: una categoría no cambia de empresa. */
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(length = 255)
    private String descripcion;

    /** Color con el que se distingue en listados y en el punto de venta. */
    @Column(nullable = false, length = 20)
    private String color = "#10b981";

    /**
     * Nombre del icono. Está previsto para el punto de venta, donde ayuda a
     * reconocer la categoría de un golpe de vista, pero la interfaz de
     * gestión las distingue por color: montar un selector de iconos sin
     * tener el juego completo solo serviría para mostrar huecos.
     */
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

    /**
     * Baja lógica. El servicio solo la permite si ninguna ficha de producto
     * activa la está usando, de modo que no queden productos apuntando a una
     * categoría que ya no aparece en ninguna lista.
     */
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
