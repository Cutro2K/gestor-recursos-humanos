package com.deso.api.controller;

import com.deso.api.dao.CompetenciaDAO;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.enums.TipoCompetencia;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:cu09-controller-tests",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "logging.file.name=target/cu09-controller-tests.log"
})
class PuestoControllerTests {

    private static final HttpClient CLIENTE = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @LocalServerPort
    private int puerto;

    @Autowired
    private CompetenciaDAO competenciaDAO;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper json;

    private Long liderazgoId;
    private Long javaId;

    @BeforeEach
    void setUp() {
        limpiarBase();
        liderazgoId = competenciaDAO.guardar(
                new Competencia(null, "COMP-01", "Liderazgo", null, TipoCompetencia.ACTITUDINAL, false)).getId();
        javaId = competenciaDAO.guardar(
                new Competencia(null, "COMP-02", "Java", null, TipoCompetencia.TECNICA, false)).getId();
    }

    @AfterEach
    void limpiarBase() {
        jdbc.update("delete from puesto_competencia");
        jdbc.update("delete from puesto");
        jdbc.update("delete from competencia");
    }

    @Test
    void postCreaElPuestoConSusCompetenciasYRetorna201() throws Exception {
        HttpResponse<String> response = post(puesto("pue-01", "Desarrollador",
                competencia(liderazgoId, "6.5") + "," + competencia(javaId, "10")));

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode nodo = json.readTree(response.body());
        long id = nodo.path("id").asLong();
        assertThat(id).isPositive();
        assertThat(response.headers().firstValue("Location")).hasValue("/api/puestos/" + id);
        assertThat(nodo.path("codigo").asString()).isEqualTo("PUE-01");
        assertThat(nodo.path("empresa").asString()).isEqualTo("ACME");
        assertThat(nodo.path("competencias").size()).isEqualTo(2);
        assertThat(nodo.path("competencias").get(0).path("nombre").asString()).isEqualTo("Liderazgo");

        // La relación puesto_competencia se persiste junto con el puesto.
        assertThat(jdbc.queryForList(
                "select ponderacion_minima from puesto_competencia where puesto_id = ? order by competencia_id",
                BigDecimal.class, id))
                .containsExactly(new BigDecimal("6.50"), new BigDecimal("10.00"));
    }

    @Test
    void postFallaCon409YInformaCodigoYNombreDuplicados() throws Exception {
        assertThat(post(puesto("PUE-01", "Desarrollador", competencia(javaId, "5"))).statusCode()).isEqualTo(201);

        HttpResponse<String> response = post(puesto("pue-01", "desarrollador", competencia(javaId, "5")));

        assertThat(response.statusCode()).isEqualTo(409);
        JsonNode errores = json.readTree(response.body()).path("erroresValidacion");
        assertThat(errores.path("codigo").asString()).contains("PUE-01");
        assertThat(errores.path("nombre").asString()).contains("desarrollador");
        assertThat(contarPuestos()).isEqualTo(1);
    }

    @Test
    void postFallaCon400SiFaltanDatosOLaPonderacionEstaFueraDeRango() throws Exception {
        HttpResponse<String> sinDatos = post("""
                {"codigo": "", "nombre": "", "descripcion": "", "empresa": "", "competencias": []}
                """);

        assertThat(sinDatos.statusCode()).isEqualTo(400);
        JsonNode errores = json.readTree(sinDatos.body()).path("erroresValidacion");
        assertThat(errores.has("codigo")).isTrue();
        assertThat(errores.has("nombre")).isTrue();
        assertThat(errores.has("descripcion")).isTrue();
        assertThat(errores.has("empresa")).isTrue();
        assertThat(errores.has("competencias")).isTrue();

        HttpResponse<String> fueraDeRango = post(puesto("PUE-01", "Desarrollador", competencia(javaId, "10.5")));

        assertThat(fueraDeRango.statusCode()).isEqualTo(400);
        assertThat(json.readTree(fueraDeRango.body()).path("erroresValidacion")
                .path("competencias[0].ponderacionMinima").asString()).contains("entre 0 y 10");

        HttpResponse<String> fueraDeRangoTresDigitos = post(puesto("PUE-01", "Desarrollador", competencia(javaId, "100")));
        assertThat(fueraDeRangoTresDigitos.statusCode()).isEqualTo(400);
        assertThat(json.readTree(fueraDeRangoTresDigitos.body()).path("erroresValidacion")
                .path("competencias[0].ponderacionMinima").asString()).contains("entre 0 y 10");

        HttpResponse<String> negativa = post(puesto("PUE-01", "Desarrollador", competencia(javaId, "-2")));
        assertThat(negativa.statusCode()).isEqualTo(400);
        assertThat(json.readTree(negativa.body()).path("erroresValidacion")
                .path("competencias[0].ponderacionMinima").asString()).contains("entre 0 y 10");

        HttpResponse<String> demasiadosDecimales = post(puesto("PUE-01", "Desarrollador", competencia(javaId, "5.125")));
        assertThat(demasiadosDecimales.statusCode()).isEqualTo(400);
        assertThat(json.readTree(demasiadosDecimales.body()).path("erroresValidacion")
                .path("competencias[0].ponderacionMinima").asString()).contains("hasta 2 decimales");
        assertThat(contarPuestos()).isZero();
    }

