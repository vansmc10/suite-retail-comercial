package pe.suiteretail;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.nio.file.Path;

/** Base de las pruebas de integración. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "logging.level.org.hibernate.SQL=WARN",
                "logging.level.pe.suiteretail=INFO",
                "app.jwt.secreto=secreto-de-pruebas-con-mas-de-32-caracteres",
        })
public abstract class PruebaIntegracion {
    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("retail")
                    .withUsername("retail")
                    .withPassword("retail_dev")
                    .withCopyFileToContainer(
                            scriptDelRolDeAplicacion(),
                            "/docker-entrypoint-initdb.d/01-rol-aplicacion.sql");

    static {
        POSTGRES.start();
    }

    /** El script que crea {@code app_retail}, tomado del módulo. */
    private static MountableFile scriptDelRolDeAplicacion() {
        Path ruta = Path.of("initdb", "01-rol-aplicacion.sql");
        if (!Files.exists(ruta)) {
            throw new IllegalStateException(
                    "No se encontró " + ruta.toAbsolutePath() + ". Las pruebas de "
                    + "integración se ejecutan desde el directorio del módulo (backend/).");
        }
        return MountableFile.forHostPath(ruta);
    }

    @DynamicPropertySource
    static void configurarOrigenDeDatos(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", () -> "app_retail");
        registro.add("spring.datasource.password", () -> "app_dev");

        registro.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registro.add("spring.flyway.user", POSTGRES::getUsername);
        registro.add("spring.flyway.password", POSTGRES::getPassword);
    }
}
