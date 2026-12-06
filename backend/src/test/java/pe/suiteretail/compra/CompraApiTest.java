package pe.suiteretail.compra;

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

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Compras: el primer documento con cabecera y detalle.
 *
 * <p>Lo que de verdad se prueba aquí no es que se guarden filas, sino que la
 * compra y el stock se muevan juntos: si una compra se registrara sin tocar
 * el almacén, o al revés, el kardex dejaría de explicar el stock actual.
 */
@AutoConfigureMockMvc
class CompraApiTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    private String token;
    private final List<Integer> creados = new ArrayList<>();

    @BeforeEach
    void preparar() throws Exception {
        token = Sesiones.tokenAdmin(mvc);
        creados.clear();
    }

    /** Ver la nota de AjusteApiTest: si no, descuadran las pruebas del Dashboard. */
    @AfterEach
    void retirarProductos() throws Exception {
        for (int id : creados) {
            mvc.perform(delete("/api/productos/" + id).header("Authorization", token));
        }
    }

    private int producto(String afectacion) throws Exception {
        String codigo = "CP" + System.nanoTime() % 10000000L;
        String creado = mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"codigo":"%s","nombre":"Producto de compra %s",
                                  "precioCompra":4.00,"precioVenta":9.00,
                                  "stockMinimo":0,"tipoAfectacionIgv":"%s"}
                                 """.formatted(codigo, codigo, afectacion)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(creado, "$.id");
        creados.add(id);
        return id;
    }

    private String conUnaLinea(int productoId, String cantidad, String costo,
                               String extra) {
        return """
               {%s"lineas":[{"productoId":%d,"cantidad":%s,"costoUnitario":%s}]}
               """.formatted(extra, productoId, cantidad, costo);
    }

    @Test
    @DisplayName("Una compra suma stock y deja su línea de kardex")
    void laCompraSumaStock() throws Exception {
        int id = producto("10");

        String creada = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "10", "5.00", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineas").value(1))
                .andExpect(jsonPath("$.referencia").value(containsString("C001-")))
                .andReturn().getResponse().getContentAsString();

        String referencia = JsonPath.read(creada, "$.referencia");

        // El stock de verdad: el que ve el listado de productos, que sale de
        // la vista que suma almacen_producto.
        mvc.perform(get("/api/productos/" + id).header("Authorization", token))
                .andExpect(status().isOk());

        mvc.perform(get("/api/kardex?productoId=" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].origen").value("compra"))
                .andExpect(jsonPath("$.content[0].tipo").value("entrada"))
                .andExpect(jsonPath("$.content[0].cantidad").value(10.0))
                .andExpect(jsonPath("$.content[0].referencia").value(referencia))
                .andExpect(jsonPath("$.content[0].stockNuevo").value(10.0));
    }

    @Test
    @DisplayName("El IGV se calcula solo sobre lo gravado")
    void elIgvSoloGravaLoGravado() throws Exception {
        int gravado = producto("10");

        // 10 × 5.00 = 50.00 de base, 18% = 9.00, total 59.00
        String creada = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(gravado, "10", "5.00", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(59.00))
                .andReturn().getResponse().getContentAsString();

        int idCompra = JsonPath.read(creada, "$.id");
        mvc.perform(get("/api/compras/" + idCompra).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(50.00))
                .andExpect(jsonPath("$.igv").value(9.00));
    }

    @Test
    @DisplayName("Un producto exonerado no paga IGV")
    void elExoneradoNoPagaIgv() throws Exception {
        int exonerado = producto("20");

        String creada = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(exonerado, "10", "5.00", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(50.00))
                .andReturn().getResponse().getContentAsString();

        int idCompra = JsonPath.read(creada, "$.id");
        mvc.perform(get("/api/compras/" + idCompra).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.igv").value(0));
    }

    @Test
    @DisplayName("Una diferencia de redondeo en el total se acepta y ajusta el IGV")
    void elRedondeoDelDocumentoSeAcepta() throws Exception {
        int id = producto("10");

        // Calculado 59.00; la factura dice 59.01 por redondeo del proveedor.
        mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "10", "5.00", "\"totalDocumento\":59.01,")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(59.01));
    }

    @Test
    @DisplayName("Una diferencia grande en el total se rechaza")
    void unTotalQueNoCuadraSeRechaza() throws Exception {
        int id = producto("10");

        // 120 frente a 59 no es un redondeo: es un error de captura o un
        // documento que no corresponde a este detalle.
        mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "10", "5.00", "\"totalDocumento\":120.00,")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("no cuadra")));
    }

    @Test
    @DisplayName("El precio de compra solo cambia si se marca la casilla")
    void elPrecioSoloCambiaSiSePide() throws Exception {
        int id = producto("10");

        // Sin marcar: el catálogo no se toca.
        mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "1", "8.50", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.preciosActualizados").value(0));

        mvc.perform(get("/api/productos/" + id).header("Authorization", token))
                .andExpect(jsonPath("$.precioCompra").value(4.00));

        // Marcando la casilla: ahora sí.
        mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"lineas":[{"productoId":%d,"cantidad":1,
                                  "costoUnitario":8.50,"actualizarPrecio":true}]}
                                 """.formatted(id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.preciosActualizados").value(1));

        mvc.perform(get("/api/productos/" + id).header("Authorization", token))
                .andExpect(jsonPath("$.precioCompra").value(8.50));
    }

    @Test
    @DisplayName("El correlativo avanza de una compra a la siguiente")
    void elCorrelativoAvanza() throws Exception {
        int id = producto("10");

        String primera = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "1", "1.00", "")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String segunda = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "1", "1.00", "")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        long n1 = Long.parseLong(((String) JsonPath.read(primera, "$.referencia")).split("-")[1]);
        long n2 = Long.parseLong(((String) JsonPath.read(segunda, "$.referencia")).split("-")[1]);

        org.junit.jupiter.api.Assertions.assertEquals(n1 + 1, n2,
                "El correlativo debe avanzar de uno en uno");
    }

    @Test
    @DisplayName("Anular una compra devuelve el stock que había entrado")
    void anularDevuelveElStock() throws Exception {
        int id = producto("10");

        String creada = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "12", "3.00", "")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idCompra = JsonPath.read(creada, "$.id");

        mvc.perform(post("/api/compras/" + idCompra + "/anular")
                        .header("Authorization", token))
                .andExpect(status().isNoContent());

        // El movimiento de vuelta queda escrito, no se borra el de ida: el
        // kardex es un libro mayor y un asiento no se corrige borrándolo.
        mvc.perform(get("/api/kardex?productoId=" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].origen").value("anulacion"))
                .andExpect(jsonPath("$.content[0].tipo").value("salida"))
                .andExpect(jsonPath("$.content[0].stockNuevo").value(0));

        mvc.perform(get("/api/compras/" + idCompra).header("Authorization", token))
                .andExpect(jsonPath("$.estado").value("anulada"));
    }

    @Test
    @DisplayName("No se anula dos veces la misma compra")
    void noSeAnulaDosVeces() throws Exception {
        int id = producto("10");
        String creada = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "3", "2.00", "")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idCompra = JsonPath.read(creada, "$.id");

        mvc.perform(post("/api/compras/" + idCompra + "/anular").header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/compras/" + idCompra + "/anular").header("Authorization", token))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("ya estaba anulada")));
    }

    @Test
    @DisplayName("No se anula una compra cuya mercadería ya salió")
    void noSeAnulaSiLaMercaderiaYaSalio() throws Exception {
        int id = producto("10");

        String creada = mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "5", "2.00", "")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idCompra = JsonPath.read(creada, "$.id");

        // Sale toda la mercadería por un ajuste: ya no hay qué devolver.
        mvc.perform(post("/api/ajustes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipo":"SALIDA","productoId":%d,"cantidad":5,
                                  "motivo":"Merma total"}
                                 """.formatted(id)))
                .andExpect(status().isCreated());

        // Debe fallar y además decir de qué producto se trata, que es lo que
        // hay que ir a mirar.
        mvc.perform(post("/api/compras/" + idCompra + "/anular").header("Authorization", token))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("No se puede anular")))
                .andExpect(jsonPath("$.detail", containsString("Producto de compra")));
    }

    @Test
    @DisplayName("Una compra sin líneas no se registra")
    void sinLineasNoHayCompra() throws Exception {
        mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.lineas").exists());
    }

    @Test
    @DisplayName("Una línea con un producto inexistente devuelve 404")
    void productoInexistente() throws Exception {
        mvc.perform(post("/api/compras").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"lineas":[{"productoId":999999,"cantidad":1,
                                  "costoUnitario":1.00}]}
                                 """))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("El cajero no registra compras")
    void elCajeroNoRegistraCompras() throws Exception {
        int id = producto("10");
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        mvc.perform(post("/api/compras").header("Authorization", cajero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conUnaLinea(id, "1", "1.00", "")))
                .andExpect(status().isForbidden());
    }
}
