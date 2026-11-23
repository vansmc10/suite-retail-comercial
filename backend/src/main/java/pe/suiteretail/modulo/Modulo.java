package pe.suiteretail.modulo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Módulo funcional del sistema (Productos, Ventas, Caja...).
 *
 * <p>Es catálogo global, no de una empresa: la tabla no tiene {@code
 * empresa_id} y por tanto no lleva políticas RLS. Qué módulos ve cada empresa
 * se decide en otras tres tablas —  {@code rubro_modulo}, {@code plan_modulo} y
 * {@code empresa_modulo}— y qué puede hacer cada rol dentro de uno, en
 * {@code rol_permisos}.
 *
 * <p>Sin setters: estas filas las crean las migraciones, no la aplicación.
 */
@Entity
@Table(name = "modulos")
public class Modulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String icono;

    private String ruta;

    @Column(nullable = false, length = 60)
    private String grupo;

    @Column(nullable = false)
    private Integer orden;

    @Column(nullable = false)
    private boolean nucleo;

    @Column(nullable = false)
    private boolean activo;

    protected Modulo() { }

    public Long getId()      { return id; }
    public String getNombre(){ return nombre; }
    public String getSlug()  { return slug; }
    public String getIcono() { return icono; }
    public String getRuta()  { return ruta; }
    public String getGrupo() { return grupo; }
    public Integer getOrden(){ return orden; }
    public boolean isNucleo(){ return nucleo; }
    public boolean isActivo(){ return activo; }
}
