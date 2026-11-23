package pe.suiteretail.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.suiteretail.tenant.TenantContext;

import java.io.IOException;
import java.util.List;

/**
 * Valida el JWT de cada petición y fija el contexto de tenant.
 *
 * <p>El orden importa: el tenant queda fijado antes de que el controlador
 * toque la base de datos, porque {@code TenantDataSource} lo lee al pedir
 * la conexión.
 *
 * <p>El {@code finally} que limpia el contexto no es opcional. El hilo vuelve
 * al pool de Tomcat y, sin esa limpieza, la siguiente petición podría heredar
 * la empresa de la anterior.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String CABECERA = "Authorization";
    private static final String PREFIJO = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest peticion,
                                    @NonNull HttpServletResponse respuesta,
                                    @NonNull FilterChain cadena)
            throws ServletException, IOException {
        try {
            String token = extraerToken(peticion);
            if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                autenticar(token);
            }
            cadena.doFilter(peticion, respuesta);
        } finally {
            TenantContext.limpiar();
        }
    }

    private void autenticar(String token) {
        try {
            Claims claims = jwtService.leer(token);

            boolean superadmin = Boolean.TRUE.equals(claims.get(JwtService.CLAIM_SUPERADMIN, Boolean.class));
            Number empresaId = claims.get(JwtService.CLAIM_EMPRESA, Number.class);
            String rol = claims.get(JwtService.CLAIM_ROL, String.class);
            Number rolId = claims.get(JwtService.CLAIM_ROL_ID, Number.class);
            Long usuarioId = Long.valueOf(claims.getSubject());

            if (superadmin) {
                TenantContext.fijarSuperadmin();
            } else if (empresaId != null) {
                TenantContext.fijarEmpresa(empresaId.longValue());
            } else {
                // Token sin empresa y sin superadmin: no se puede resolver el
                // tenant, así que la petición sigue como anónima.
                return;
            }

            var autoridades = new java.util.ArrayList<SimpleGrantedAuthority>();
            autoridades.add(new SimpleGrantedAuthority(superadmin ? "ROLE_SUPERADMIN" : "ROLE_USUARIO"));
            if (rol != null) {
                autoridades.add(new SimpleGrantedAuthority("ROL_" + rol.toUpperCase()));
            }

            var principal = new UsuarioAutenticado(
                    usuarioId,
                    claims.get(JwtService.CLAIM_NOMBRE, String.class),
                    empresaId == null ? null : empresaId.longValue(),
                    rol,
                    rolId == null ? null : rolId.longValue(),
                    superadmin);

            var autenticacion = new UsernamePasswordAuthenticationToken(
                    principal, null, List.copyOf(autoridades));

            SecurityContextHolder.getContext().setAuthentication(autenticacion);

        } catch (JwtException | IllegalArgumentException e) {
            // Token inválido, manipulado o vencido: se deja la petición como
            // anónima y Spring Security responderá 401 donde corresponda.
            SecurityContextHolder.clearContext();
            TenantContext.limpiar();
        }
    }

    private String extraerToken(HttpServletRequest peticion) {
        String cabecera = peticion.getHeader(CABECERA);
        if (cabecera != null && cabecera.startsWith(PREFIJO)) {
            String token = cabecera.substring(PREFIJO.length()).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }
}
