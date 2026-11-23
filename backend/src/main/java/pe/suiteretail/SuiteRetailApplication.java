package pe.suiteretail;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// @EnableJpaAuditing vive en pe.suiteretail.config.AuditoriaConfig, porque allí
// se declara el proveedor de fecha que devuelve OffsetDateTime.
@SpringBootApplication
@ConfigurationPropertiesScan
public class SuiteRetailApplication {

    public static void main(String[] args) {
        SpringApplication.run(SuiteRetailApplication.class, args);
    }
}
