package pe.suiteretail.categoria;

import com.jayway.jsonpath.JsonPath;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** El módulo de Categorías a través de su API. */
@AutoConfigureMockMvc
class CategoriaApiTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    private String token;

    @BeforeEach
    void iniciarSesion() throws Exception {
        token = Sesiones.tokenAdmin(mvc);
    }

    private static String categoria(String nombre, String color) {
        return """
               {"nombre": "%s", "descripcion": "Creada en una prueba", "color": "%s"}
               """.formatted(nombre, color);
    }

    private int crear(String nombre) throws Exception {
        String json = mvc.perform(post("/api/categorias")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoria(nombre, "#3b82f6")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    @Test
    @DisplayName("El listado dice cuántos productos usa cada categoría")
    void listadoConRecuento() throws Exception {
        // El recuento no es adorno: es lo que decide si se puede dar de baja,
        // y verlo antes de intentarlo evita el error.
        mvc.perform(get("/api/categorias").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Abarrotes"))
                .andExpect(jsonPath("$.content[0].productos").value(5));
    }

    @Test
    @DisplayName("La búsqueda ignora las tildes")
    void busquedaSinTildes() throws Exception {
        mvc.perform(get("/api/categorias?texto=lacteos").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].nombre").value("Lácteos"));
    }

    @Test
    @DisplayName("Crear, editar y dar de baja una categoría vacía")
    void cicloCompleto() throws Exception {
        String nombre = "Temporal " + System.nanoTime() % 100000;
        int id = crear(nombre);

        mvc.perform(put("/api/categorias/" + id)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoria(nombre + " editada", "#ef4444")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#ef4444"));

        mvc.perform(delete("/api/categorias/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/categorias?texto=" + nombre).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Un nombre repetido se rechaza, aunque cambie el uso de mayúsculas")
    void nombreDuplicadoSinDistinguirMayusculas() throws Exception {
        // "Bebidas" y "bebidas" son la misma categoría para cualquiera que
        // mire la lista; la base lo impide con un índice sobre lower(nombre).
        mvc.perform(post("/api/categorias")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoria("bebidas", "#3b82f6")))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Un nombre dado de baja vuelve a quedar libre")
    void elNombreSeLiberaTrasLaBaja() throws Exception {
        // Esta prueba cubre la migración V6. Antes, el índice único contaba
        // también las filas dadas de baja: la aplicación decía "no existe",
        // la base decía "ya existe", y el usuario recibía un 500 opaco.
        String nombre = "Reutilizable " + System.nanoTime() % 100000;

        int primera = crear(nombre);
        mvc.perform(delete("/api/categorias/" + primera).header("Authorization", token))
                .andExpect(status().isNoContent());

        int segunda = crear(nombre);

        mvc.perform(delete("/api/categorias/" + segunda).header("Authorization", token))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("No se da de baja una categoría con productos dentro")
    void noSeBorraUnaCategoriaEnUso() throws Exception {
        String json = mvc.perform(get("/api/categorias?texto=Abarrotes")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int idAbarrotes = JsonPath.read(json, "$.content[0].id");

        // El mensaje dice cuántos productos son, porque es lo primero que
        // pregunta quien lo recibe: "¿cuántos tengo que mover?".
        mvc.perform(delete("/api/categorias/" + idAbarrotes).header("Authorization", token))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("5 productos")));
    }

    @Test
    @DisplayName("Un color que no es hexadecimal se rechaza")
    void colorInvalido() throws Exception {
        // El color acaba dentro de un atributo de estilo en el navegador;
        // aceptar texto libre sería dejar inyectar CSS en la pantalla ajena.
        mvc.perform(post("/api/categorias")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoria("Con color raro", "rojo; background:url(x)")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.color").exists());
    }

    @Test
    @DisplayName("El nombre es obligatorio")
    void nombreObligatorio() throws Exception {
        mvc.perform(post("/api/categorias")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoria("", "#3b82f6")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists());
    }

    @Test
    @DisplayName("Una categoría que no existe devuelve 404")
    void categoriaInexistente() throws Exception {
        mvc.perform(get("/api/categorias/999999").header("Authorization", token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("El cajero no puede entrar al módulo de categorías")
    void elCajeroNoLlegaACategorias() throws Exception {
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        mvc.perform(get("/api/categorias").header("Authorization", cajero))
                .andExpect(status().isForbidden());
    }
}
