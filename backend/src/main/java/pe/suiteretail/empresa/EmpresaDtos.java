package pe.suiteretail.empresa;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pe.suiteretail.modulo.ModuloRepository;
import pe.suiteretail.usuario.Usuario;
import pe.suiteretail.usuario.UsuarioRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Lo que entra y sale de la consola del superadministrador. */
public final class EmpresaDtos {

    private EmpresaDtos() { }

    // ------------------------------------------------------------------
    //  Catálogos para los formularios
    // ------------------------------------------------------------------

    public record Rubro(Long id, String nombre, String slug) {
        static Rubro de(ModuloRepository.FilaRubro f) {
            return new Rubro(f.getId(), f.getNombre(), f.getSlug());
        }
    }

    /** {@code maxUsuarios} nulo significa sin límite. */
    public record Plan(Long id, String nombre, String slug, BigDecimal precio,
                       String ciclo, Integer maxUsuarios) {
        static Plan de(ModuloRepository.FilaPlan f) {
            return new Plan(f.getId(), f.getNombre(), f.getSlug(), f.getPrecio(),
                            f.getCiclo(), f.getMaxUsuarios());
        }
    }

    public record Catalogos(List<Rubro> rubros, List<Plan> planes) { }

    // ------------------------------------------------------------------
    //  Empresas
    // ------------------------------------------------------------------

    /** Una fila del listado. */
    public record Resumen(
            Long id,
            String razonSocial,
            String nombreComercial,
            String ruc,
            String rubro,
            String plan,
            /** Para sugerir el monto de un cobro. Nulo si no tiene plan. */
            BigDecimal planPrecioMensual,
            boolean activo,
            LocalDate fechaVencimiento,
            boolean suscripcionVencida,
            long usuarios) {

        static Resumen de(EmpresaRepository.FilaEmpresa f) {
            LocalDate vence = f.getFechaVencimiento() == null
                    ? null
                    : LocalDate.parse(f.getFechaVencimiento());
            return new Resumen(f.getId(), f.getRazonSocial(), f.getNombreComercial(),
                               f.getRuc(), f.getRubro(), f.getPlan(), f.getPlanPrecioMensual(),
                               f.getActivo(), vence,
                               vence != null && vence.isBefore(LocalDate.now()),
                               f.getUsuarios());
        }
    }

    /** La ficha completa, para el formulario de edición. */
    public record Detalle(
            Long id,
            String razonSocial,
            String nombreComercial,
            String ruc,
            Long rubroId,
            String rubro,
            Long planId,
            String plan,
            Integer maxUsuarios,
            String direccion,
            String ciudad,
            String telefono,
            String email,
            boolean activo,
            LocalDate fechaVencimiento) {

        static Detalle de(Empresa e, EmpresaRepository.FilaPlan nombres) {
            return new Detalle(e.getId(), e.getRazonSocial(), e.getNombreComercial(),
                               e.getRuc(), e.getRubroId(),
                               nombres == null ? null : nombres.getRubro(),
                               e.getPlanId(),
                               nombres == null ? null : nombres.getPlan(),
                               nombres == null ? null : nombres.getMaxUsuarios(),
                               e.getDireccion(), e.getCiudad(), e.getTelefono(),
                               e.getEmail(), e.isActivo(), e.getFechaVencimiento());
        }
    }

    /** Datos de la empresa, al crearla o editarla. */
    public record Guardar(
            @NotBlank(message = "La razón social es obligatoria.")
            @Size(max = 255, message = "La razón social no puede pasar de 255 caracteres.")
            String razonSocial,

            @Size(max = 255, message = "El nombre comercial no puede pasar de 255 caracteres.")
            String nombreComercial,

            // Opcional: un negocio puede empezar sin RUC. Si viene, son once
            // dígitos, igual que el CHECK de la tabla.
            @Pattern(regexp = "^$|^\\d{11}$", message = "El RUC son 11 dígitos, sin letras ni guiones.")
            String ruc,

            @NotNull(message = "Elige el rubro del negocio.")
            Long rubroId,

            @NotNull(message = "Elige el plan contratado.")
            Long planId,

            @Size(max = 255, message = "La dirección no puede pasar de 255 caracteres.")
            String direccion,

            @Size(max = 80, message = "La ciudad no puede pasar de 80 caracteres.")
            String ciudad,

            @Size(max = 30, message = "El teléfono no puede pasar de 30 caracteres.")
            String telefono,

            @Email(message = "El correo de la empresa no tiene un formato válido.")
            @Size(max = 255, message = "El correo no puede pasar de 255 caracteres.")
            String email,

            /** Hasta cuándo puede entrar. Vacío = sin vencimiento. */
            LocalDate fechaVencimiento) {
    }

