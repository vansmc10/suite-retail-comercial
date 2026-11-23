package pe.suiteretail.permiso;

/**
 * Lo que un rol puede hacer sobre un módulo.
 *
 * <p>Son las cuatro columnas de {@code rol_permisos}. Se modelan como un
 * registro inmutable porque se cachean y se comparten entre peticiones.
 */
public record Permisos(boolean leer, boolean crear, boolean editar, boolean anular) {

    public static final Permisos NINGUNO = new Permisos(false, false, false, false);

    /** Todo permitido. Solo para el superadministrador del SaaS. */
    public static final Permisos TODO = new Permisos(true, true, true, true);

    public boolean permite(Accion accion) {
        return switch (accion) {
            case LEER   -> leer;
            case CREAR  -> crear;
            case EDITAR -> editar;
            case ANULAR -> anular;
        };
    }

    public enum Accion {
        LEER, CREAR, EDITAR, ANULAR;

        static Accion desde(String texto) {
            try {
                return Accion.valueOf(texto.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                // Un nombre de acción mal escrito en una anotación es un error
                // de programación. Falla al arrancar la petición, no en
                // silencio concediendo acceso.
                throw new IllegalArgumentException(
                        "Acción de permiso desconocida: '" + texto
                        + "'. Las válidas son leer, crear, editar y anular.");
            }
        }
    }
}
