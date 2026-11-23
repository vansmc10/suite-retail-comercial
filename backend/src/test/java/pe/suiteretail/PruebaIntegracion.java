package pe.suiteretail;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Base de las pruebas de integración: un PostgreSQL de verdad, con el mismo
 * esquema y los mismos privilegios que en producción.
 *
 * <p><b>Por qué no basta una base en memoria.</b> Todo el aislamiento entre
 * empresas de este sistema vive en políticas RLS de PostgreSQL. H2 no las
 * tiene, así que unas pruebas sobre H2 pasarían en verde mientras el
 * aislamiento real no existe — que es exactamente el fallo que tuvimos.
 *
 * <p><b>Por qué la aplicación se conecta como {@code app_retail}.</b> Un
 * superusuario de PostgreSQL ignora las políticas RLS, siempre. Si las
 * pruebas se conectaran con el usuario dueño del contenedor, pasarían en
 * verde aunque las políticas estuvieran mal escritas o ni existieran. Por eso
 * el contenedor crea el rol restringido con el mismo script que usa
 * docker-compose, y la aplicación se conecta con él.
 *
 * <p>Flyway sí usa el usuario dueño, porque necesita crear objetos. Esa misma
 * separación —  migrador privilegiado, aplicación restringida— es la de
 * producción.
 *
 * <p>El contenedor se arranca una sola vez para toda la suite y no se para:
 * Ryuk, el recolector de Testcontainers, lo retira al terminar. Levantar uno
 * por clase multiplicaría los segundos sin ganar aislamiento, porque cada
 * prueba ya se encarga de dejar la base como la encontró.
 */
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
                    // Este usuario es el dueño del esquema y el que usa Flyway.
                    .withUsername("retail")
                    .withPassword("retail_dev")
                    // El mismo script que docker-compose: crea app_retail sin
                    // superusuario y sin BYPASSRLS. Se toma del directorio del
                    // módulo, no de una copia en test/resources, para que no
                    // puedan divergir.
                    .withCopyFileToContainer(
                            scriptDelRolDeAplicacion(),
                            "/docker-entrypoint-initdb.d/01-rol-aplicacion.sql");

    static {
        POSTGRES.start();
    }

    /**
     * El script que crea {@code app_retail}, tomado del módulo.
     *
     * <p>La ruta es relativa al directorio del módulo, que es desde donde
     * Maven ejecuta las pruebas. Si alguien las lanza desde otro sitio, el
     * contenedor fallaría con un error que no dice nada; de ahí la
     * comprobación explícita.
     */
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
