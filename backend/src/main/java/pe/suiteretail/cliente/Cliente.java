package pe.suiteretail.cliente;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import pe.suiteretail.common.EntidadAuditable;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Cliente del negocio.
 *
 * <p>Como el proveedor, es un dato histórico: cada venta apunta a él. Se da
 * de baja lógicamente y nunca se borra, porque una venta del año pasado tiene
 * que seguir diciendo a quién se le hizo.
 */
@Entity
@Table(name = "clientes")
@DynamicUpdate
public class Cliente extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    /** DNI por defecto: en un minorista, la mayoría de clientes son personas. */
    @Column(name = "tipo_documento", nullable = false, length = 20)
    private String tipoDocumento = "DNI";

    /**
     * Opcional, y es lo normal: en el mostrador se vende sin pedir documento
     * constantemente. Exigirlo convertiría cada venta en un interrogatorio.
     */
    @Column(name = "numero_documento", length = 20)
    private String numeroDocumento;

    @Column(nullable = false, length = 255)
    private String nombre;

    @Column(length = 30)
    private String telefono;

    @Column(length = 255)
    private String email;

    @Column(length = 255)
    private String direccion;

    /**
     * Cuánto se le fía. Cero significa que solo compra al contado, que es el
     * caso por defecto: el crédito se concede, no se presupone.
     */
    @Column(name = "credito_limite", nullable = false, precision = 12, scale = 2)
    private BigDecimal creditoLimite = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "deleted_at")
    private OffsetDateTime eliminadoEn;

    protected Cliente() { }

    public static Cliente nuevo(Long empresaId, String nombre) {
        Cliente c = new Cliente();
        c.empresaId = empresaId;
        c.nombre = nombre;
        return c;
    }

    public void actualizar(String tipoDocumento, String numeroDocumento, String nombre,
                           String telefono, String email, String direccion,
                           BigDecimal creditoLimite, boolean activo) {
        this.tipoDocumento = tipoDocumento;
        this.numeroDocumento = numeroDocumento;
        this.nombre = nombre;
        this.telefono = telefono;
        this.email = email;
        this.direccion = direccion;
        this.creditoLimite = creditoLimite;
        this.activo = activo;
    }

    /** Baja lógica. Sus ventas lo siguen nombrando. */
    public void eliminar() {
        this.eliminadoEn = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.activo = false;
    }

    public Long getId()                 { return id; }
    public Long getEmpresaId()          { return empresaId; }
    public String getTipoDocumento()    { return tipoDocumento; }
    public String getNumeroDocumento()  { return numeroDocumento; }
    public String getNombre()           { return nombre; }
    public String getTelefono()         { return telefono; }
    public String getEmail()            { return email; }
    public String getDireccion()        { return direccion; }
    public BigDecimal getCreditoLimite() { return creditoLimite; }
    public boolean isActivo()           { return activo; }
    public OffsetDateTime getEliminadoEn() { return eliminadoEn; }
}
