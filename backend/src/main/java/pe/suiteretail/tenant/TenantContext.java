package pe.suiteretail.tenant;

/**
 * Empresa (tenant) a la que pertenece la petición en curso.
 *
 * <p>Lo fija {@code JwtAuthenticationFilter} al validar el token y lo lee
 * {@link TenantDataSource} para configurar la conexión antes de que llegue
 * al repositorio. Se guarda en un {@link ThreadLocal} porque el modelo de
 * ejecución es un hilo por petición.
 *
 * <p><b>Importante:</b> siempre limpiar en un bloque {@code finally}. Si no
 * se limpia, el hilo vuelve al pool del servidor con el tenant de la petición
 * anterior y la siguiente petición podría leer datos de otra empresa.
 */
public final class TenantContext {

    private record Contexto(Long empresaId, boolean superadmin) { }

    private static final ThreadLocal<Contexto> ACTUAL = new ThreadLocal<>();

    private TenantContext() { }

    /** Fija la empresa de la petición en curso. */
    public static void fijarEmpresa(Long empresaId) {
        ACTUAL.set(new Contexto(empresaId, false));
    }

    /**
     * Marca la petición como superadministrador: ve todas las empresas.
     * Reservado para el panel SaaS.
     */
    public static void fijarSuperadmin() {
        ACTUAL.set(new Contexto(null, true));
    }

    /** Empresa actual, o {@code null} si no hay (petición anónima o superadmin). */
    public static Long empresaId() {
        Contexto c = ACTUAL.get();
        return c == null ? null : c.empresaId();
    }

    public static boolean esSuperadmin() {
        Contexto c = ACTUAL.get();
        return c != null && c.superadmin();
    }

    public static boolean hayContexto() {
        return ACTUAL.get() != null;
    }

    /** Limpia el contexto. Llamar siempre en {@code finally}. */
    public static void limpiar() {
        ACTUAL.remove();
    }
}
