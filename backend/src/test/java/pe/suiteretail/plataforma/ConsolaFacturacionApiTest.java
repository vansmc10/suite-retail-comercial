package pe.suiteretail.plataforma;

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

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Consola del superadministrador, parte comercial: planes, suscripciones,
 * pagos y el tablero de la plataforma.
 *
 * <p>El contenedor de PostgreSQL es el mismo para toda la suite, así que las
 * cifras globales se comprueban por diferencia (antes y después) y no por
 * valor absoluto.
 */
@AutoConfigureMockMvc
class ConsolaFacturacionApiTest extends PruebaIntegracion {

    private static final String CLAVE = "clave-inicial-1";
    private static final AtomicInteger SECUENCIA = new AtomicInteger();

    @Autowired private MockMvc mvc;

    private String superadmin;

    @BeforeEach
    void preparar() throws Exception {
        superadmin = Sesiones.tokenDe(mvc, Sesiones.SUPERADMIN, Sesiones.CLAVE_DEMO);
    }

    // ------------------------------------------------------------------ apoyo

    private static String unico() {
        long n = (System.nanoTime() / 1000 + SECUENCIA.incrementAndGet()) % 1_000_000_000L;
        return String.format("%09d", n);
    }

    private String getJson(String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private long idDe(String catalogo, String slug) throws Exception {
        List<Number> ids = JsonPath.read(getJson("/api/admin/empresas/catalogos"),
                "$." + catalogo + "[?(@.slug=='" + slug + "')].id");
        return ids.get(0).longValue();
    }

    private record Creada(long id, String emailAdmin) { }

    private Creada crearEmpresa(String rubro, long planId) throws Exception {
        String sufijo = unico();
        String email = "fact" + sufijo + "@prueba.pe";
        String json = mvc.perform(post("/api/admin/empresas")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"empresa": {"razonSocial": "Cliente %s S.A.C.", "ruc": "20%s",
                                              "rubroId": %d, "planId": %d},
                                  "administrador": {"nombre": "Dueño", "email": "%s", "clave": "%s"}}
                                 """.formatted(sufijo, sufijo, idDe("rubros", rubro), planId,
                                               email, CLAVE)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Creada(JsonPath.<Number>read(json, "$.id").longValue(), email);
    }

    private long crearPlan(String slug, String precio, String ciclo, String modulos) throws Exception {
        String json = mvc.perform(post("/api/admin/planes")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"nombre": "Plan %s", "slug": "%s", "precio": %s, "ciclo": "%s",
                                  "maxUsuarios": 5, "orden": 15, "activo": true, "modulos": [%s]}
                                 """.formatted(slug, slug, precio, ciclo, modulos)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private String suscribir(long empresaId, long planId, int duracion, String unidad,
                             String descuento, String tipo) throws Exception {
        return mvc.perform(post("/api/admin/empresas/" + empresaId + "/suscripciones")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"planId": %d, "duracion": %d, "unidad": "%s", "descuento": %s,
                                  "tipoDescuento": "%s", "metodo": "transferencia"}
                                 """.formatted(planId, duracion, unidad, descuento, tipo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private double numero(String json, String ruta) {
        return JsonPath.<Number>read(json, ruta).doubleValue();
    }

    // ------------------------------------------------------------------ pruebas

    @Test
    @DisplayName("Planes, pagos y tablero son solo del superadministrador")
    void soloElSuperadmin() throws Exception {
        String admin = Sesiones.tokenAdmin(mvc);
        for (String url : List.of("/api/admin/dashboard", "/api/admin/planes", "/api/admin/pagos")) {
            mvc.perform(get(url).header("Authorization", admin))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("Se crea un plan con sus módulos y su precio mensual equivalente")
    void crearPlan() throws Exception {
        String slug = "anual-" + unico();
        long id = crearPlan(slug, "1200.00", "anual", "\"dashboard\", \"pos\", \"productos\"");

        mvc.perform(get("/api/admin/planes/" + id).header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(jsonPath("$.modulos.length()").value(3));

        // Un plan anual de S/ 1,200 equivale a S/ 100 al mes.
        String lista = getJson("/api/admin/planes");
        assertThat(JsonPath.<List<Number>>read(lista, "$[?(@.id==" + id + ")].precioMensual")
                .get(0).doubleValue()).isEqualTo(100.0);

        // Y se ofrece al dar de alta empresas.
        assertThat(JsonPath.<List<Object>>read(getJson("/api/admin/empresas/catalogos"),
                "$.planes[?(@.slug=='" + slug + "')]")).hasSize(1);
    }

    @Test
    @DisplayName("Un slug repetido, un módulo inexistente o ningún módulo se rechazan")
    void planesInvalidos() throws Exception {
        String base = """
                      {"nombre": "X", "slug": "%s", "precio": 10, "ciclo": "mensual",
                       "orden": 1, "activo": true, "modulos": %s}
                      """;
        mvc.perform(post("/api/admin/planes").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("basico", "[\"pos\"]")))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(post("/api/admin/planes").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("p" + unico(), "[\"no-existe\"]")))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(post("/api/admin/planes").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("p" + unico(), "[]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.modulos").exists());
    }

    @Test
    @DisplayName("Un plan desactivado deja de ofrecerse a empresas nuevas")
    void planDesactivado() throws Exception {
        String slug = "viejo-" + unico();
        long id = crearPlan(slug, "30", "mensual", "\"dashboard\"");

        mvc.perform(patch("/api/admin/planes/" + id + "/estado")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        assertThat(JsonPath.<List<Object>>read(getJson("/api/admin/empresas/catalogos"),
                "$.planes[?(@.slug=='" + slug + "')]")).isEmpty();

        String sufijo = unico();
        mvc.perform(post("/api/admin/empresas")
                        .header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"empresa": {"razonSocial": "No va", "rubroId": %d, "planId": %d},
                                  "administrador": {"nombre": "X", "email": "nv%s@prueba.pe",
                                                    "clave": "%s"}}
                                 """.formatted(idDe("rubros", "bodega"), id, sufijo, CLAVE)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Los módulos del plan deciden lo que la empresa ve en su menú")
    void elPlanDecideElMenu() throws Exception {
        long plan = crearPlan("mini-" + unico(), "19", "mensual", "\"dashboard\", \"productos\"");
        Creada empresa = crearEmpresa("bodega", plan);

        String token = Sesiones.tokenDe(mvc, empresa.emailAdmin(), CLAVE);
        String menu = mvc.perform(get("/api/me/menu").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<List<String>>read(menu, "$[*].modulos[*].slug"))
                .containsExactlyInAnyOrder("dashboard", "productos");
    }

    @Test
    @DisplayName("Una suscripción anual con 10 % de descuento cobra, renueva y deja su pago")
    void suscripcionAnualConDescuento() throws Exception {
        long profesional = idDe("planes", "profesional");
        Creada empresa = crearEmpresa("kiosco", idDe("planes", "basico"));

        // S/ 99 × 12 = 1,188.00; 10 % = 118.80; total 1,069.20.
        String ticket = suscribir(empresa.id(), profesional, 12, "meses", "10", "porcentaje");
        assertThat(numero(ticket, "$.suscripcion.subtotal")).isEqualTo(1188.0);
        assertThat(numero(ticket, "$.suscripcion.descuentoMonto")).isEqualTo(118.8);
        assertThat(numero(ticket, "$.suscripcion.total")).isEqualTo(1069.2);
        assertThat(JsonPath.<String>read(ticket, "$.suscripcion.numero")).startsWith("SUS-");

        // Sin suscripción vigente, empieza hoy.
        LocalDate hoy = LocalDate.now();
        String fin = hoy.plusMonths(12).toString();
        assertThat(JsonPath.<String>read(ticket, "$.suscripcion.fechaInicio")).isEqualTo(hoy.toString());
        assertThat(JsonPath.<String>read(ticket, "$.suscripcion.fechaFin")).isEqualTo(fin);

        // La empresa pasa al plan contratado y vence cuando la suscripción.
        mvc.perform(get("/api/admin/empresas/" + empresa.id()).header("Authorization", superadmin))
                .andExpect(jsonPath("$.plan").value("Profesional"))
                .andExpect(jsonPath("$.fechaVencimiento").value(fin));

        // Y queda su pago, ligado a la suscripción.
        String pagos = getJson("/api/admin/pagos?empresaId=" + empresa.id());
        assertThat(JsonPath.<List<Object>>read(pagos, "$")).hasSize(1);
        assertThat(numero(pagos, "$[0].monto")).isEqualTo(1069.2);
        assertThat(JsonPath.<Object>read(pagos, "$[0].suscripcionId")).isNotNull();
        assertThat(JsonPath.<String>read(pagos, "$[0].periodo")).isEqualTo(YearMonth.from(hoy).toString());

        // El ticket se puede volver a pedir.
        long id = JsonPath.<Number>read(ticket, "$.suscripcion.id").longValue();
        mvc.perform(get("/api/admin/suscripciones/" + id + "/ticket").header("Authorization", superadmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cliente.id").value(empresa.id()));
    }

    @Test
    @DisplayName("Las renovaciones se encadenan: la nueva empieza cuando vence la anterior")
    void renovacionesEncadenadas() throws Exception {
        long basico = idDe("planes", "basico");
        Creada empresa = crearEmpresa("libreria", basico);

        String primera = suscribir(empresa.id(), basico, 3, "meses", "0", "monto");
        String venceLaPrimera = JsonPath.read(primera, "$.suscripcion.fechaFin");

        String segunda = suscribir(empresa.id(), basico, 1, "meses", "0", "monto");
        assertThat(JsonPath.<String>read(segunda, "$.suscripcion.fechaInicio")).isEqualTo(venceLaPrimera);
        assertThat(JsonPath.<String>read(segunda, "$.suscripcion.fechaFin"))
                .isEqualTo(LocalDate.parse(venceLaPrimera).plusMonths(1).toString());

        assertThat(JsonPath.<List<Object>>read(
                getJson("/api/admin/empresas/" + empresa.id() + "/suscripciones"), "$")).hasSize(2);
    }

    @Test
    @DisplayName("Un descuento mayor que el subtotal o de más del 100 % se rechaza")
    void descuentosInvalidos() throws Exception {
        long basico = idDe("planes", "basico");
        Creada empresa = crearEmpresa("jugueteria", basico);
        String url = "/api/admin/empresas/" + empresa.id() + "/suscripciones";
        String cuerpo = """
                        {"planId": %d, "duracion": 1, "unidad": "meses", "descuento": %s,
                         "tipoDescuento": "%s", "metodo": "efectivo"}
                        """;

        mvc.perform(post(url).header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo.formatted(basico, "60", "monto")))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(post(url).header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo.formatted(basico, "150", "porcentaje")))
                .andExpect(status().isUnprocessableContent());

        // Nada de eso dejó suscripción ni cambió la empresa.
        assertThat(JsonPath.<List<Object>>read(
                getJson("/api/admin/empresas/" + empresa.id() + "/suscripciones"), "$")).isEmpty();
    }

    @Test
    @DisplayName("Un pago manual suma, al anularlo deja de sumar y no se anula dos veces")
    void pagoManualYAnulacion() throws Exception {
        Creada empresa = crearEmpresa("regalos", idDe("planes", "basico"));
        double antes = numero(getJson("/api/admin/pagos/resumen"), "$.totalHistorico");

        String pago = mvc.perform(post("/api/admin/pagos").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"empresaId": %d, "monto": 49.90, "periodo": "%s",
                                  "metodoPago": "yape_plin", "fecha": "%s", "nota": "Op. 123"}
                                 """.formatted(empresa.id(), YearMonth.now(), LocalDate.now())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planNombre").value("Básico"))
                .andExpect(jsonPath("$.anulado").value(false))
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.<Number>read(pago, "$.id").longValue();

        assertThat(numero(getJson("/api/admin/pagos/resumen"), "$.totalHistorico") - antes)
                .isCloseTo(49.90, within(0.001));

        mvc.perform(patch("/api/admin/pagos/" + id + "/anular").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se registró dos veces\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anulado").value(true));

        assertThat(numero(getJson("/api/admin/pagos/resumen"), "$.totalHistorico"))
                .isCloseTo(antes, within(0.001));

        mvc.perform(patch("/api/admin/pagos/" + id + "/anular").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Otra vez\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("El pago de una suscripción no se anula por separado")
    void pagoDeSuscripcionNoSeAnula() throws Exception {
        long basico = idDe("planes", "basico");
        Creada empresa = crearEmpresa("muebleria", basico);
        suscribir(empresa.id(), basico, 1, "meses", "0", "monto");

        long pago = JsonPath.<Number>read(getJson("/api/admin/pagos?empresaId=" + empresa.id()),
                                          "$[0].id").longValue();

        mvc.perform(patch("/api/admin/pagos/" + pago + "/anular").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Intento\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Un periodo mal escrito o una fecha futura se rechazan")
    void pagosInvalidos() throws Exception {
        mvc.perform(post("/api/admin/pagos").header("Authorization", superadmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"empresaId": 1, "monto": 10, "periodo": "2026-13",
                                  "metodoPago": "efectivo", "fecha": "%s"}
                                 """.formatted(LocalDate.now().plusDays(3))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.periodo").exists())
                .andExpect(jsonPath("$.errores.fecha").exists());
    }

    @Test
    @DisplayName("El tablero suma el plan de cada empresa activa al MRR")
    void tablero() throws Exception {
        String antes = getJson("/api/admin/dashboard");
        double mrrAntes = numero(antes, "$.mrr");
        long empresasAntes = JsonPath.<Number>read(antes, "$.empresas").longValue();

        crearEmpresa("bodega", idDe("planes", "basico"));

        String despues = getJson("/api/admin/dashboard");
        assertThat(JsonPath.<Number>read(despues, "$.empresas").longValue()).isEqualTo(empresasAntes + 1);
        // El plan Básico cuesta S/ 49 al mes.
        assertThat(numero(despues, "$.mrr") - mrrAntes).isCloseTo(49.0, within(0.001));
        assertThat(JsonPath.<List<Object>>read(despues, "$.porPlan")).isNotEmpty();
        assertThat(JsonPath.<List<Object>>read(despues, "$.recientes")).isNotEmpty();
    }
}
