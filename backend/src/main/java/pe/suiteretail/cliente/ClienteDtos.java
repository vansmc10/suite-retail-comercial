package pe.suiteretail.cliente;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Lo que entra y sale del módulo de Clientes. */
public final class ClienteDtos {

    private ClienteDtos() { }

    /** Una fila del listado. */
    public record Resumen(
            Long id,
            String tipoDocumento,
            String numeroDocumento,
            String nombre,
            String telefono,
            String email,
            BigDecimal creditoLimite,
            boolean activo) {

        static Resumen de(ClienteRepository.FilaCliente f) {
            return new Resumen(f.getId(), f.getTipoDocumento(), f.getNumeroDocumento(),
                               f.getNombre(), f.getTelefono(), f.getEmail(),
                               f.getCreditoLimite(), f.getActivo());
        }
    }

    /** La ficha completa, para el formulario. */
    public record Detalle(
            Long id,
            String tipoDocumento,
            String numeroDocumento,
            String nombre,
            String telefono,
            String email,
            String direccion,
            BigDecimal creditoLimite,
            boolean activo) {

        static Detalle de(Cliente c) {
            return new Detalle(c.getId(), c.getTipoDocumento(), c.getNumeroDocumento(),
                               c.getNombre(), c.getTelefono(), c.getEmail(),
                               c.getDireccion(), c.getCreditoLimite(), c.isActivo());
        }
    }

    /** Una opción del desplegable, para el futuro módulo de Ventas. */
    public record Opcion(Long id, String etiqueta, String numeroDocumento,
                         BigDecimal creditoLimite) {
    }

    /** Lo que llega al crear o editar. */
    public record Guardar(
            // Los valores coinciden con el CHECK de la tabla. Uno distinto
            // lo rechazaría la base con un mensaje que no dice gran cosa.
            @Pattern(regexp = "DNI|RUC|CE|PASAPORTE|OTRO",
                     message = "El tipo de documento debe ser DNI, RUC, CE, PASAPORTE u OTRO.")
            String tipoDocumento,

            @Size(max = 20, message = "El documento no puede pasar de 20 caracteres.")
            String numeroDocumento,

            @NotBlank(message = "El nombre es obligatorio.")
            @Size(max = 255, message = "El nombre no puede pasar de 255 caracteres.")
            String nombre,

            @Size(max = 30, message = "El teléfono no puede pasar de 30 caracteres.")
            String telefono,

            @Email(message = "El correo no tiene un formato válido.")
            @Size(max = 255, message = "El correo no puede pasar de 255 caracteres.")
            String email,

            @Size(max = 255, message = "La dirección no puede pasar de 255 caracteres.")
            String direccion,

            @DecimalMin(value = "0.00", message = "El límite de crédito no puede ser negativo.")
            @Digits(integer = 10, fraction = 2,
                    message = "El límite de crédito admite como mucho dos decimales.")
            BigDecimal creditoLimite,

            Boolean activo) {
    }
}
