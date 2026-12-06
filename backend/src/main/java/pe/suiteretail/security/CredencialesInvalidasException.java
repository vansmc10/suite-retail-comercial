package pe.suiteretail.security;

/** Credenciales incorrectas o cuenta bloqueada. */
public class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}
