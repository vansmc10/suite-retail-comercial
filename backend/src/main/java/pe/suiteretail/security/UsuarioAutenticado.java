package pe.suiteretail.security;

import java.security.Principal;

/** Identidad del usuario de la petición en curso. */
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