    @Test
    void postFallaCon400SiUnaCompetenciaSeRepite() throws Exception {
        HttpResponse<String> response = post(puesto("PUE-01", "Desarrollador",
                competencia(javaId, "5") + "," + competencia(javaId, "7")));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json.readTree(response.body()).path("message").asString()).contains("una sola vez");
        assertThat(contarPuestos()).isZero();
    }

    @Test
    void postFallaCon404SiUnaCompetenciaNoExisteYNoGuardaNada() throws Exception {
        HttpResponse<String> response = post(puesto("PUE-01", "Desarrollador",
                competencia(javaId, "5") + "," + competencia(99999L, "7")));

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(json.readTree(response.body()).path("message").asString()).contains("99999");
        assertThat(contarPuestos()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from puesto_competencia", Long.class)).isZero();
    }

    @Test
    void getListarDevuelveLosPuestosActivosConFiltros() throws Exception {
        post(puesto("PUE-01", "Desarrollador Java", competencia(javaId, "8")));
        post(puesto("PUE-02", "Líder Técnico", competencia(liderazgoId, "9")));
        jdbc.update("update puesto set eliminado = true where codigo = 'PUE-02'");
        post(puesto("PUE-03", "Analista", competencia(liderazgoId, "4")));

        JsonNode todos = json.readTree(get("").body());
        assertThat(todos.size()).isEqualTo(2);
        assertThat(todos.get(0).path("codigo").asString()).isEqualTo("PUE-01");
        assertThat(todos.get(0).path("competencias").get(0).path("nombre").asString()).isEqualTo("Java");

        JsonNode filtrados = json.readTree(get("?nombre=java&empresa=acm").body());
        assertThat(filtrados.size()).isEqualTo(1);
        assertThat(filtrados.get(0).path("codigo").asString()).isEqualTo("PUE-01");
    }

    @Test
    void getListarFallaCon400SiUnFiltroEsDemasiadoLargo() throws Exception {
        HttpResponse<String> response = get("?codigo=" + "X".repeat(21));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json.readTree(response.body()).path("erroresValidacion").has("codigo")).isTrue();
    }

    @Test
    void getPorIdDevuelveElPuestoO404() throws Exception {
        long id = json.readTree(post(puesto("PUE-01", "Desarrollador", competencia(javaId, "8"))).body())
                .path("id").asLong();

        HttpResponse<String> ok = get("/" + id);
        assertThat(ok.statusCode()).isEqualTo(200);
        assertThat(json.readTree(ok.body()).path("competencias").size()).isEqualTo(1);

        assertThat(get("/99999").statusCode()).isEqualTo(404);
        assertThat(get("/0").statusCode()).isEqualTo(400);
        assertThat(get("/-1").statusCode()).isEqualTo(400);
    }

    private long contarPuestos() {
        return jdbc.queryForObject("select count(*) from puesto", Long.class);
    }

    private static String puesto(String codigo, String nombre, String competencias) {
        return """
                {
                    "codigo": "%s",
                    "nombre": "%s",
                    "descripcion": "Descripción del puesto.",
                    "empresa": " ACME ",
                    "competencias": [%s]
                }
                """.formatted(codigo, nombre, competencias);
    }

    private static String competencia(Long id, String ponderacion) {
        return "{\"competenciaId\": %d, \"ponderacionMinima\": %s}".formatted(id, ponderacion);
    }

    private HttpResponse<String> post(String body) throws Exception {
        HttpRequest request = request("")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return CLIENTE.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String sufijo) throws Exception {
        return CLIENTE.send(request(sufijo).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String sufijo) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/api/puestos" + sufijo))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
    }
}
