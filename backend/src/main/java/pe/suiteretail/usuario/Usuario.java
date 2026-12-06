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

/** Usuario del sistema. */
@Entity
@Table(name = "users")
@DynamicUpdate
public class Usuario extends EntidadAuditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Empresa a la que pertenece el usuario. */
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

    /** Usuario nuevo de una empresa. */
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

    /** Repone la contraseña y levanta un posible bloqueo por intentos fallidos. */
    public void cambiarClave(String passwordHash) {
        this.passwordHash = passwordHash;
        this.intentosFallidos = 0;
        this.bloqueadoHasta = null;
    }

    public void cambiarEstado(boolean activo) {
        this.activo = activo;
    }

    /** ¿La cuenta está bloqueada por intentos fallidos en este momento?. */
    public boolean estaBloqueado() {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(OffsetDateTime.now());
    }

    public void registrarAccesoCorrecto() {
        this.ultimoAccesoEn = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.intentosFallidos = 0;
        this.bloqueadoHasta = null;
    }

    /** Suma un intento fallido y bloquea la cuenta al alcanzar el máximo. */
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
