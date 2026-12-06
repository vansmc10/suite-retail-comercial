package pe.suiteretail.usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import pe.suiteretail.common.EntidadAuditable;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Usuario del sistema.
 *
 * <p>{@code @DynamicUpdate} hace que Hibernate genere el {@code UPDATE} solo
 * con las columnas que realmente cambiaron. Sin esta anotación, un login
 * —que únicamente toca {@code ultimo_acceso_at} e {@code intentos_fallidos}—
 * reescribía las catorce columnas de la fila, {@code password_hash} incluida.
 * Además de ser tráfico inútil, abría la puerta a que cualquier error futuro
 * sobrescribiera el hash de la contraseña con un valor obsoleto leído en otra
 * transacción.
 */
@Entity
@Table(name = "users")
@DynamicUpdate
public class Usuario extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Empresa a la que pertenece el usuario. {@code null} solo en superadmins.
     *
     * <p>{@code updatable = false}: un usuario nunca cambia de empresa. Si
     * hiciera falta moverlo, se crea uno nuevo en la empresa destino y se da
     * de baja el anterior, porque sus ventas, cajas y movimientos quedan
     * atados a la empresa original. Hibernate ya no emitirá jamás esta
     * columna en un {@code UPDATE}, así que ni un error de código puede
     * reasignar a alguien de inquilino.
     */
    @Column(name = "empresa_id", updatable = false)
    private Long empresaId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rol_id")
    private Rol rol;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(length = 100)
    private String cargo;

    @Column(name = "avatar_key")
    private String avatarKey;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(nullable = false)
    private boolean superadmin;

    @Column(name = "ultimo_acceso_at")
    private OffsetDateTime ultimoAccesoEn;

    @Column(name = "intentos_fallidos", nullable = false)
    private short intentosFallidos;

    @Column(name = "bloqueado_hasta")
    private OffsetDateTime bloqueadoHasta;

    @Column(name = "deleted_at")
    private OffsetDateTime eliminadoEn;

    protected Usuario() { }

    /**
     * Usuario nuevo de una empresa.
     *
     * <p>Recibe el hash ya calculado, nunca la contraseña en claro: así esta
     * clase no puede, ni por error, guardar una contraseña sin cifrar.
     */
    public static Usuario nuevo(Long empresaId, Rol rol, String nombre, String email,
                                String passwordHash, String cargo) {
        Usuario u = new Usuario();
        u.empresaId = empresaId;
        u.rol = rol;
        u.nombre = nombre;
        u.email = email;
        u.passwordHash = passwordHash;
        u.cargo = cargo;
        u.activo = true;
        u.superadmin = false;
        return u;
    }

    /**
     * Repone la contraseña y levanta un posible bloqueo por intentos fallidos:
     * quien pide una clave nueva suele ser justo quien se quedó bloqueado.
     */
    public void cambiarClave(String passwordHash) {
        this.passwordHash = passwordHash;
        this.intentosFallidos = 0;
        this.bloqueadoHasta = null;
    }

    public void cambiarEstado(boolean activo) {
        this.activo = activo;
    }

    /** ¿La cuenta está bloqueada por intentos fallidos en este momento? */
    public boolean estaBloqueado() {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(OffsetDateTime.now());
    }

    public void registrarAccesoCorrecto() {
        // Microsegundos: es la precisión real de timestamptz en PostgreSQL.
        // Guardar nanosegundos haría que la entidad en memoria dejara de
        // coincidir con la fila recién escrita.
        this.ultimoAccesoEn = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.intentosFallidos = 0;
        this.bloqueadoHasta = null;
    }

    /**
     * Suma un intento fallido y bloquea la cuenta al alcanzar el máximo.
     * Sin esto, una contraseña débil cae por fuerza bruta en minutos.
     */
    public void registrarAccesoFallido(int maxIntentos, java.time.Duration bloqueo) {
        this.intentosFallidos++;
        if (this.intentosFallidos >= maxIntentos) {
            this.bloqueadoHasta = OffsetDateTime.now().plus(bloqueo)
                    .truncatedTo(ChronoUnit.MICROS);
            this.intentosFallidos = 0;
        }
    }

    public Long getId() { return id; }
    public Long getEmpresaId() { return empresaId; }
    public Rol getRol() { return rol; }
    public String getNombre() { return nombre; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getCargo() { return cargo; }
    public String getAvatarKey() { return avatarKey; }
    public boolean isActivo() { return activo; }
    public boolean isSuperadmin() { return superadmin; }
    public OffsetDateTime getUltimoAccesoEn() { return ultimoAccesoEn; }
    public OffsetDateTime getBloqueadoHasta() { return bloqueadoHasta; }
    public OffsetDateTime getEliminadoEn() { return eliminadoEn; }
}
