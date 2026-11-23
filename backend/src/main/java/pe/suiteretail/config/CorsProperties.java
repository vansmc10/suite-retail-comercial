package pe.suiteretail.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Orígenes permitidos para el frontend Angular (app.cors.origenes). */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> origenes) {

    public CorsProperties {
        if (origenes == null || origenes.isEmpty()) {
            origenes = List.of("http://localhost:4200");
        }
    }
}
