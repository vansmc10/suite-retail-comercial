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

/** Autenticación y autorización, de punta a punta. */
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
