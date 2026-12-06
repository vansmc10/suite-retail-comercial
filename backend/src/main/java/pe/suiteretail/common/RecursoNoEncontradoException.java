package pe.suiteretail.common;

/** El recurso no existe o no pertenece a la empresa. */
public class RecursoNoEncontradoException extends RuntimeException {
    public RecursoNoEncontradoException(String recurso, Object id) {
        super(recurso + " no encontrado: " + id);
    }
}
