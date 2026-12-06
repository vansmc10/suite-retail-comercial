package pe.suiteretail.proveedor;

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

/** Proveedores: el catálogo de a quién se le compra. */
@AutoConfigureMockMvc
class ProveedorApiTest extends PruebaIntegracion {

    @Autowired private MockMvc mvc;

    private String token;

    @BeforeEach
    void preparar() throws Exception {
        token = Sesiones.tokenAdmin(mvc);
    }

    /** Un RUC distinto en cada llamada, para no chocar entre pruebas. */
    private static String ruc() {
        return "20" + String.format("%09d", System.nanoTime() % 1_000_000_000L);
    }

    private String cuerpo(String tipo, String documento, String razon) {
        return """
               {"tipoDocumento":"%s","numeroDocumento":"%s","razonSocial":"%s"}
               """.formatted(tipo, documento, razon);
    }

    private int crear(String tipo, String documento, String razon) throws Exception {
        String creado = mvc.perform(post("/api/proveedores")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(tipo, documento, razon)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(creado, "$.id");
    }

    @Test
    @DisplayName("Se crea un proveedor y aparece en el listado")
    void crearYListar() throws Exception {
        String documento = ruc();
        crear("RUC", documento, "Distribuidora Andina S.A.C.");

        mvc.perform(get("/api/proveedores?texto=" + documento).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].razonSocial")
                        .value("Distribuidora Andina S.A.C."))
                .andExpect(jsonPath("$.content[0].numeroDocumento").value(documento))
                .andExpect(jsonPath("$.content[0].activo").value(true));
    }

    @Test
    @DisplayName("Un RUC debe tener once dígitos")
    void elRucTieneOnceDigitos() throws Exception {
        // Ocho dígitos es un DNI correcto y un RUC equivocado: la validación
        // depende de los dos campos a la vez, no solo del número.
        mvc.perform(post("/api/proveedores").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("RUC", "12345678", "Bodega Pepe")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("11 dígitos")));
    }

    @Test
    @DisplayName("Un DNI de ocho dígitos sí se acepta")
    void elDniTieneOchoDigitos() throws Exception {
        String dni = String.format("%08d", System.nanoTime() % 100_000_000L);

        mvc.perform(post("/api/proveedores").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("DNI", dni, "Proveedor informal")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoDocumento").value("DNI"));
    }

    @Test
    @DisplayName("Un proveedor puede no tener documento")
    void elDocumentoEsOpcional() throws Exception {
        // Hay proveedores a los que se les compra sin comprobante. Obligarlo
        // haría que alguien inventara un número para poder guardar.
        mvc.perform(post("/api/proveedores").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipoDocumento":"OTRO","numeroDocumento":"",
                                  "razonSocial":"Verdulería del mercado"}
                                 """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroDocumento").doesNotExist());
    }

    @Test
    @DisplayName("No se repite el documento, y el error dice quién lo tiene")
    void elDocumentoNoSeRepite() throws Exception {
        String documento = ruc();
        crear("RUC", documento, "Importadora del Sur");

        mvc.perform(post("/api/proveedores").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("RUC", documento, "Otro nombre")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("Importadora del Sur")));
    }

    @Test
    @DisplayName("Al dar de baja un proveedor, su documento vuelve a quedar libre")
    void laBajaLiberaElDocumento() throws Exception {
        String documento = ruc();
        int id = crear("RUC", documento, "Proveedor cargado por error");

        mvc.perform(delete("/api/proveedores/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        // Es la razón de que V7 sea un índice parcial y no un UNIQUE normal:
        // dar de baja a alguien por error no puede bloquear su RUC para siempre.
        mvc.perform(post("/api/proveedores").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("RUC", documento, "El proveedor de verdad")))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("El proveedor dado de baja desaparece del listado")
    void laBajaLoSacaDelListado() throws Exception {
        String documento = ruc();
        int id = crear("RUC", documento, "Ya no le compramos");

        mvc.perform(delete("/api/proveedores/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/proveedores?texto=" + documento).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("La búsqueda encuentra sin tildes y por documento")
    void laBusquedaIgnoraTildes() throws Exception {
        String documento = ruc();
        crear("RUC", documento, "Compañía Logística del Perú");

        mvc.perform(get("/api/proveedores?texto=logistica").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].numeroDocumento").value(documento));
    }

    @Test
    @DisplayName("La razón social es obligatoria y el correo debe tener formato")
    void validacionesDeFormato() throws Exception {
        mvc.perform(post("/api/proveedores").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"tipoDocumento":"RUC","razonSocial":"","email":"no-es-correo"}
                                 """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.razonSocial").exists())
                .andExpect(jsonPath("$.errores.email").exists());
    }

    @Test
    @DisplayName("Se puede editar sin que choque consigo mismo")
    void editarNoChocaConsigoMismo() throws Exception {
        String documento = ruc();
        int id = crear("RUC", documento, "Nombre viejo");

        // El mismo documento, otro nombre: la comprobación de duplicado debe
        // excluirse a sí misma o nunca se podría editar nada.
        mvc.perform(put("/api/proveedores/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("RUC", documento, "Nombre corregido")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razonSocial").value("Nombre corregido"));
    }

    @Test
    @DisplayName("Las opciones traen solo proveedores activos")
    void lasOpcionesSoloTraenActivos() throws Exception {
        String documento = ruc();
        int id = crear("RUC", documento, "Proveedor que se dará de baja");

        mvc.perform(delete("/api/proveedores/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/proveedores/opciones").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isEmpty());
    }

    @Test
    @DisplayName("El cajero no administra proveedores")
    void elCajeroNoAdministraProveedores() throws Exception {
        String cajero = Sesiones.tokenDe(mvc, Sesiones.CAJERO, Sesiones.CLAVE_DEMO);

        mvc.perform(post("/api/proveedores").header("Authorization", cajero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("RUC", ruc(), "Intento")))
                .andExpect(status().isForbidden());
    }
}
