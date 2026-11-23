package pe.suiteretail.kardex;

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

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El kardex: el libro mayor de existencias.
 *
 * <p>Las pruebas se apoyan en Ajustes para generar movimientos, porque hoy
 * es el único módulo que mueve stock. Cuando lleguen Compras y Ventas, sus
 * movimientos deberán aparecer aquí sin tocar este módulo — y si no
 * aparecen, será que alguien escribió stock por fuera de InventarioService.
 */
@AutoConfigureMockMvc
class KardexApiTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    private String token;
    private int idProducto;

    @BeforeEach
    void preparar() throws Exception {
        token = Sesiones.tokenAdmin(mvc);

        String codigo = "KX" + System.nanoTime() % 1000000;
        String creado = mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"codigo":"%s","nombre":"Producto para kardex",
                                  "precioCompra":1.00,"precioVenta":2.00,
                                  "stockMinimo":0,"tipoAfectacionIgv":"10"}
                                 """.formatted(codigo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        idProducto = JsonPath.read(creado, "$.id");
    }

    /** Ver la nota de AjusteApiTest: si no, descuadra las pruebas del Dashboard. */
    @AfterEach
    void retirarElProducto() throws Exception {
        mvc.perform(delete("/api/productos/" + idProducto).header("Authorization", token));
    }

    private void ajustar(String tipo, String cantidad, String motivo) throws Exception {
        mvc.perform(post("/api/ajustes")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipo":"%s","productoId":%d,"cantidad":%s,"motivo":"%s"}
                                 """.formatted(tipo, idProducto, cantidad, motivo)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Un movimiento de ajuste aparece en el kardex con su origen")
    void elAjusteApareceEnElKardex() throws Exception {
        ajustar("ENTRADA", "15", "Carga inicial");

        mvc.perform(get("/api/kardex?productoId=" + idProducto)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].tipo").value("entrada"))
                .andExpect(jsonPath("$.content[0].origen").value("ajuste"))
                // La etiqueta la pone el servidor, no el frontend: así añadir
                // un origen nuevo es tocar el enum y nada más.
                .andExpect(jsonPath("$.content[0].origenNombre").value("Ajustes de inventario"))
                .andExpect(jsonPath("$.content[0].referencia").value("Carga inicial"))
                .andExpect(jsonPath("$.content[0].stockAnterior").value(0.0))
                .andExpect(jsonPath("$.content[0].stockNuevo").value(15.0))
                .andExpect(jsonPath("$.content[0].almacen").isNotEmpty())
                .andExpect(jsonPath("$.content[0].usuario").isNotEmpty());
    }

    @Test
    @DisplayName("El kardex muestra entradas y salidas en orden, lo último primero")
    void muestraElMovimientoMasRecientePrimero() throws Exception {
        ajustar("ENTRADA", "20", "Primero");
        ajustar("SALIDA", "5", "Después");

        mvc.perform(get("/api/kardex?productoId=" + idProducto)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].tipo").value("salida"))
                .andExpect(jsonPath("$.content[0].referencia").value("Después"))
                .andExpect(jsonPath("$.content[1].tipo").value("entrada"));
    }

    @Test
    @DisplayName("Filtra por origen")
    void filtraPorOrigen() throws Exception {
        ajustar("ENTRADA", "8", "Carga inicial");

        mvc.perform(get("/api/kardex?productoId=" + idProducto + "&origen=ajuste")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Todavía no hay ventas, así que el filtro debe dejar la lista vacía.
        mvc.perform(get("/api/kardex?productoId=" + idProducto + "&origen=venta")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Un origen que no existe se ignora en vez de romper la consulta")
    void unOrigenDesconocidoNoFiltra() throws Exception {
        ajustar("ENTRADA", "3", "Carga inicial");

        // El listado es una consulta: devolver un 400 porque alguien escribió
        // mal un parámetro en la URL no le sirve a nadie.
        mvc.perform(get("/api/kardex?productoId=" + idProducto + "&origen=inventado")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("El rango de fechas incluye el día final completo")
    void elRangoIncluyeElDiaFinal() throws Exception {
        ajustar("ENTRADA", "12", "Carga inicial");
        String hoy = LocalDate.now().toString();

        // La prueba que justifica el límite exclusivo del servicio: si
        // 'hasta' se tomara literal, un movimiento de esta misma tarde
        // quedaría fuera de un filtro que dice incluir hoy.
        mvc.perform(get("/api/kardex?productoId=" + idProducto
                        + "&desde=" + hoy + "&hasta=" + hoy)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("Un rango anterior deja fuera el movimiento de hoy")
    void unRangoAnteriorNoLoIncluye() throws Exception {
        ajustar("ENTRADA", "7", "Carga inicial");
        String ayer = LocalDate.now().minusDays(1).toString();

        mvc.perform(get("/api/kardex?productoId=" + idProducto
                        + "&desde=" + LocalDate.now().minusDays(7)
                        + "&hasta=" + ayer)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Los orígenes se sirven desde el servidor")
    void losOrigenesSeListan() throws Exception {
        mvc.perform(get("/api/kardex/origenes").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                // hasItem y no value(...): una expresión de filtro de JsonPath
                // devuelve una lista, así que compararla con una cadena nunca
                // sería cierto.
                .andExpect(jsonPath("$[*].valor", hasItem("ajuste")))
                .andExpect(jsonPath("$[*].etiqueta", hasItem("Ajustes de inventario")));
    }

    @Test
    @DisplayName("El cajero no tiene acceso al kardex")
    void elCajeroNoVeElKardex() throws Exception {
        // El kardex explica de dónde sale cada unidad. No es información de
        // caja, y el rol de cajero no lo tiene asignado.
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        mvc.perform(get("/api/kardex").header("Authorization", cajero))
                .andExpect(status().isForbidden());
    }
}
