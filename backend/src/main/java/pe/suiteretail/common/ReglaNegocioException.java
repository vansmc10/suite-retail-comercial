package pe.suiteretail.common;

/** Una regla de negocio impide completar la operación. */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
