package pe.suiteretail.empresa;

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

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Consola del superadministrador: alta de empresas cliente, sus módulos y sus
 * usuarios.
 *
 * <p>Cada prueba crea sus propias empresas con RUC y correos únicos, porque
 * el contenedor de PostgreSQL es el mismo para toda la suite.
 */
@AutoConfigureMockMvc
class ConsolaEmpresasApiTest extends PruebaIntegracion {

    private static final String CLAVE_INICIAL = "clave-inicial-1";
    private static final AtomicInteger SECUENCIA = new AtomicInteger();

    @Autowired private MockMvc mvc;

    private String superadmin;

    @BeforeEach
    void preparar() throws Exception {
        superadmin = Sesiones.tokenDe(mvc, Sesiones.SUPERADMIN, Sesiones.CLAVE_DEMO);
    }

    /** Un sufijo distinto en cada llamada, para RUC y correos. */
    private static String unico() {
        long n = (System.nanoTime() / 1000 + SECUENCIA.incrementAndGet()) % 1_000_000_000L;
        return String.format("%09d", n);
    }

    private long idDe(String catalogo, String slug) throws Exception {
        String json = mvc.perform(get("/api/admin/empresas/catalogos")
                        .header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(json, "$." + catalogo + "[?(@.slug=='" + slug + "')].id");
        return ids.get(0).longValue();
    }

    private record Creada(long id, String emailAdmin, String ruc) { }

    private String cuerpoAlta(String ruc, long rubro, long plan, String email) {
        return """
               {"empresa": {"razonSocial": "Negocio %s S.A.C.", "nombreComercial": "Negocio %s",
                            "ruc": "%s", "rubroId": %d, "planId": %d,
                            "direccion": "Av. Prueba 123", "ciudad": "Lima"},
                "administrador": {"nombre": "Dueña de Prueba", "email": "%s",
                                  "clave": "%s"}}
               """.formatted(ruc, ruc, ruc, rubro, plan, email, CLAVE_INICIAL);
    }

    private Creada crearEmpresa(String rubro, String plan) throws Exception {
        String sufijo = unico();
        String ruc = "20" + sufijo;
        String email = "admin" + sufijo + "@prueba.pe";

        String json = mvc.perform(post("/api/admin/empresas")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta(ruc, idDe("rubros", rubro), idDe("planes", plan), email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return new Creada(JsonPath.<Number>read(json, "$.id").longValue(), email, ruc);
    }

    private List<String> menuDe(String token) throws Exception {
        String json = mvc.perform(get("/api/me/menu").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$[*].modulos[*].slug");
    }

    private long primerUsuario(long empresaId) throws Exception {
        String json = mvc.perform(get("/api/admin/empresas/" + empresaId + "/usuarios")
                        .header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$[0].id").longValue();
    }

    // ------------------------------------------------------------------

    @Test
    @DisplayName("Solo el superadministrador entra a la consola")
    void soloElSuperadminEntra() throws Exception {
        mvc.perform(get("/api/admin/empresas"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/admin/empresas").header("Authorization", Sesiones.tokenAdmin(mvc)))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/admin/empresas").header("Authorization", superadmin))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("El superadministrador no opera los módulos de ningún negocio")
    void elSuperadminNoOperaNegocios() throws Exception {
        // Para él la RLS no filtra: si pudiera leer productos, vería los de
        // todas las empresas mezclados.
        mvc.perform(get("/api/productos").header("Authorization", superadmin))
                .andExpect(status().isForbidden());

        assertThat(menuDe(superadmin)).isEmpty();
    }

    @Test
    @DisplayName("El alta deja la empresa lista para operar, con su administrador")
    void altaCompleta() throws Exception {
        Creada empresa = crearEmpresa("ferreteria", "profesional");

        mvc.perform(get("/api/admin/empresas/" + empresa.id()).header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruc").value(empresa.ruc()))
                .andExpect(jsonPath("$.rubro").value("Ferretería"))
                .andExpect(jsonPath("$.plan").value("Profesional"))
                .andExpect(jsonPath("$.activo").value(true));

        String token = Sesiones.tokenDe(mvc, empresa.emailAdmin(), CLAVE_INICIAL);

        // Empieza vacía y no ve el catálogo de ninguna otra empresa.
        mvc.perform(get("/api/productos").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Ferretería en plan Profesional: Unidades sí (rubro y plan),
        // Almacenes no (lo trae el rubro, pero no entra en el plan).
        assertThat(menuDe(token)).contains("productos", "unidades").doesNotContain("almacenes");
    }

    @Test
    @DisplayName("Un RUC ya registrado se rechaza")
    void rucRepetido() throws Exception {
        mvc.perform(post("/api/admin/empresas")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("20512345678", idDe("rubros", "bodega"),
                                            idDe("planes", "basico"),
                                            "nuevo" + unico() + "@prueba.pe")))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Un correo en uso se rechaza y no deja una empresa a medias")
    void correoRepetidoNoDejaEmpresaAMedias() throws Exception {
        String ruc = "20" + unico();

        mvc.perform(post("/api/admin/empresas")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta(ruc, idDe("rubros", "bodega"),
                                            idDe("planes", "basico"), Sesiones.ADMIN)))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(get("/api/admin/empresas?texto=" + ruc).header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("Los datos inválidos se rechazan campo por campo")
    void datosInvalidos() throws Exception {
        mvc.perform(post("/api/admin/empresas")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"empresa": {"razonSocial": "", "ruc": "123", "rubroId": 1, "planId": 1},
                                  "administrador": {"nombre": "X", "email": "no-es-correo", "clave": "corta"}}
                                 """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores['empresa.razonSocial']").exists())
                .andExpect(jsonPath("$.errores['empresa.ruc']").exists())
                .andExpect(jsonPath("$.errores['administrador.email']").exists())
                .andExpect(jsonPath("$.errores['administrador.clave']").exists());
    }

    @Test
    @DisplayName("Una empresa desactivada no puede entrar, y al reactivarla vuelve")
    void suspenderYReactivar() throws Exception {
        Creada empresa = crearEmpresa("kiosco", "basico");

        mvc.perform(patch("/api/admin/empresas/" + empresa.id() + "/estado")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Sesiones.cuerpoLogin(empresa.emailAdmin(), CLAVE_INICIAL)))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(patch("/api/admin/empresas/" + empresa.id() + "/estado")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": true}"))
                .andExpect(status().isOk());

        Sesiones.tokenDe(mvc, empresa.emailAdmin(), CLAVE_INICIAL);
    }

    @Test
    @DisplayName("La selección manual de módulos manda sobre el rubro, sin saltarse el plan")
    void modulosPorEmpresa() throws Exception {
        Creada empresa = crearEmpresa("ferreteria", "profesional");
        String base = "/api/admin/empresas/" + empresa.id() + "/modulos";

        mvc.perform(get(base).header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.slug=='unidades')].visible").value(true))
                .andExpect(jsonPath("$[?(@.slug=='almacenes')].enPlan").value(false))
                .andExpect(jsonPath("$[?(@.slug=='lotes')].visible").value(false));

        // Lotes no lo trae el rubro, pero entra en el plan: se puede añadir.
        // Unidades, al no marcarse, queda oculto.
        mvc.perform(put(base).header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibles\": [\"lotes\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.slug=='lotes')].visible").value(true))
                .andExpect(jsonPath("$[?(@.slug=='unidades')].visible").value(false));

        String token = Sesiones.tokenDe(mvc, empresa.emailAdmin(), CLAVE_INICIAL);
        assertThat(menuDe(token)).contains("lotes", "productos").doesNotContain("unidades");

        // Rutas no entra en el plan Profesional: no se puede regalar.
        mvc.perform(put(base).header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibles\": [\"rutas\"]}"))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(post(base + "/segun-rubro").header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.slug=='unidades')].visible").value(true))
                .andExpect(jsonPath("$[?(@.slug=='lotes')].visible").value(false));

        assertThat(menuDe(token)).contains("unidades").doesNotContain("lotes");
    }

    @Test
    @DisplayName("Se crean usuarios con su rol y se les repone la contraseña")
    void usuariosDeLaEmpresa() throws Exception {
        Creada empresa = crearEmpresa("bodega", "profesional");
        String email = "cajero" + unico() + "@prueba.pe";

        String json = mvc.perform(post("/api/admin/empresas/" + empresa.id() + "/usuarios")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"nombre": "Cajera de Prueba", "email": "%s",
                                  "rol": "cajero", "clave": "%s"}
                                 """.formatted(email, CLAVE_INICIAL)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("cajero"))
                .andReturn().getResponse().getContentAsString();
        long cajero = JsonPath.<Number>read(json, "$.id").longValue();

        String token = Sesiones.tokenDe(mvc, email, CLAVE_INICIAL);
        assertThat(menuDe(token)).contains("pos").doesNotContain("productos");

        mvc.perform(put("/api/admin/empresas/" + empresa.id() + "/usuarios/" + cajero + "/clave")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clave\": \"otra-clave-2\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Sesiones.cuerpoLogin(email, CLAVE_INICIAL)))
                .andExpect(status().isUnauthorized());

        Sesiones.tokenDe(mvc, email, "otra-clave-2");
    }

    @Test
    @DisplayName("El plan limita cuántos usuarios activos tiene la empresa")
    void limiteDelPlan() throws Exception {
        // Básico: tres usuarios. El administrador ya ocupa uno.
        Creada empresa = crearEmpresa("kiosco", "basico");
        String base = "/api/admin/empresas/" + empresa.id() + "/usuarios";

        for (int i = 0; i < 2; i++) {
            mvc.perform(post(base).header("Authorization", superadmin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                     {"nombre": "Usuario %d", "email": "u%s@prueba.pe",
                                      "rol": "cajero", "clave": "%s"}
                                     """.formatted(i, unico(), CLAVE_INICIAL)))
                    .andExpect(status().isCreated());
        }

        mvc.perform(post(base).header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"nombre": "Uno de más", "email": "u%s@prueba.pe",
                                  "rol": "cajero", "clave": "%s"}
                                 """.formatted(unico(), CLAVE_INICIAL)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("No se puede desactivar al único administrador activo")
    void ultimoAdministrador() throws Exception {
        Creada empresa = crearEmpresa("libreria", "basico");
        long admin = primerUsuario(empresa.id());

        mvc.perform(patch("/api/admin/empresas/" + empresa.id() + "/usuarios/" + admin + "/estado")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Un usuario de otra empresa no se alcanza desde la ruta de esta")
    void usuarioDeOtraEmpresa() throws Exception {
        Creada una = crearEmpresa("regalos", "basico");
        Creada otra = crearEmpresa("regalos", "basico");
        long usuarioDeOtra = primerUsuario(otra.id());

        mvc.perform(put("/api/admin/empresas/" + una.id() + "/usuarios/" + usuarioDeOtra + "/clave")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clave\": \"intento-cruzado\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Una empresa que no existe devuelve 404")
    void empresaInexistente() throws Exception {
        mvc.perform(get("/api/admin/empresas/999999").header("Authorization", superadmin))
                .andExpect(status().isNotFound());
    }
}
