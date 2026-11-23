package pe.suiteretail.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import pe.suiteretail.PruebaIntegracion;
import pe.suiteretail.producto.ProductoRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * El aislamiento entre empresas, comprobado contra PostgreSQL.
 *
 * <p>Esta es la prueba que más importa de todo el proyecto. Si falla, da
 * igual lo bien que funcione el resto: una empresa estaría viendo los datos
 * de otra.
 *
 * <p>Se comprueba el comportamiento, no la existencia de las políticas.
 * Preguntarle a PostgreSQL si hay políticas creadas no prueba nada —  las
 * teníamos creadas y activas mientras no filtraban absolutamente nada, porque
 * la aplicación se conectaba como superusuario. Aquí se intenta ver y escribir
 * datos ajenos, y se verifica que no se puede.
 */
class AislamientoTenantTest extends PruebaIntegracion {

    private static final String RUC_RIVAL = "20987654321";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProductoRepository productos;

    private Long empresaPropia;
    private Long empresaRival;

    @BeforeEach
    void prepararDosEmpresas() {
        TenantContext.limpiar();
        TenantContext.fijarSuperadmin();

        empresaPropia = jdbc.queryForObject(
                "SELECT id FROM empresas WHERE ruc = '20512345678'", Long.class);

        // La segunda empresa se crea una sola vez y se reutiliza.
        jdbc.update("""
                INSERT INTO empresas (razon_social, nombre_comercial, ruc, rubro_id, plan_id, igv)
                SELECT 'Ferreteria Rival S.A.C.', 'Rival', ?, r.id, p.id, 18.00
                  FROM rubros r, planes p
                 WHERE r.slug = 'ferreteria' AND p.slug = 'profesional'
                   AND NOT EXISTS (SELECT 1 FROM empresas WHERE ruc = ?)
                """, RUC_RIVAL, RUC_RIVAL);

        empresaRival = jdbc.queryForObject(
                "SELECT id FROM empresas WHERE ruc = ?", Long.class, RUC_RIVAL);

        jdbc.update("""
                INSERT INTO productos (empresa_id, codigo, nombre, precio_venta)
                SELECT ?, 'SECRETO', 'Martillo de la competencia', 99.90
                 WHERE NOT EXISTS (
                   SELECT 1 FROM productos WHERE empresa_id = ? AND codigo = 'SECRETO')
                """, empresaRival, empresaRival);

        TenantContext.limpiar();
    }

    @AfterEach
    void soltarContexto() {
        TenantContext.limpiar();
    }

    @Test
    @DisplayName("Sin contexto de empresa no se ve ninguna fila")
    void sinContextoNoSeVeNada() {
        // Falla cerrado: ante la duda, cero filas. Lo contrario —  devolver
        // todo cuando falta el contexto— sería la peor fuga posible.
        assertThat(contarProductos()).isZero();
        assertThat(contarEmpresas()).isZero();
    }

    @Test
    @DisplayName("Cada empresa ve su catálogo y no el de la otra")
    void cadaEmpresaVeSoloLoSuyo() {
        TenantContext.fijarEmpresa(empresaPropia);
        long propios = contarProductos();
        assertThat(propios).isGreaterThan(1);
        assertThat(contarConCodigo("SECRETO")).isZero();
        assertThat(contarEmpresas()).isEqualTo(1);

        TenantContext.limpiar();
        TenantContext.fijarEmpresa(empresaRival);
        assertThat(contarProductos()).isEqualTo(1);
        assertThat(contarConCodigo("SECRETO")).isEqualTo(1);
    }

    @Test
    @DisplayName("Buscar por id un producto de otra empresa no devuelve nada")
    void porIdTampocoSeAlcanzaLoAjeno() {
        TenantContext.fijarSuperadmin();
        Long idAjeno = jdbc.queryForObject(
                "SELECT id FROM productos WHERE codigo = 'SECRETO'", Long.class);
        TenantContext.limpiar();

        TenantContext.fijarEmpresa(empresaPropia);

        // Pasa por el repositorio JPA, no por SQL suelto: es el camino que
        // usa el servicio, y el que acaba devolviendo un 404.
        assertThat(productos.findByIdAndEliminadoEnIsNull(idAjeno)).isEmpty();
    }

    @Test
    @DisplayName("No se puede insertar una fila declarándola de otra empresa")
    void noSePuedeEscribirEnOtraEmpresa() {
        TenantContext.fijarEmpresa(empresaPropia);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO productos (empresa_id, codigo, nombre) VALUES (?, 'ROBO', 'Infiltrado')",
                empresaRival))
                .isInstanceOf(DataAccessException.class)
                // El mensaje de la excepción de Spring solo lleva el SQL; el
                // motivo lo pone PostgreSQL en la causa raíz. Comprobarlo ahí
                // distingue "lo rechazó la política" de "falló por otra cosa",
                // que es justo lo que esta prueba tiene que afirmar.
                .rootCause()
                .hasMessageContaining("row-level security");
    }

    @Test
    @DisplayName("No se puede mover un producto propio a otra empresa")
    void noSePuedeRegalarUnProductoAOtraEmpresa() {
        TenantContext.fijarEmpresa(empresaPropia);

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE productos SET empresa_id = ? WHERE codigo = 'P001'", empresaRival))
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .hasMessageContaining("row-level security");
    }

    @Test
    @DisplayName("La vista de stock también filtra por empresa")
    void laVistaDeStockNoSeSaltaLasPoliticas() {
        // Una vista normal se ejecuta con los permisos de su dueño y se
        // convierte en un agujero. vw_stock_producto se declaró con
        // security_invoker para que aplique el RLS de quien consulta.
        TenantContext.fijarEmpresa(empresaPropia);
        long filasPropias = jdbc.queryForObject(
                "SELECT count(*) FROM vw_stock_producto", Long.class);

        TenantContext.limpiar();
        TenantContext.fijarEmpresa(empresaRival);
        long filasRival = jdbc.queryForObject(
                "SELECT count(*) FROM vw_stock_producto", Long.class);

        assertThat(filasPropias).isGreaterThan(1);
        assertThat(filasRival).isEqualTo(1);
    }

    @Test
    @DisplayName("El superadministrador del SaaS sí ve todas las empresas")
    void elSuperadminAtraviesaLasPoliticas() {
        TenantContext.fijarSuperadmin();
        assertThat(contarEmpresas()).isGreaterThanOrEqualTo(2);
    }

    private long contarProductos() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM productos WHERE deleted_at IS NULL", Long.class);
    }

    private long contarEmpresas() {
        return jdbc.queryForObject("SELECT count(*) FROM empresas", Long.class);
    }

    private long contarConCodigo(String codigo) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM productos WHERE codigo = ?", Long.class, codigo);
    }
}
