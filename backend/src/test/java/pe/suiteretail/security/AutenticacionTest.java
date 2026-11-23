package pe.suiteretail.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import pe.suiteretail.PruebaIntegracion;
import pe.suiteretail.Sesiones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Autenticación y autorización, de punta a punta.
 *
 * <p>Las peticiones pasan por la cadena completa —  filtro JWT, contexto de
 * empresa, políticas RLS— así que cubren el camino real y no una versión
 * simplificada de él.
 */
@AutoConfigureMockMvc
class AutenticacionTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    @Test
    @DisplayName("Login correcto devuelve token y el perfil con su empresa")
    void loginCorrecto() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Sesiones.cuerpoLogin("admin@miminimarket.pe", "admin123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.usuario.rol").value("administrador"))
                .andExpect(jsonPath("$.usuario.empresa.moneda").value("PEN"));
    }

    @Test
    @DisplayName("El login funciona aunque la RLS esté activa")
    void elLoginLeeAlUsuarioSinContextoDeEmpresa() throws Exception {
        // Parece lo mismo que la prueba anterior y no lo es: esta deja
        // constancia de por qué existe app_usuario_para_login. El login
        // busca por correo ANTES de saber de qué empresa es el usuario, y
        // sin esa función las políticas devolverían cero filas.
        String token = Sesiones.tokenDe(mvc, "admin@miminimarket.pe", "admin123");
        assertThat(token).startsWith("Bearer ");
    }

    @Test
    @DisplayName("Contraseña incorrecta devuelve 401")
    void contrasenaIncorrecta() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Sesiones.cuerpoLogin("admin@miminimarket.pe", "esta-no-es")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un correo que no existe devuelve 401, no 404")
    void correoInexistente() throws Exception {
        // Mismo código y mismo mensaje que una contraseña mala: responder
        // distinto permitiría averiguar qué correos están registrados.
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Sesiones.cuerpoLogin("nadie@ningunsitio.pe", "admin123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Sin token no se accede a los módulos")
    void sinTokenNoSePasa() throws Exception {
        mvc.perform(get("/api/productos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un token manipulado se rechaza")
    void tokenManipulado() throws Exception {
        String token = Sesiones.tokenDe(mvc, "admin@miminimarket.pe", "admin123");
        String roto = token.substring(0, token.length() - 4) + "xxxx";

        mvc.perform(get("/api/productos").header("Authorization", roto))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("El contexto del token llega hasta PostgreSQL")
    void elContextoLlegaALaBase() throws Exception {
        String token = Sesiones.tokenDe(mvc, "admin@miminimarket.pe", "admin123");

        mvc.perform(get("/api/diagnostico/tenant").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empresaEnContexto").value("1"))
                .andExpect(jsonPath("$.empresaEnBaseDeDatos").value("1"))
                // Si la aplicación se conectara como superusuario, las
                // políticas no se aplicarían y esta suite entera mentiría.
                .andExpect(jsonPath("$.usuarioBaseDeDatos").value("app_retail"));
    }

    @Test
    @DisplayName("El cajero no puede entrar al módulo de productos")
    void elCajeroNoLlegaAProductos() throws Exception {
        String token = Sesiones.tokenDe(mvc, "cajero@miminimarket.pe", "admin123");

        mvc.perform(get("/api/productos").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El menú del cajero no incluye Productos")
    void elMenuDelCajeroEsMasCorto() throws Exception {
        String token = Sesiones.tokenDe(mvc, "cajero@miminimarket.pe", "admin123");

        String json = mvc.perform(get("/api/me/menu").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(json).contains("pos").doesNotContain("\"productos\"");
    }
}
