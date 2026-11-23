package pe.suiteretail;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Inicia sesión en las pruebas y devuelve la cabecera lista para usar.
 *
 * <p>Vive en su propia clase y no dentro de una clase de prueba porque lo
 * necesitan varias, y hacer pública una clase de prueba para que otra le
 * llame a un método es enredar quién depende de quién.
 *
 * <p>Se entra por el endpoint real en lugar de fabricar un token a mano: así
 * cada prueba que necesita sesión ejercita de paso el login completo —
 * BCrypt, las cuatro validaciones de cuenta y la emisión del JWT— y un fallo
 * ahí se nota en toda la suite, no en una sola prueba.
 */
public final class Sesiones {

    private Sesiones() { }

    /** Contraseña de todos los usuarios de demostración. */
    public static final String CLAVE_DEMO = "admin123";

    public static final String ADMIN = "admin@miminimarket.pe";
    public static final String CAJERO = "cajero@miminimarket.pe";
    public static final String SUPERADMIN = "superadmin@suiteretail.pe";

    public static String cuerpoLogin(String email, String clave) {
        return """
               {"email": "%s", "password": "%s"}
               """.formatted(email, clave);
    }

    /** Devuelve el valor de la cabecera Authorization, con su "Bearer ". */
    public static String tokenDe(MockMvc mvc, String email, String clave) throws Exception {
        String json = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin(email, clave)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return "Bearer " + JsonPath.<String>read(json, "$.token");
    }

    /** Atajo para el administrador de la empresa de demostración. */
    public static String tokenAdmin(MockMvc mvc) throws Exception {
        return tokenDe(mvc, ADMIN, CLAVE_DEMO);
    }
}
