package pe.suiteretail.dashboard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import pe.suiteretail.PruebaIntegracion;
import pe.suiteretail.Sesiones;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La pantalla de inicio a través de su API. */
@AutoConfigureMockMvc
class DashboardApiTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    private String token;

    @BeforeEach
    void iniciarSesion() throws Exception {
        token = Sesiones.tokenAdmin(mvc);
    }

    @Test
    @DisplayName("El resumen trae las cifras del inventario")
    void resumenConCifras() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos", greaterThanOrEqualTo(15)))
                .andExpect(jsonPath("$.categorias", greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$.porReponer", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.valorCompra", greaterThan(0.0)))
                .andExpect(jsonPath("$.valorVenta", greaterThan(0.0)))
                .andExpect(jsonPath("$.margenPotencial", greaterThan(0.0)));
    }

    @Test
    @DisplayName("La lista de reposición ordena por urgencia relativa, no por stock")
    void reposicionOrdenadaPorUrgencia() throws Exception {
        // El azúcar (6 de 25, un 24 % del mínimo) aprieta más que las
        // galletas (40 de 40, justo en el mínimo), aunque su número sea
        // menor. Ordenar por stock absoluto daría el orden contrario.
        mvc.perform(get("/api/dashboard").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reposicion[0].codigo").value("P002"))
                .andExpect(jsonPath("$.reposicion[0].stock").value(6.0))
                .andExpect(jsonPath("$.reposicion[0].stockMinimo").value(25.0))
                .andExpect(jsonPath("$.reposicion[1].codigo").value("P009"));
    }

    @Test
    @DisplayName("El cajero también ve su inicio")
    void elCajeroTambienEntra() throws Exception {
        // Dashboard es el único módulo que todos los roles leen: si el
        // cajero no pudiera entrar, se encontraría una pantalla en blanco
        // nada más iniciar sesión.
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        mvc.perform(get("/api/dashboard").header("Authorization", cajero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos", greaterThanOrEqualTo(15)));
    }

    @Test
    @DisplayName("Sin token no hay resumen")
    void sinTokenNoHayResumen() throws Exception {
        mvc.perform(get("/api/dashboard"))
                .andExpect(status().isUnauthorized());
    }
}