    /** El usuario con el que el cliente entrará por primera vez. */
    public record AdministradorInicial(
            @NotBlank(message = "El nombre del administrador es obligatorio.")
            @Size(max = 150, message = "El nombre no puede pasar de 150 caracteres.")
            String nombre,

            @NotBlank(message = "El correo del administrador es obligatorio.")
            @Email(message = "El correo del administrador no tiene un formato válido.")
            @Size(max = 255, message = "El correo no puede pasar de 255 caracteres.")
            String email,

            // 72 es el máximo que BCrypt tiene en cuenta: más allá lo ignora.
            @NotBlank(message = "La contraseña inicial es obligatoria.")
            @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
            String clave) {
    }

    /** Alta de empresa: la empresa y su administrador, en una sola operación. */
    public record Alta(
            @NotNull(message = "Faltan los datos de la empresa.")
            @Valid
            Guardar empresa,

            @NotNull(message = "Faltan los datos del administrador.")
            @Valid
            AdministradorInicial administrador) {
    }

    public record Estado(@NotNull(message = "Indica si queda activo o no.") Boolean activo) { }

    // ------------------------------------------------------------------
    //  Módulos de una empresa
    // ------------------------------------------------------------------

    /**
     * Un módulo opcional visto desde una empresa.
     *
     * @param enPlan    entra en el plan contratado; si no, no se puede mostrar
     * @param porRubro  el rubro lo trae por defecto
     * @param manual    hay una selección manual que manda sobre el rubro
     * @param visible   lo que la empresa ve de verdad en su menú
     */
    public record ModuloEmpresa(String slug, String nombre, String grupo,
                                boolean enPlan, boolean porRubro,
                                boolean manual, boolean visible) {

        static ModuloEmpresa de(ModuloRepository.FilaModuloEmpresa f) {
            boolean manual = f.getSeleccion() != null;
            boolean elegido = manual ? f.getSeleccion() : f.getPorRubro();
            return new ModuloEmpresa(f.getSlug(), f.getNombre(), f.getGrupo(),
                                     f.getEnPlan(), f.getPorRubro(), manual,
                                     f.getEnPlan() && elegido);
        }
    }

    /** La selección manual completa: los opcionales que la empresa verá. */
    public record Seleccion(
            @NotNull(message = "Envía la lista de módulos visibles, aunque esté vacía.")
            List<String> visibles) {
    }

    // ------------------------------------------------------------------
    //  Usuarios de una empresa
    // ------------------------------------------------------------------

    public record UsuarioEmpresa(Long id, String nombre, String email, String cargo,
                                 String rol, String rolNombre, boolean activo,
                                 String ultimoAcceso) {

        static UsuarioEmpresa de(UsuarioRepository.FilaUsuario f) {
            return new UsuarioEmpresa(f.getId(), f.getNombre(), f.getEmail(), f.getCargo(),
                                      f.getRol(), f.getRolNombre(), f.getActivo(),
                                      f.getUltimoAcceso());
        }

        static UsuarioEmpresa de(Usuario u) {
            return new UsuarioEmpresa(u.getId(), u.getNombre(), u.getEmail(), u.getCargo(),
                                      u.getRol() == null ? null : u.getRol().getSlug(),
                                      u.getRol() == null ? null : u.getRol().getNombre(),
                                      u.isActivo(), null);
        }
    }

    public record NuevoUsuario(
            @NotBlank(message = "El nombre es obligatorio.")
            @Size(max = 150, message = "El nombre no puede pasar de 150 caracteres.")
            String nombre,

            @NotBlank(message = "El correo es obligatorio.")
            @Email(message = "El correo no tiene un formato válido.")
            @Size(max = 255, message = "El correo no puede pasar de 255 caracteres.")
            String email,

            @NotBlank(message = "Elige el rol.")
            @Pattern(regexp = "administrador|cajero|almacenero",
                     message = "El rol debe ser administrador, cajero o almacenero.")
            String rol,

            @Size(max = 100, message = "El cargo no puede pasar de 100 caracteres.")
            String cargo,

            @NotBlank(message = "La contraseña inicial es obligatoria.")
            @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
            String clave) {
    }

    public record NuevaClave(
            @NotBlank(message = "Escribe la contraseña nueva.")
            @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
            String clave) {
    }
}
