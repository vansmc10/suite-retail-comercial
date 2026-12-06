package pe.suiteretail.permiso;

/** Lo que un rol puede hacer sobre un módulo. */
public record Permisos(boolean leer, boolean crear, boolean editar, boolean anular) {
    public static final Permisos NINGUNO = new Permisos(false, false, false, false);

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
                throw new IllegalArgumentException(
                        "Acción de permiso desconocida: '" + texto
                        + "'. Las válidas son leer, crear, editar y anular.");
            }
        }
    }
}
