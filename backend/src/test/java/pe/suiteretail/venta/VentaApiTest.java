package pe.suiteretail.venta;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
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
 * Ventas.
 *
 * <p>Tres cosas se prueban aquí que no son «guardar filas»: que el IGV se
 * extraiga de dentro del precio y no se sume encima, que un doble clic no
 * cobre dos veces, y que quien cobra no pueda deshacer el cobro.
 */
@AutoConfigureMockMvc
class VentaApiTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    private String token;
    private final List<Integer> productos = new ArrayList<>();

    @BeforeEach
    void preparar() throws Exception {
        token = Sesiones.tokenAdmin(mvc);
        productos.clear();
    }

    @AfterEach
    void retirarProductos() throws Exception {
        for (int id : productos) {
            mvc.perform(delete("/api/productos/" + id).header("Authorization", token));
        }
    }

    /** Un producto con stock, listo para venderse. */
    private int producto(String afectacion, String precioVenta, int stock) throws Exception {
        String codigo = "VT" + System.nanoTime() % 10000000L;
        String creado = mvc.perform(post("/api/productos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"codigo":"%s","nombre":"Producto de venta %s",
                                  "precioCompra":5.00,"precioVenta":%s,
                                  "stockMinimo":0,"tipoAfectacionIgv":"%s"}
                                 """.formatted(codigo, codigo, precioVenta, afectacion)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(creado, "$.id");
        productos.add(id);

        if (stock > 0) {
            mvc.perform(post("/api/ajustes").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                     {"tipo":"ENTRADA","productoId":%d,"cantidad":%d,
                                      "motivo":"Carga para pruebas"}
                                     """.formatted(id, stock)))
                    .andExpect(status().isCreated());
        }
        return id;
    }

    private String venta(int productoId, String cantidad, String extra) {
        return """
               {%s"lineas":[{"productoId":%d,"cantidad":%s}]}
               """.formatted(extra, productoId, cantidad);
    }

    @Test
    @DisplayName("Una venta resta stock y deja su línea de kardex")
    void laVentaRestaStock() throws Exception {
        int id = producto("10", "9.00", 20);

        String creada = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "3", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.referencia").value(containsString("T001-")))
                .andReturn().getResponse().getContentAsString();

        String referencia = JsonPath.read(creada, "$.referencia");

        mvc.perform(get("/api/kardex?productoId=" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].origen").value("venta"))
                .andExpect(jsonPath("$.content[0].tipo").value("salida"))
                .andExpect(jsonPath("$.content[0].cantidad").value(3.0))
                .andExpect(jsonPath("$.content[0].referencia").value(referencia))
                .andExpect(jsonPath("$.content[0].stockNuevo").value(17.0));
    }

    @Test
    @DisplayName("El precio del catálogo incluye el IGV: se extrae, no se suma")
    void elPrecioIncluyeElIgv() throws Exception {
        int id = producto("10", "9.00", 10);

        // Lo que dice la etiqueta es lo que paga el cliente: 9.00, no 10.62.
        String creada = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(9.00))
                .andReturn().getResponse().getContentAsString();

        int idVenta = JsonPath.read(creada, "$.id");
        mvc.perform(get("/api/ventas/" + idVenta).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(7.63))
                .andExpect(jsonPath("$.igv").value(1.37));
    }

    @Test
    @DisplayName("Un producto exonerado no lleva IGV")
    void elExoneradoNoLlevaIgv() throws Exception {
        int id = producto("20", "9.00", 10);

        String creada = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(9.00))
                .andReturn().getResponse().getContentAsString();

        int idVenta = JsonPath.read(creada, "$.id");
        mvc.perform(get("/api/ventas/" + idVenta).header("Authorization", token))
                .andExpect(jsonPath("$.igv").value(0))
                .andExpect(jsonPath("$.subtotal").value(9.00));
    }

    @Test
    @DisplayName("El descuento rebaja el importe y queda registrado")
    void elDescuentoQuedaRegistrado() throws Exception {
        int id = producto("10", "9.00", 10);

        String creada = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"lineas":[{"productoId":%d,"cantidad":1,"descuento":1.00}]}
                                 """.formatted(id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(8.00))
                .andReturn().getResponse().getContentAsString();

        // El precio sigue siendo el del catálogo: la rebaja va aparte y se
        // puede medir. Un precio editado no dejaría rastro de cuánto se bajó.
        int idVenta = JsonPath.read(creada, "$.id");
        mvc.perform(get("/api/ventas/" + idVenta).header("Authorization", token))
                .andExpect(jsonPath("$.descuento").value(1.00))
                .andExpect(jsonPath("$.lineas[0].precioUnitario").value(9.0))
                .andExpect(jsonPath("$.lineas[0].descuento").value(1.00))
                .andExpect(jsonPath("$.lineas[0].subtotal").value(8.00));
    }

    @Test
    @DisplayName("Un descuento mayor que el importe se rechaza")
    void elDescuentoNoPuedeSuperarElImporte() throws Exception {
        int id = producto("10", "9.00", 10);

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"lineas":[{"productoId":%d,"cantidad":1,"descuento":20.00}]}
                                 """.formatted(id)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("mayor que su importe")));
    }

    @Test
    @DisplayName("Cada tipo de comprobante tiene su propia serie")
    void cadaTipoTieneSuSerie() throws Exception {
        int id = producto("10", "9.00", 10);

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1", "\"tipoComprobante\":\"ticket\",")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.referencia").value(containsString("T001-")));

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1", "\"tipoComprobante\":\"boleta\",")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.referencia").value(containsString("B001-")));
    }

    @Test
    @DisplayName("Una factura exige un cliente con RUC")
    void laFacturaExigeRuc() throws Exception {
        int id = producto("10", "9.00", 10);

        // Sin cliente.
        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1", "\"tipoComprobante\":\"factura\",")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("RUC")));

        // Con cliente, pero con DNI.
        String conDni = mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipoDocumento":"DNI","numeroDocumento":"%s",
                                  "nombre":"Persona natural"}
                                 """.formatted(
                                     String.format("%08d", System.nanoTime() % 100000000L))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idDni = JsonPath.read(conDni, "$.id");

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1",
                                "\"tipoComprobante\":\"factura\",\"clienteId\":" + idDni + ",")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("no tiene RUC")));
    }

    @Test
    @DisplayName("Una factura a un cliente con RUC guarda sus datos en el comprobante")
    void laFacturaGuardaLosDatosDelCliente() throws Exception {
        int id = producto("10", "9.00", 10);
        String ruc = "20" + String.format("%09d", System.nanoTime() % 1000000000L);

        String cliente = mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipoDocumento":"RUC","numeroDocumento":"%s",
                                  "nombre":"Bodega Santa Rosa S.A.C."}
                                 """.formatted(ruc)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idCliente = JsonPath.read(cliente, "$.id");

        String creada = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "2",
                                "\"tipoComprobante\":\"factura\",\"clienteId\":" + idCliente + ",")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Copiados en la venta, no leídos del cliente al consultarla: un
        // comprobante emitido no puede cambiar si el cliente se renombra.
        int idVenta = JsonPath.read(creada, "$.id");
        mvc.perform(get("/api/ventas/" + idVenta).header("Authorization", token))
                .andExpect(jsonPath("$.clienteNombre").value("Bodega Santa Rosa S.A.C."))
                .andExpect(jsonPath("$.clienteDocumento").value(ruc))
                .andExpect(jsonPath("$.clienteTipoDoc").value("RUC"));
    }

    @Test
    @DisplayName("La misma clave no cobra dos veces")
    void laMismaClaveNoCobraDosVeces() throws Exception {
        int id = producto("10", "9.00", 10);
        String clave = "prueba-" + System.nanoTime();
        String cuerpo = venta(id, "2", "\"claveIdempotencia\":\"" + clave + "\",");

        String primera = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repetida").value(false))
                .andReturn().getResponse().getContentAsString();

        // El doble clic: se devuelve la misma venta, sin cobrar ni descontar
        // stock otra vez.
        // La referencia se saca a una variable con tipo: JsonPath.read declara
        // <T> T read(...), así que pasarla directa a value(...) hace que Java
        // deduzca T = Matcher para encajar con la otra sobrecarga, y revienta
        // en ejecución con un ClassCastException.
        String referencia = JsonPath.read(primera, "$.referencia");

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repetida").value(true))
                .andExpect(jsonPath("$.referencia").value(referencia));

        // Un solo movimiento de kardex, no dos.
        mvc.perform(get("/api/kardex?productoId=" + id + "&origen=venta")
                        .header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("Dos ventas sin clave no chocan entre sí")
    void dosVentasSinClaveNoChocan() throws Exception {
        int id = producto("10", "9.00", 10);

        // La restricción del esquema es UNIQUE NULLS NOT DISTINCT: si el
        // servicio dejara la clave nula, la segunda venta de la empresa
        // fallaría. Por eso siempre genera una.
        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(venta(id, "1", "")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(venta(id, "1", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repetida").value(false));
    }

    @Test
    @DisplayName("En efectivo se calcula el vuelto, y no se acepta menos del total")
    void elVueltoSeCalcula() throws Exception {
        int id = producto("10", "9.00", 10);

        String creada = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "2",
                            "\"metodoPago\":\"efectivo\",\"montoRecibido\":20.00,")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(18.00))
                .andExpect(jsonPath("$.vuelto").value(2.00))
                .andReturn().getResponse().getContentAsString();

        // Se vuelve a pedir la venta al servidor en vez de creer la respuesta
        // del POST: esa se arma en memoria y daría el vuelto correcto aunque
        // en la base se hubiera guardado cero. Lo que vale es lo almacenado,
        // porque es lo que verá quien abra el comprobante después.
        int idVenta = JsonPath.read(creada, "$.id");
        mvc.perform(get("/api/ventas/" + idVenta).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.montoRecibido").value(20.00))
                .andExpect(jsonPath("$.vuelto").value(2.00));

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "2",
                            "\"metodoPago\":\"efectivo\",\"montoRecibido\":5.00,")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("menor que el total")));
    }

    @Test
    @DisplayName("No se vende lo que no hay, y el error nombra el producto")
    void noSeVendeSinStock() throws Exception {
        int id = producto("10", "9.00", 2);

        mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "5", "")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("No hay stock")))
                .andExpect(jsonPath("$.detail", containsString("Producto de venta")));
    }

    @Test
    @DisplayName("Anular una venta devuelve la mercadería")
    void anularDevuelveLaMercaderia() throws Exception {
        int id = producto("10", "9.00", 10);

        String creada = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(venta(id, "4", "")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idVenta = JsonPath.read(creada, "$.id");

        mvc.perform(post("/api/ventas/" + idVenta + "/anular").header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/kardex?productoId=" + id).header("Authorization", token))
                .andExpect(jsonPath("$.content[0].origen").value("anulacion"))
                .andExpect(jsonPath("$.content[0].tipo").value("entrada"))
                .andExpect(jsonPath("$.content[0].stockNuevo").value(10.0));

        mvc.perform(get("/api/ventas/" + idVenta).header("Authorization", token))
                .andExpect(jsonPath("$.estado").value("anulada"));
    }

    @Test
    @DisplayName("El cajero vende pero no anula")
    void elCajeroVendePeroNoAnula() throws Exception {
        int id = producto("10", "9.00", 10);
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        String creada = mvc.perform(post("/api/ventas").header("Authorization", cajero)
                        .contentType(MediaType.APPLICATION_JSON).content(venta(id, "1", "")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idVenta = JsonPath.read(creada, "$.id");

        // Anular una venta es con lo que se tapa un faltante de caja. Que lo
        // decida quien cobra elimina el control cruzado.
        mvc.perform(post("/api/ventas/" + idVenta + "/anular").header("Authorization", cajero))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/ventas/" + idVenta + "/anular").header("Authorization", token))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("El correlativo avanza dentro de su serie")
    void elCorrelativoAvanza() throws Exception {
        int id = producto("10", "9.00", 10);

        String a = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1", "\"tipoComprobante\":\"boleta\",")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String b = mvc.perform(post("/api/ventas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(id, "1", "\"tipoComprobante\":\"boleta\",")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        long n1 = Long.parseLong(((String) JsonPath.read(a, "$.referencia")).split("-")[1]);
        long n2 = Long.parseLong(((String) JsonPath.read(b, "$.referencia")).split("-")[1]);
        Assertions.assertEquals(n1 + 1, n2, "El correlativo debe avanzar de uno en uno");
    }
}
