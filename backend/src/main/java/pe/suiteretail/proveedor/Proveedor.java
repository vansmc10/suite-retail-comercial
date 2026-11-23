package pe.suiteretail.proveedor;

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
 * Proveedor al que la empresa le compra mercadería.
 *
 * <p>A diferencia de una categoría, un proveedor <b>es un dato histórico</b>:
 * cada compra registrada apunta a él. Por eso se da de baja lógicamente y
 * nunca se borra, aunque ya no se le compre: una compra del año pasado tiene
 * que seguir diciendo a quién se le hizo.
 */
@Entity
@Table(name = "proveedores")
@DynamicUpdate
public class Proveedor extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Invariante: un proveedor no cambia de empresa. */
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "tipo_documento", nullable = false, length = 20)
    private String tipoDocumento = "RUC";

    /**
     * Número del documento. Opcional: hay proveedores informales a los que se
     * les compra sin comprobante, y obligarlo haría que alguien inventara un
     * número para poder guardar.
     */
    @Column(name = "numero_documento", length = 20)
    private String numeroDocumento;

    @Column(name = "razon_social", nullable = false, length = 255)
    private String razonSocial;

    @Column(length = 255)
    private String contacto;

    @Column(length = 30)
    private String telefono;

    @Column(length = 255)
    private String email;

    @Column(length = 255)
    private String direccion;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "deleted_at")
    private OffsetDateTime eliminadoEn;

    protected Proveedor() { }

    public static Proveedor nuevo(Long empresaId, String razonSocial) {
        Proveedor p = new Proveedor();
        p.empresaId = empresaId;
        p.razonSocial = razonSocial;
        return p;
    }

    public void actualizar(String tipoDocumento, String numeroDocumento,
                           String razonSocial, String contacto, String telefono,
                           String email, String direccion, boolean activo) {
        this.tipoDocumento = tipoDocumento;
        this.numeroDocumento = numeroDocumento;
        this.razonSocial = razonSocial;
        this.contacto = contacto;
        this.telefono = telefono;
        this.email = email;
        this.direccion = direccion;
        this.activo = activo;
    }

    /**
     * Baja lógica.
     *
     * <p>No se comprueba si tiene compras, y es deliberado: a diferencia de
     * una categoría, dar de baja un proveedor no deja nada huérfano. Las
     * compras siguen apuntando a él y siguen mostrando su razón social; lo
     * único que cambia es que deja de ofrecerse al registrar compras nuevas.
     */
    public void eliminar() {
        this.eliminadoEn = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.activo = false;
    }

    public Long getId()                 { return id; }
    public Long getEmpresaId()          { return empresaId; }
    public String getTipoDocumento()    { return tipoDocumento; }
    public String getNumeroDocumento()  { return numeroDocumento; }
    public String getRazonSocial()      { return razonSocial; }
    public String getContacto()         { return contacto; }
    public String getTelefono()         { return telefono; }
    public String getEmail()            { return email; }
    public String getDireccion()        { return direccion; }
    public boolean isActivo()           { return activo; }
    public OffsetDateTime getEliminadoEn() { return eliminadoEn; }
}
