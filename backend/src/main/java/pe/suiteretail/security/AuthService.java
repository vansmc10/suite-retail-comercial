package pe.suiteretail.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.empresa.Empresa;
import pe.suiteretail.empresa.EmpresaRepository;
import pe.suiteretail.tenant.ContextoSesion;
import pe.suiteretail.usuario.Usuario;
import pe.suiteretail.usuario.UsuarioRepository;

import java.time.Duration;

/**
 * Autenticación con usuario y contraseña.
 *
 * <p>Comprueba cuatro cosas antes de dar por buena una sesión, y ninguna
 * sobra:
 * <ol>
 *   <li>que la cuenta no esté bloqueada por intentos fallidos;</li>
 *   <li>que el usuario esté activo;</li>
 *   <li>que la empresa esté activa;</li>
 *   <li>que la suscripción siga vigente.</li>
 * </ol>
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Mismo mensaje para usuario inexistente y contraseña incorrecta. */
    private static final String CREDENCIALES_INVALIDAS = "Las credenciales no son correctas.";

    /**
     * Hash BCrypt válido de una frase que nadie usa como contraseña. Sirve para
     * que la rama "el usuario no existe" gaste el mismo tiempo que la rama
     * "contraseña incorrecta".
     *
     * <p>Tiene que ser un hash bien formado: {@code BCryptPasswordEncoder}
     * valida el formato con una expresión regular y devuelve {@code false} sin
     * ejecutar BCrypt si no cuadra, lo que dejaría la defensa en nada.
     */
    private static final String HASH_FICTICIO =
            "$2b$12$lEt.KPPcog.tRUPmsJ9zse.BbCjP/KVuNESnEx00KYAeiHT.Piz/S";

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ContextoSesion contextoSesion;
    private final int maxIntentos;
    private final Duration bloqueo;

    public AuthService(UsuarioRepository usuarios,
                       EmpresaRepository empresas,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       ContextoSesion contextoSesion,
                       @Value("${app.login.max-intentos:5}") int maxIntentos,
                       @Value("${app.login.bloqueo:PT15M}") Duration bloqueo) {
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.contextoSesion = contextoSesion;
        this.maxIntentos = maxIntentos;
        this.bloqueo = bloqueo;
    }

    @Transactional
    public RespuestaLogin login(String email, String password) {
        Usuario usuario = usuarios.buscarPorEmailParaLogin(email)
                .orElse(null);

        if (usuario == null) {
            // Se gasta igualmente tiempo comparando contra un hash ficticio
            // para que responder "usuario no existe" no sea distinguible
            // por tiempo de respuesta de "contraseña incorrecta".
            passwordEncoder.matches(password, HASH_FICTICIO);
            throw new CredencialesInvalidasException(CREDENCIALES_INVALIDAS);
        }

        // Desde aquí la transacción actúa como la empresa del usuario. Hay que
        // declararlo ANTES de cualquier otra consulta o escritura: con RLS
        // aplicándose, sin contexto no se podría leer su empresa ni su rol, y
        // ni siquiera anotarle un intento fallido, porque el UPDATE tampoco
        // encontraría la fila.
        //
        // Fijarlo no concede nada a quien llama: solo acota lo que esta
        // transacción puede ver a los datos del propio usuario encontrado. La
        // contraseña se comprueba igual justo debajo.
        if (usuario.isSuperadmin()) {
            contextoSesion.fijarSuperadmin();
        } else if (usuario.getEmpresaId() != null) {
            contextoSesion.fijarEmpresa(usuario.getEmpresaId());
        } else {
            // Ni superadmin ni empresa: no hay contexto posible. Es un dato
            // inconsistente, no un fallo de credenciales.
            log.warn("El usuario {} no es superadmin y no tiene empresa asignada", usuario.getId());
            throw new ReglaNegocioException("Tu usuario no tiene una empresa asignada.");
        }

        if (usuario.estaBloqueado()) {
            throw new CredencialesInvalidasException(
                    "La cuenta está bloqueada temporalmente por intentos fallidos. "
                    + "Vuelve a intentarlo más tarde.");
        }

        if (!passwordEncoder.matches(password, usuario.getPasswordHash())) {
            usuario.registrarAccesoFallido(maxIntentos, bloqueo);
            log.info("Intento de acceso fallido para {}", email);
            throw new CredencialesInvalidasException(CREDENCIALES_INVALIDAS);
        }

        if (!usuario.isActivo()) {
            throw new ReglaNegocioException("Tu usuario está desactivado. Contacta al administrador.");
        }

        Empresa empresa = null;
        if (!usuario.isSuperadmin()) {
            // Ya hay contexto fijado, así que esta lectura pasa por RLS como
            // cualquier otra del sistema. Si devolviera vacío sería porque la
            // empresa no existe, no porque esté filtrada.
            empresa = empresas.buscarParaLogin(usuario.getEmpresaId())
                    .orElseThrow(() -> new ReglaNegocioException("La empresa no existe."));

            if (!empresa.isActivo()) {
                throw new ReglaNegocioException("La empresa está desactivada.");
            }
            if (!empresa.suscripcionVigente()) {
                throw new ReglaNegocioException(
                        "La suscripción venció el " + empresa.getFechaVencimiento()
                        + ". Regulariza el pago para seguir usando el sistema.");
            }
        }

        usuario.registrarAccesoCorrecto();

        return new RespuestaLogin(
                jwtService.emitir(usuario),
                jwtService.vigencia().toSeconds(),
                new RespuestaLogin.Perfil(
                        usuario.getId(),
                        usuario.getNombre(),
                        usuario.getEmail(),
                        usuario.getCargo(),
                        usuario.getRol() == null ? null : usuario.getRol().getSlug(),
                        usuario.isSuperadmin(),
                        empresa == null ? null : new RespuestaLogin.EmpresaResumen(
                                empresa.getId(),
                                empresa.getRazonSocial(),
                                empresa.getNombreComercial(),
                                empresa.getMoneda(),
                                empresa.getSimboloMoneda(),
                                empresa.getColorMarca(),
                                empresa.getIgv())));
    }
}
