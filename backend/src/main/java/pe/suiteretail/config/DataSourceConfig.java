package pe.suiteretail.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
// Spring Boot 4 movió esta clase desde org.springframework.boot.autoconfigure.jdbc
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import pe.suiteretail.tenant.TenantDataSource;

import javax.sql.DataSource;

/**
 * Envuelve el pool de conexiones con {@link TenantDataSource}, de modo que
 * toda consulta de la aplicación salga con el contexto de tenant aplicado.
 *
 * <p>Flyway no necesita trato especial: {@link TenantDataSource} deja pasar
 * la conexión intacta cuando no hay contexto de tenant, y al arrancar no hay
 * ninguna petición en curso.
 */
@Configuration
public class DataSourceConfig {

    /**
     * Pool real contra PostgreSQL. No lo use directamente la aplicación.
     *
     * <p>{@code DataSourceProperties} lo registra Spring Boot a partir de
     * {@code spring.datasource}; aquí solo se recibe. Declararlo otra vez
     * dejaría dos beans del mismo tipo y la aplicación no arrancaría.
     */
    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource poolReal(DataSourceProperties propiedades) {
        return propiedades.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    /** El DataSource que usan JPA y los repositorios. */
    @Bean
    @Primary
    public DataSource dataSource(@Qualifier("poolReal") HikariDataSource poolReal) {
        return new TenantDataSource(poolReal);
    }
}
