package pe.suiteretail.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pe.suiteretail.usuario.Usuario;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Emite y valida los JWT de acceso.
 *
 * <p>El token lleva la empresa del usuario. Ese dato es el que termina
 * alimentando las políticas RLS de PostgreSQL, así que no puede venir de
 * una cabecera ni de un parámetro: solo de un token firmado por el servidor.
 */
@Service
public class JwtService {

    public static final String CLAIM_EMPRESA = "empresa_id";
    public static final String CLAIM_SUPERADMIN = "superadmin";
    public static final String CLAIM_ROL = "rol";
    /**
     * Identificador del rol. Va en el token para poder resolver permisos sin
     * volver a cargar el usuario en cada petición; los permisos en sí NO
     * viajan aquí, se consultan a la base (ver {@code PermisoService}).
     */
    public static final String CLAIM_ROL_ID = "rol_id";
    public static final String CLAIM_NOMBRE = "nombre";

    private final SecretKey clave;
    private final Duration vigencia;

    public JwtService(
            @Value("${app.jwt.secreto}") String secreto,
            @Value("${app.jwt.vigencia:PT8H}") Duration vigencia) {

        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secreto debe tener al menos 32 caracteres (256 bits) para HS256");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.vigencia = vigencia;
    }

    public String emitir(Usuario usuario) {
        Instant ahora = Instant.now();

        var constructor = Jwts.builder()
                .subject(usuario.getId().toString())
                .claim(CLAIM_NOMBRE, usuario.getNombre())
                .claim(CLAIM_SUPERADMIN, usuario.isSuperadmin())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(vigencia)))
                .signWith(clave);

        if (usuario.getEmpresaId() != null) {
            constructor.claim(CLAIM_EMPRESA, usuario.getEmpresaId());
        }
        if (usuario.getRol() != null) {
            constructor.claim(CLAIM_ROL, usuario.getRol().getSlug());
            constructor.claim(CLAIM_ROL_ID, usuario.getRol().getId());
        }

        return constructor.compact();
    }

    /**
     * Valida la firma y la vigencia del token.
     *
     * @throws JwtException si el token es inválido, está manipulado o venció
     */
    public Claims leer(String token) {
        return Jwts.parser()
                .verifyWith(clave)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Duration vigencia() {
        return vigencia;
    }
}
