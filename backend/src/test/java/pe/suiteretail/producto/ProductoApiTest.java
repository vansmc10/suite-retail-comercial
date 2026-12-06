package pe.suiteretail.producto;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import pe.suiteretail.PruebaIntegracion;
import pe.suiteretail.Sesiones;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** El módulo de Productos a través de su API. */
@AutoConfigureMockMvc
class ProductoApiTest extends PruebaIntegracion {
    @Autowired private MockMvc mvc;

    private String token;

    @BeforeEach
    void iniciarSesion() throws Exception {
        token = Sesiones.tokenAdmin(mvc);
    }

    private static String producto(String codigo, String nombre,
                                   String compra, String venta, String igv) {
        return """
               {
                 "codigo": "%s",
                 "nombre": "%s",
                 "precioCompra": %s,
                 "precioVenta": %s,
                 "stockMinimo": 5,
                 "tipoAfectacionIgv": "%s"
               }
               """.formatted(codigo, nombre, compra, venta, igv);
    }

    @Test
    @DisplayName("El listado trae el catálogo con su stock")
    void listadoConStock() throws Exception {
        mvc.perform(get("/api/productos?tamano=50").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isNotEmpty())
                .andExpect(jsonPath("$.content[0].stock").exists())
                .andExpect(jsonPath("$.content[0].stockMinimo").exists());
    }

    @Test
    @DisplayName("La búsqueda ignora las tildes")
    void busquedaSinTildes() throws Exception {
        mvc.perform(get("/api/productos?texto=azucar").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("P002"));
    }

    @Test
    @DisplayName("La búsqueda encuentra por código de barras")
    void busquedaPorCodigoDeBarras() throws Exception {
        mvc.perform(get("/api/productos?texto=7750670000013").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].codigo").value("P001"));
    }

    @Test
    @DisplayName("El filtro de reposición devuelve solo lo que está bajo mínimo")
    void filtroDeReposicion() throws Exception {
        mvc.perform(get("/api/productos?bajoMinimo=true").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.content[0].codigo").value("P002"))
                .andExpect(jsonPath("$.content[*].bajoMinimo", everyItem(is(true))));
    }

    @Test
    @DisplayName("Crear, editar y dar de baja un producto")
    void cicloCompleto() throws Exception {
        String codigo = "T" + System.nanoTime() % 100000;

        String creado = mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(producto(codigo, "Producto de prueba", "1.50", "2.50", "10")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andReturn().getResponse().getContentAsString();

        int id = JsonPath.read(creado, "$.id");

        mvc.perform(put("/api/productos/" + id)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(producto(codigo, "Nombre corregido", "1.50", "3.00", "10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nombre corregido"))
                .andExpect(jsonPath("$.precioVenta").value(3.00));

        mvc.perform(delete("/api/productos/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/productos?texto=" + codigo).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Un código repetido se rechaza con 422")
    void codigoDuplicado() throws Exception {
        mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(producto("P001", "Duplicado", "1.00", "2.00", "10")))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Los datos inválidos se rechazan campo por campo")
    void validacionDeCampos() throws Exception {
        mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(producto("", "", "-5", "1.00", "10")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.codigo").exists())
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.precioCompra").exists());
    }

    @Test
    @DisplayName("Una afectación de IGV fuera del catálogo 07 se rechaza")
    void afectacionIgvInvalida() throws Exception {
        mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(producto("IGV99", "Afectación rara", "1.00", "2.00", "99")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.tipoAfectacionIgv").exists());
    }

    @Test
    @DisplayName("El código de un producto no se puede cambiar al editarlo")
    void elCodigoEsInmutable() throws Exception {
        String codigo = "I" + System.nanoTime() % 100000;

        String creado = mvc.perform(post("/api/productos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(producto(codigo, "Para intentar renombrar", "1.00", "2.00", "10")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        int id = JsonPath.read(creado, "$.id");

        mvc.perform(put("/api/productos/" + id)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(producto("OTRO-CODIGO", "Para intentar renombrar", "1.00", "2.00", "10")))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(delete("/api/productos/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Un producto que no existe devuelve 404")
    void productoInexistente() throws Exception {
        mvc.perform(get("/api/productos/999999").header("Authorization", token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("El tamaño de página tiene techo")
    void elTamanoDePaginaEstaAcotado() throws Exception {
        mvc.perform(get("/api/productos?tamano=100000").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(200));
    }

    @Test
    @DisplayName("Un campo de orden desconocido no rompe el listado")
    void ordenDesconocidoCaeEnNombre() throws Exception {
        mvc.perform(get("/api/productos?ordenarPor=; DROP TABLE productos--")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isNotEmpty());
    }
}
