package pe.suiteretail.tenant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

/** DataSource que aplica el contexto de tenant a cada conexión que entrega. */
public class TenantDataSource extends DelegatingDataSource {
    private static final Logger log = LoggerFactory.getLogger(TenantDataSource.class);

    public TenantDataSource(DataSource destino) {
        super(destino);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return preparar(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return preparar(super.getConnection(username, password));
    }

    private Connection preparar(Connection conexion) throws SQLException {
        if (!TenantContext.hayContexto()) {
            return conexion;
        }

        try {
            aplicarContexto(conexion);
        } catch (SQLException e) {
            conexion.close();
            throw e;
        }

        return envolver(conexion);
    }

    private void aplicarContexto(Connection conexion) throws SQLException {
        Long empresaId = TenantContext.empresaId();
        boolean superadmin = TenantContext.esSuperadmin();

        try (PreparedStatement ps = conexion.prepareStatement(
                "SELECT set_config('app.empresa_id', ?, false), set_config('app.superadmin', ?, false)")) {
            ps.setString(1, empresaId == null ? "" : empresaId.toString());
            ps.setString(2, superadmin ? "on" : "off");
            ps.execute();
        }
    }

    /** Envuelve la conexión para que al cerrarse limpie las variables de sesión antes de volver al pool. */
    private Connection envolver(Connection conexion) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                new ResetAlCerrar(conexion));
    }

    private record ResetAlCerrar(Connection destino) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method metodo, Object[] args) throws Throwable {
            if ("close".equals(metodo.getName())) {
                limpiarContexto();
                destino.close();
                return null;
            }
            if ("equals".equals(metodo.getName())) {
                return proxy == args[0];
            }
            if ("hashCode".equals(metodo.getName())) {
                return System.identityHashCode(proxy);
            }
            if ("unwrap".equals(metodo.getName()) && args != null && args.length == 1
                    && args[0] instanceof Class<?> tipo && tipo.isInstance(destino)) {
                return destino;
            }

            try {
                return metodo.invoke(destino, args);
            } catch (InvocationTargetException e) {
                throw e.getTargetException();
            }
        }

        private void limpiarContexto() {
            if (destino == null) {
                return;
            }
            try {
                if (destino.isClosed()) {
                    return;
                }
                try (Statement st = destino.createStatement()) {
                    st.execute("SELECT set_config('app.empresa_id', '', false), "
                             + "set_config('app.superadmin', 'off', false)");
                }
            } catch (SQLException e) {
                log.warn("No se pudo limpiar el contexto de tenant; se descarta la conexión", e);
                try {
                    destino.close();
                } catch (SQLException ignorado) {
                }
            }
        }
    }
}
