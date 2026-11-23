package pe.suiteretail.proveedor;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Lo que entra y sale del módulo de Proveedores. */
public final class ProveedorDtos {

    private ProveedorDtos() { }

    /** Una fila del listado. */
    public record Resumen(
            Long id,
            String tipoDocumento,
            String numeroDocumento,
            String razonSocial,
            String contacto,
            String telefono,
            String email,
            boolean activo) {

        static Resumen de(ProveedorRepository.FilaProveedor f) {
            return new Resumen(f.getId(), f.getTipoDocumento(), f.getNumeroDocumento(),
                               f.getRazonSocial(), f.getContacto(), f.getTelefono(),
                               f.getEmail(), f.getActivo());
        }
    }

    /** La ficha completa, para el formulario. */
    public record Detalle(
            Long id,
            String tipoDocumento,
            String numeroDocumento,
            String razonSocial,
            String contacto,
            String telefono,
            String email,
            String direccion,
            boolean activo) {

        static Detalle de(Proveedor p) {
            return new Detalle(p.getId(), p.getTipoDocumento(), p.getNumeroDocumento(),
                               p.getRazonSocial(), p.getContacto(), p.getTelefono(),
                               p.getEmail(), p.getDireccion(), p.isActivo());
        }
    }

    /** Una opción del desplegable de proveedores, para el futuro módulo de Compras. */
    public record Opcion(Long id, String etiqueta, String numeroDocumento) {
    }

    /** Lo que llega al crear o editar. */
    public record Guardar(
            // El tipo manda sobre la validación del número: ver
            // ProveedorService.comprobarDocumento.
            @Pattern(regexp = "RUC|DNI|CE|OTRO",
                     message = "El tipo de documento debe ser RUC, DNI, CE u OTRO.")
            String tipoDocumento,

            @Size(max = 20, message = "El documento no puede pasar de 20 caracteres.")
            String numeroDocumento,

            @NotBlank(message = "La razón social es obligatoria.")
            @Size(max = 255, message = "La razón social no puede pasar de 255 caracteres.")
            String razonSocial,

            @Size(max = 255, message = "El contacto no puede pasar de 255 caracteres.")
            String contacto,

            @Size(max = 30, message = "El teléfono no puede pasar de 30 caracteres.")
            String telefono,

            @Email(message = "El correo no tiene un formato válido.")
            @Size(max = 255, message = "El correo no puede pasar de 255 caracteres.")
            String email,

            @Size(max = 255, message = "La dirección no puede pasar de 255 caracteres.")
            String direccion,

            Boolean activo) {
    }
}
