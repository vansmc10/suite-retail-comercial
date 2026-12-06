package pe.suiteretail.ajuste;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pe.suiteretail.PruebaIntegracion;
import pe.suiteretail.Sesiones;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ajustes de inventario, y con ellos el patrón de movimiento de stock del que dependerán Compras, Ventas y Devoluciones. */
@AutoConfigureMockMvc
class AjusteApiTest extends PruebaIntegracion {
    @Autowired private MockMvc mvc;

    private String token;
    private int idProducto;
    private String codigo;

    @BeforeEach
    void preparar() throws Exception {
        token = Sesiones.tokenAdmin(mvc);

        codigo = "AJ" + System.nanoTime() % 1000000;
        String creado = mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"codigo":"%s","nombre":"Producto para ajustes",
                                  "precioCompra":1.00,"precioVenta":2.00,
                                  "stockMinimo":0,"tipoAfectacionIgv":"10"}
                                 """.formatted(codigo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        idProducto = JsonPath.read(creado, "$.id");
    }

    /** Se da de baja el producto al terminar. */
    @AfterEach
    void retirarElProducto() throws Exception {
        mvc.perform(delete("/api/productos/" + idProducto).header("Authorization", token));
    }

    private String ajuste(String tipo, String cantidad, String motivo) {
        return """
               {"tipo":"%s","productoId":%d,"cantidad":%s,"motivo":"%s"}
               """.formatted(tipo, idProducto, cantidad, motivo);
    }

    @Test
    @DisplayName("Una entrada suma stock y deja su línea en el kardex")
    void entradaSumaStock() throws Exception {
        mvc.perform(post("/api/ajustes")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "25", "Mercadería encontrada")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stockAnterior").value(0.0))
                .andExpect(jsonPath("$.stockNuevo").value(25.0))
                .andExpect(jsonPath("$.diferencia").value(25.0))
                .andExpect(jsonPath("$.movimientoId").isNumber());

        mvc.perform(get("/api/ajustes?productoId=" + idProducto)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].tipo").value("entrada"))
                .andExpect(jsonPath("$.content[0].motivo").value("Mercadería encontrada"))
                .andExpect(jsonPath("$.content[0].stockAnterior").value(0.0))
                .andExpect(jsonPath("$.content[0].stockNuevo").value(25.0));
    }

    @Test
    @DisplayName("Una salida resta stock")
    void salidaRestaStock() throws Exception {
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "10", "Carga inicial")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("SALIDA", "4", "Merma por rotura")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stockNuevo").value(6.0))
                .andExpect(jsonPath("$.diferencia").value(-4.0));
    }

    @Test
    @DisplayName("Un conteo calcula la diferencia solo")
    void conteoCalculaLaDiferencia() throws Exception {
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "40", "Carga inicial")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("CONTEO", "37", "Conteo físico de setiembre")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stockAnterior").value(40.0))
                .andExpect(jsonPath("$.stockNuevo").value(37.0))
                .andExpect(jsonPath("$.diferencia").value(-3.0));
    }

    @Test
    @DisplayName("Un conteo que coincide no genera movimiento")
    void conteoQueCoincideNoMueveNada() throws Exception {
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "12", "Carga inicial")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("CONTEO", "12", "Conteo que cuadra")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("coincide")));
    }

    @Test
    @DisplayName("El stock no puede quedar en negativo")
    void noSePuedeDejarElStockEnNegativo() throws Exception {
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "5", "Carga inicial")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("SALIDA", "9", "Imposible")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("solo hay 5")));
    }

    @Test
    @DisplayName("El motivo es obligatorio")
    void motivoObligatorio() throws Exception {
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "5", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.motivo").exists());
    }

    @Test
    @DisplayName("Ajustar un producto que no existe devuelve 404")
    void productoInexistente() throws Exception {
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipo":"ENTRADA","productoId":999999,
                                  "cantidad":1,"motivo":"No existe"}
                                 """))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("El cajero no puede ajustar inventario")
    void elCajeroNoAjusta() throws Exception {
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        mvc.perform(post("/api/ajustes").header("Authorization", cajero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "1000", "Intento")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El ajuste se refleja en el listado de productos")
    void elStockLlegaAlListado() throws Exception {
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ajuste("ENTRADA", "33", "Carga inicial")))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/productos/" + idProducto).header("Authorization", token))
                .andExpect(status().isOk());

        mvc.perform(get("/api/productos?texto=" + codigo)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].stock").value(33.0));
    }
}
