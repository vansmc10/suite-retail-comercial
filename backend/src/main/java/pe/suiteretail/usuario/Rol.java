package pe.suiteretail.usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "roles")
public class Rol {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id")
    private Long empresaId;

    @Column(nullable = false, length = 40)
    private String slug;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Column(length = 255)
    private String descripcion;

    @Column(nullable = false)
    private boolean sistema;

    protected Rol() { }

    public Long getId() { return id; }
    public Long getEmpresaId() { return empresaId; }
    public String getSlug() { return slug; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public boolean isSistema() { return sistema; }
}
