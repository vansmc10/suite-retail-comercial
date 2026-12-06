package pe.suiteretail.config;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Impide arrancar con el perfil {@code prod} usando claves de desarrollo.
 *
 * <p>Las claves de {@code application.yml} tienen valores por defecto para que
 * el proyecto se levante sin configurar nada en una máquina de desarrollo. En
 * producción esos valores son públicos (están en el repositorio), así que se
 * exige que lleguen por variable de entorno y que no coincidan con los de
 * desarrollo. Si algo falla, la aplicación se detiene al arrancar con un
 * mensaje que dice qué variable falta.
 */
@Component
@Profile("prod")
public class ComprobacionProduccion {

    /** Propiedad, variable de entorno que la alimenta y valor de desarrollo prohibido. */
    private static final Map<String, String[]> CLAVES = new LinkedHashMap<>();

    static {
        CLAVES.put("app.jwt.secreto",
                new String[] {"JWT_SECRETO", "cambiar-este-secreto-de-desarrollo-32+"});
        CLAVES.put("spring.datasource.password",
                new String[] {"DB_CLAVE", "app_dev"});
        CLAVES.put("spring.flyway.password",
                new String[] {"DB_MIGRACION_CLAVE", "retail_dev"});
    }

    public ComprobacionProduccion(Environment entorno) {
        List<String> problemas = new ArrayList<>();

        CLAVES.forEach((propiedad, datos) -> {
            String variable = datos[0];
            String valorDeDesarrollo = datos[1];

            String valor;
            try {
                valor = entorno.getProperty(propiedad);
            } catch (IllegalArgumentException e) {
                // El marcador ${VARIABLE} no se pudo resolver: la variable no existe.
                valor = null;
            }

            if (valor == null || valor.isBlank()) {
                problemas.add(variable + " no está definida");
            } else if (valor.equals(valorDeDesarrollo)) {
                problemas.add(variable + " conserva el valor de desarrollo");
            }
        });

        if (!problemas.isEmpty()) {
            throw new IllegalStateException(
                    "Configuración insegura para el perfil prod: " + String.join("; ", problemas) + ".");
        }
    }
}
