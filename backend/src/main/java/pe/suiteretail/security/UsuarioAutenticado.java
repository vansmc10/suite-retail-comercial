package pe.suiteretail.security;

import java.security.Principal;

/**
 * Identidad del usuario de la petición en curso.
 *
 * <p>Se obtiene en un controlador con {@code @AuthenticationPrincipal}.
 * No lleva la contraseña ni la entidad JPA: solo lo que viaja en el token.
 */
public record UsuarioAutenticado(
        Long id,
        String nombre,
        Long empresaId,
        String rol,
        Long rolId,
        boolean superadmin) implements Principal {

    @Override
    public String getName() {
        return nombre;
    }
}
