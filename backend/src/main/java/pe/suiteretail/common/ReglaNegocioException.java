package pe.suiteretail.common;

/**
 * Una regla de negocio impide completar la operación: stock insuficiente,
 * suscripción vencida, comprobante ya anulado. Se traduce a HTTP 422.
 */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
