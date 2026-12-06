package pe.suiteretail.empresa;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.modulo.ModuloRepository;
import pe.suiteretail.usuario.Rol;
import pe.suiteretail.usuario.RolRepository;
import pe.suiteretail.usuario.Usuario;
import pe.suiteretail.usuario.UsuarioRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reglas de la consola del superadministrador del SaaS. */
@Service
public class EmpresaService {
    /** Para pasar a {@code IN (:visibles)} cuando no se marca ninguno. */
    private static final List<String> NINGUNO = List.of("-");

    private final EmpresaRepository empresas;
    private final ModuloRepository modulos;
    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder passwordEncoder;

    public EmpresaService(EmpresaRepository empresas, ModuloRepository modulos,
                          UsuarioRepository usuarios, RolRepository roles,
                          PasswordEncoder passwordEncoder) {
        this.empresas = empresas;
        this.modulos = modulos;
        this.usuarios = usuarios;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public EmpresaDtos.Catalogos catalogos() {
        return new EmpresaDtos.Catalogos(
                modulos.rubros().stream().map(EmpresaDtos.Rubro::de).toList(),
                modulos.planes().stream().map(EmpresaDtos.Plan::de).toList());
    }

    @Transactional(readOnly = true)
    public List<EmpresaDtos.Resumen> listar(String texto, Boolean activas) {
        String limpio = vacioComoNulo(texto);
        return empresas.listarParaConsola(limpio, activas).stream()
                .map(EmpresaDtos.Resumen::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public EmpresaDtos.Detalle obtener(Long id) {
        return detalle(buscarViva(id));
    }

    /** Da de alta un negocio con todo lo que necesita para empezar a operar el mismo día. */
    @Transactional
    public EmpresaDtos.Detalle crear(EmpresaDtos.Alta alta) {
        EmpresaDtos.Guardar datos = alta.empresa();
        String ruc = vacioComoNulo(datos.ruc());

        comprobarCatalogos(datos, null);
        comprobarRuc(ruc, null);
        String email = comprobarEmailLibre(alta.administrador().email());

        Empresa empresa = Empresa.nueva(datos.razonSocial().trim(),
                                        datos.rubroId(), datos.planId());
        aplicar(empresa, datos, ruc);
        empresa = empresas.save(empresa);

        Long id = empresa.getId();
        empresas.crearAlmacenPrincipal(id, empresa.getDireccion());
        empresas.crearUnidadesBase(id);
        empresas.crearCorrelativos(id);
        empresas.crearConfigFacturacion(id);

        Rol administrador = rolDeSistema("administrador");
        usuarios.save(Usuario.nuevo(id, administrador,
                                    alta.administrador().nombre().trim(), email,
                                    passwordEncoder.encode(alta.administrador().clave()),
                                    "Administrador"));

        return detalle(empresa);
    }

    @Transactional
    public EmpresaDtos.Detalle actualizar(Long id, EmpresaDtos.Guardar datos) {
        Empresa empresa = buscarViva(id);
        String ruc = vacioComoNulo(datos.ruc());

        comprobarCatalogos(datos, empresa.getPlanId());
        comprobarRuc(ruc, id);

        aplicar(empresa, datos, ruc);
        empresas.flush();
        return detalle(empresa);
    }

    @Transactional
    public EmpresaDtos.Detalle cambiarEstado(Long id, boolean activo) {
        Empresa empresa = buscarViva(id);
        empresa.cambiarEstado(activo);
        return detalle(empresa);
    }

    @Transactional(readOnly = true)
    public List<EmpresaDtos.ModuloEmpresa> modulos(Long id) {
        buscarViva(id);
        return opcionales(id);
    }

    /** Fija a mano qué módulos opcionales ve la empresa. */
    @Transactional
    public List<EmpresaDtos.ModuloEmpresa> grabarModulos(Long id, EmpresaDtos.Seleccion seleccion) {
        buscarViva(id);

        Map<String, ModuloRepository.FilaModuloEmpresa> disponibles =
                modulos.opcionalesDeEmpresa(id).stream()
                       .collect(Collectors.toMap(ModuloRepository.FilaModuloEmpresa::getSlug,
                                                 Function.identity()));

        Set<String> visibles = new HashSet<>();
        for (String slug : seleccion.visibles()) {
            if (slug == null || slug.isBlank()) {
                continue;
            }
            var modulo = disponibles.get(slug.trim());
            if (modulo == null) {
                throw new ReglaNegocioException(
                        "«" + slug + "» no es un módulo opcional. Los de núcleo no se eligen: "
                        + "los tiene todo negocio.");
            }
            if (!modulo.getEnPlan()) {
                throw new ReglaNegocioException(
                        "El módulo «" + modulo.getNombre() + "» no está incluido en el plan "
                        + "de la empresa. Cámbiala a un plan que lo incluya.");
            }
            visibles.add(modulo.getSlug());
        }

        modulos.borrarSeleccion(id);
        modulos.grabarSeleccion(id, visibles.isEmpty() ? NINGUNO : List.copyOf(visibles));
        return opcionales(id);
    }

    /** Quita la selección manual. */
    @Transactional
    public List<EmpresaDtos.ModuloEmpresa> segunRubro(Long id) {
        buscarViva(id);
        modulos.borrarSeleccion(id);
        return opcionales(id);
    }

    @Transactional(readOnly = true)
    public List<EmpresaDtos.UsuarioEmpresa> usuarios(Long id) {
        buscarViva(id);
        return usuarios.listarDeEmpresa(id).stream()
                .map(EmpresaDtos.UsuarioEmpresa::de)
                .toList();
    }

    @Transactional
    public EmpresaDtos.UsuarioEmpresa crearUsuario(Long id, EmpresaDtos.NuevoUsuario datos) {
        buscarViva(id);
        String email = comprobarEmailLibre(datos.email());
        comprobarCupo(id);

        Usuario usuario = usuarios.save(Usuario.nuevo(
                id, rolDeSistema(datos.rol()), datos.nombre().trim(), email,
                passwordEncoder.encode(datos.clave()), vacioComoNulo(datos.cargo())));

        return EmpresaDtos.UsuarioEmpresa.de(usuario);
    }

    /** Repone la contraseña de un usuario, por ejemplo si la olvidó. */
    @Transactional
    public void cambiarClave(Long id, Long usuarioId, EmpresaDtos.NuevaClave datos) {
        buscarUsuario(id, usuarioId).cambiarClave(passwordEncoder.encode(datos.clave()));
    }

    @Transactional
    public EmpresaDtos.UsuarioEmpresa cambiarEstadoUsuario(Long id, Long usuarioId, boolean activo) {
        Usuario usuario = buscarUsuario(id, usuarioId);

        if (activo == usuario.isActivo()) {
            return EmpresaDtos.UsuarioEmpresa.de(usuario);
        }

        if (activo) {
            comprobarCupo(id);
        } else if (esAdministrador(usuario)
                && usuarios.contarAdministradoresActivos(id) <= 1) {
            throw new ReglaNegocioException(
                    "No se puede desactivar al único administrador activo: la empresa se "
                    + "quedaría sin nadie que la gestione. Crea otro administrador antes.");
        }

        usuario.cambiarEstado(activo);
        return EmpresaDtos.UsuarioEmpresa.de(usuario);
    }

    private Empresa buscarViva(Long id) {
        return empresas.findByIdAndEliminadoEnIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa", id));
    }

    private Usuario buscarUsuario(Long empresaId, Long usuarioId) {
        buscarViva(empresaId);
        return usuarios.findByIdAndEmpresaIdAndEliminadoEnIsNull(usuarioId, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", usuarioId));
    }

    private EmpresaDtos.Detalle detalle(Empresa empresa) {
        return EmpresaDtos.Detalle.de(empresa,
                empresas.rubroYPlanDe(empresa.getId()).orElse(null));
    }

    private List<EmpresaDtos.ModuloEmpresa> opcionales(Long id) {
        return modulos.opcionalesDeEmpresa(id).stream()
                .map(EmpresaDtos.ModuloEmpresa::de)
                .toList();
    }

    private void comprobarCatalogos(EmpresaDtos.Guardar datos, Long planActual) {
        if (!modulos.existeRubro(datos.rubroId())) {
            throw new ReglaNegocioException("El rubro elegido no existe.");
        }
        boolean conserva = datos.planId().equals(planActual);
        if (!conserva && !modulos.existePlan(datos.planId())) {
            throw new ReglaNegocioException("El plan elegido no existe o está inactivo.");
        }
    }

    private void comprobarRuc(String ruc, Long idExcluido) {
        if (ruc != null && empresas.existeRuc(ruc, idExcluido)) {
            throw new ReglaNegocioException("Ya hay una empresa registrada con el RUC " + ruc + ".");
        }
    }

    private String comprobarEmailLibre(String email) {
        String limpio = email.trim().toLowerCase();
        if (usuarios.existeEmail(limpio)) {
            throw new ReglaNegocioException(
                    "El correo " + limpio + " ya está en uso en la plataforma. Cada usuario "
                    + "entra con su correo, así que no puede repetirse.");
        }
        return limpio;
    }

    /** El plan limita cuántos usuarios activos puede tener la empresa. */
    private void comprobarCupo(Long empresaId) {
        Integer maximo = empresas.rubroYPlanDe(empresaId)
                .map(EmpresaRepository.FilaPlan::getMaxUsuarios)
                .orElse(null);
        if (maximo != null && usuarios.contarActivos(empresaId) >= maximo) {
            throw new ReglaNegocioException(
                    "El plan de la empresa admite " + maximo + " usuarios activos y ya los "
                    + "tiene. Desactiva alguno o cámbiala a un plan mayor.");
        }
    }

    private Rol rolDeSistema(String slug) {
        return roles.findFirstByEmpresaIdIsNullAndSlug(slug)
                .orElseThrow(() -> new ReglaNegocioException("El rol «" + slug + "» no existe."));
    }

    private static boolean esAdministrador(Usuario usuario) {
        return usuario.getRol() != null && "administrador".equals(usuario.getRol().getSlug());
    }

    private static void aplicar(Empresa empresa, EmpresaDtos.Guardar datos, String ruc) {
        empresa.actualizar(
                datos.razonSocial().trim(),
                vacioComoNulo(datos.nombreComercial()),
                ruc,
                datos.rubroId(),
                datos.planId(),
                vacioComoNulo(datos.direccion()),
                vacioComoNulo(datos.ciudad()),
                vacioComoNulo(datos.telefono()),
                vacioComoNulo(datos.email()),
                datos.fechaVencimiento());
    }

    /** Un campo opcional vacío es ausencia de dato, no cadena vacía. */
    private static String vacioComoNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
