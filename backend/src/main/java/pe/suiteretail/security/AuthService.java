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

/** Autenticación con usuario y contraseña. */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Mismo mensaje para usuario inexistente y contraseña incorrecta. */
    private static final String CREDENCIALES_INVALIDAS = "Las credenciales no son correctas.";

    /** Hash BCrypt válido de una frase que nadie usa como contraseña. */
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
            passwordEncoder.matches(password, HASH_FICTICIO);
            throw new CredencialesInvalidasException(CREDENCIALES_INVALIDAS);
        }

        if (usuario.isSuperadmin()) {
            contextoSesion.fijarSuperadmin();
        } else if (usuario.getEmpresaId() != null) {
            contextoSesion.fijarEmpresa(usuario.getEmpresaId());
        } else {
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
