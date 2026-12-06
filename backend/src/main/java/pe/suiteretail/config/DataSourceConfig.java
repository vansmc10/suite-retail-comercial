package pe.suiteretail.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import pe.suiteretail.tenant.TenantDataSource;

import javax.sql.DataSource;

/** Envuelve el pool de conexiones con {@link TenantDataSource}, de modo que toda consulta de la aplicación salga con el contexto de tenant aplicado. */
@Configuration
public class DataSourceConfig {
    /** Pool real contra PostgreSQL. */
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
