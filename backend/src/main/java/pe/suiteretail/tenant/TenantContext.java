package pe.suiteretail.tenant;

/** Empresa (tenant) a la que pertenece la petición en curso. */
public final class TenantContext {
    private record Contexto(Long empresaId, boolean superadmin) { }

    private static final ThreadLocal<Contexto> ACTUAL = new ThreadLocal<>();

    private TenantContext() { }

    /** Fija la empresa de la petición en curso. */
    public static void fijarEmpresa(Long empresaId) {
        ACTUAL.set(new Contexto(empresaId, false));
    }

    /** Marca la petición como superadministrador. */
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

    /** Limpia el contexto. */
    public static void limpiar() {
        ACTUAL.remove();
    }
}
