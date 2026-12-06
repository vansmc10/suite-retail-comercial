package pe.suiteretail.cliente;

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

/** Clientes: a quién se le vende. */
@AutoConfigureMockMvc
class ClienteApiTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    private String token;

    @BeforeEach
    void preparar() throws Exception {
        token = Sesiones.tokenAdmin(mvc);
    }

    /** Un DNI distinto en cada llamada, para no chocar entre pruebas. */
    private static String dni() {
        return String.format("%08d", System.nanoTime() % 100_000_000L);
    }

    private String cuerpo(String tipo, String documento, String nombre) {
        return """
               {"tipoDocumento":"%s","numeroDocumento":"%s","nombre":"%s"}
               """.formatted(tipo, documento, nombre);
    }

    private int crear(String tipo, String documento, String nombre) throws Exception {
        String creado = mvc.perform(post("/api/clientes")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(tipo, documento, nombre)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(creado, "$.id");
    }

    @Test
    @DisplayName("Se crea un cliente y aparece en el listado")
    void crearYListar() throws Exception {
        String documento = dni();
        crear("DNI", documento, "María Quispe Huamán");

        mvc.perform(get("/api/clientes?texto=" + documento).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("María Quispe Huamán"))
                .andExpect(jsonPath("$.content[0].numeroDocumento").value(documento))
                // Sin crédito por defecto: el crédito se concede, no se presupone.
                .andExpect(jsonPath("$.content[0].creditoLimite").value(0))
                .andExpect(jsonPath("$.content[0].activo").value(true));
    }

    @Test
    @DisplayName("Un DNI son ocho dígitos y un RUC once")
    void cadaDocumentoTieneSuLongitud() throws Exception {
        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("DNI", "1234567890", "Demasiados dígitos")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("8 dígitos")));

        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("RUC", "12345678", "Faltan dígitos")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("11 dígitos")));
    }

    @Test
    @DisplayName("Un pasaporte no se valida por longitud")
    void elPasaporteNoSeValida() throws Exception {
        // No tiene un formato único, así que exigirle una longitud sería
        // inventarse una regla y rechazar documentos legítimos.
        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("PASAPORTE", "XA1234567B", "Turista")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoDocumento").value("PASAPORTE"));
    }

    @Test
    @DisplayName("Un cliente puede no tener documento")
    void elDocumentoEsOpcional() throws Exception {
        // En el mostrador se vende sin pedir documento constantemente.
        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipoDocumento":"OTRO","numeroDocumento":"",
                                  "nombre":"Cliente de mostrador"}
                                 """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroDocumento").doesNotExist());
    }

    @Test
    @DisplayName("No se repite el documento, y el error dice quién lo tiene")
    void elDocumentoNoSeRepite() throws Exception {
        String documento = dni();
        crear("DNI", documento, "Jorge Ramos");

        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("DNI", documento, "Otro nombre")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("Jorge Ramos")));
    }

    @Test
    @DisplayName("Al dar de baja, el documento vuelve a quedar libre")
    void laBajaLiberaElDocumento() throws Exception {
        String documento = dni();
        int id = crear("DNI", documento, "Cargado por error");

        mvc.perform(delete("/api/clientes/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("DNI", documento, "El cliente de verdad")))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("La búsqueda encuentra por teléfono")
    void seBuscaPorTelefono() throws Exception {
        // En el mostrador se busca al cliente por el número que uno recuerda.
        String telefono = "9" + String.format("%08d", System.nanoTime() % 100_000_000L);

        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipoDocumento":"OTRO","nombre":"Cliente con teléfono",
                                  "telefono":"%s"}
                                 """.formatted(telefono)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/clientes?texto=" + telefono).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Cliente con teléfono"));
    }

    @Test
    @DisplayName("El filtro de crédito deja fuera a quien compra al contado")
    void elFiltroDeCreditoFunciona() throws Exception {
        String documento = dni();
        mvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipoDocumento":"DNI","numeroDocumento":"%s",
                                  "nombre":"Bodega del barrio","creditoLimite":500.00}
                                 """.formatted(documento)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/clientes?conCredito=true&texto=" + documento)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].creditoLimite").value(500.00));

        String alContado = dni();
        crear("DNI", alContado, "Paga al contado");

        mvc.perform(get("/api/clientes?conCredito=true&texto=" + alContado)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Se puede editar sin que choque consigo mismo")
    void editarNoChocaConsigoMismo() throws Exception {
        String documento = dni();
        int id = crear("DNI", documento, "Nombre mal escrito");

        mvc.perform(put("/api/clientes/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("DNI", documento, "Nombre corregido")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nombre corregido"));
    }

    @Test
    @DisplayName("Las opciones traen solo clientes activos")
    void lasOpcionesSoloTraenActivos() throws Exception {
        int id = crear("DNI", dni(), "Se dará de baja");

        mvc.perform(delete("/api/clientes/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/clientes/opciones").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isEmpty());
    }

    @Test
    @DisplayName("El cajero sí puede registrar un cliente")
    void elCajeroRegistraClientes() throws Exception {
        // A diferencia de proveedores, esto es trabajo de mostrador: quien
        // cobra es quien tiene al cliente delante pidiendo su boleta.
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        mvc.perform(post("/api/clientes").header("Authorization", cajero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("DNI", dni(), "Cliente del mostrador")))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("El cajero no puede dar de baja un cliente")
    void elCajeroNoDaDeBaja() throws Exception {
        int id = crear("DNI", dni(), "No lo borra el cajero");
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        // Puede crearlos y corregirlos, pero no hacerlos desaparecer: dar de
        // baja a un cliente es borrarlo de las listas de quien vende.
        mvc.perform(delete("/api/clientes/" + id).header("Authorization", cajero))
                .andExpect(status().isForbidden());
    }
}
