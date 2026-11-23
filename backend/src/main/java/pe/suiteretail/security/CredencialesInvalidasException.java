package pe.suiteretail.security;

/** Credenciales incorrectas o cuenta bloqueada. Se traduce a HTTP 401. */
public class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}
