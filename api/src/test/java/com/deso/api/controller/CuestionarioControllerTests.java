package com.deso.api.controller;

import com.deso.api.dao.ConsultorDAO;
import com.deso.api.model.entity.Consultor;
import com.deso.api.security.EmisorTokens;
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
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prueba de punta a punta del CU 26 por HTTP: el consultor genera la evaluación (CU 25) y el
 * candidato, con su sesión, acepta las instrucciones, responde los bloques y lo finaliza.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:cuestionario-controller-tests",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "logging.file.name=target/cuestionario-controller-tests.log",
        "cuestionario.preguntas-por-bloque=2"
})
class CuestionarioControllerTests {

    private static final HttpClient CLIENTE = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @LocalServerPort
    private int puerto;

    @Autowired
    private ConsultorDAO consultorDAO;

    @Autowired
    private EmisorTokens emisorTokens;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper json;

    private String tokenConsultor;

    @BeforeEach
    void setUp() {
        // puesto_competencia todavía no tiene entidad, así que Hibernate no la crea en H2.
        jdbc.execute("""
                create table if not exists puesto_competencia (
                    puesto_id bigint not null,
                    competencia_id bigint not null,
                    ponderacion_minima decimal(4, 2) not null,
                    primary key (puesto_id, competencia_id))
                """);
        limpiarBase();

        Consultor consultor = consultorDAO.guardar(new Consultor(
                null, "consultor_cu26", "Ana", "Gómez", "cu26@capitalhumano.test", true,
                LocalDateTime.of(2026, 4, 1, 9, 0)));
        tokenConsultor = emisorTokens.emitirAccess(
                String.valueOf(consultor.getId()), "CONSULTOR", Instant.now().plusSeconds(300));

        jdbc.update("insert into puesto (id, codigo, nombre, descripcion, empresa, eliminado) values (1, 'PUESTO-01', 'Analista Funcional', null, 'Acme', false)");
        jdbc.update("insert into competencia (id, codigo, nombre, descripcion, tipo, eliminada) values (1, 'COMP-01', 'Liderazgo', null, 'ACTITUDINAL', false)");
        jdbc.update("insert into puesto_competencia (puesto_id, competencia_id, ponderacion_minima) values (1, 1, 6.00)");
        jdbc.update("insert into factor (id, competencia_id, codigo, nombre, orden, descripcion, eliminado) values (1, 1, 'FAC-01', 'Visión', 1, null, false), (2, 1, 'FAC-02', 'Delegación', 2, null, false)");
        jdbc.update("insert into opcion_respuesta (id, nombre, descripcion, eliminada) values (1, 'Verdadero/Falso', 'VF', false)");
        jdbc.update("insert into item_opcion (id, opcion_respuesta_id, orden, descripcion) values (1, 1, 1, 'Verdadero'), (2, 1, 2, 'Falso')");
        insertarPregunta(1, 1, "10", "0");
        insertarPregunta(2, 1, "8", "2");
        insertarPregunta(3, 2, "6", "4");
        insertarPregunta(4, 2, "4", "6");
        jdbc.update("""
                insert into candidato (id, nro_candidato, apellido, nombre, tipo_documento, nro_documento,
                    fecha_nacimiento, genero, nacionalidad, email, escolaridad, eliminado)
                values (10, 10, 'Pérez', 'Juan', 'DNI', '40123456', DATE '1990-01-01', 'M', 'Argentina', 'c@test', 'Universitario', false),
                       (20, 20, 'López', 'María', 'DNI', '40999888', DATE '1991-01-01', 'F', 'Argentina', 'd@test', 'Universitario', false)
                """);
    }

    @AfterEach
    void limpiarBase() {
        for (String tabla : List.of("resultado_factor", "resultado_competencia", "respuesta_candidato",
                "opcion_cuestionario", "pregunta_cuestionario", "bloque_cuestionario",
                "modelo_opcion", "modelo_pregunta", "modelo_factor", "modelo_competencia",
                "modelo_evaluacion", "cuestionario", "evaluacion", "pregunta_item_opcion", "pregunta", "item_opcion",
                "opcion_respuesta", "puesto_competencia", "factor", "competencia", "puesto", "candidato", "consultor")) {
            jdbc.update("delete from " + tabla);
        }
    }

    @Test
    void elCandidatoCompletaSuCuestionarioBloquePorBloqueYQuedanLosPuntajes() throws Exception {
        long cuestionarioId = generarEvaluacionYDevolverCuestionarioDe(10);
        String token = tokenCandidato(cuestionarioId);

        // Paso 1: instrucciones del cuestionario de la sesión.
        HttpResponse<String> actual = get("/actual", token);
        assertThat(actual.statusCode()).isEqualTo(200);
        JsonNode cuestionario = json.readTree(actual.body());
        assertThat(cuestionario.path("id").asLong()).isEqualTo(cuestionarioId);
        assertThat(cuestionario.path("estado").asString()).isEqualTo("ACTIVO");
        assertThat(cuestionario.path("puesto").asString()).isEqualTo("Analista Funcional");
        assertThat(cuestionario.path("instrucciones").asString()).isNotBlank();

        // Sin aceptar las instrucciones no hay bloque.
        assertThat(get("/" + cuestionarioId + "/bloque-actual", token).statusCode()).isEqualTo(422);

        // Pasos 2 y 3: 2 preguntas por factor, 2 por bloque.
        JsonNode iniciado = json.readTree(post("/" + cuestionarioId + "/iniciar", null, token).body());
        assertThat(iniciado.path("estado").asString()).isEqualTo("EN_PROCESO");
        assertThat(iniciado.path("totalBloques").asInt()).isEqualTo(2);
        assertThat(contar("pregunta_cuestionario")).isEqualTo(4);
        assertThat(contar("opcion_cuestionario")).isEqualTo(8);

        // Paso 4 y flujo 6.A: una pregunta sin responder se informa y no se guarda nada.
        JsonNode bloque = json.readTree(get("/" + cuestionarioId + "/bloque-actual", token).body());
        assertThat(bloque.path("numero").asInt()).isEqualTo(1);
        assertThat(bloque.path("ultimo").asBoolean()).isFalse();
        assertThat(bloque.path("preguntas")).hasSize(2);
        assertThat(bloque.path("preguntas").get(0).path("opciones").get(0).has("ponderacion")).isFalse();
        JsonNode primera = bloque.path("preguntas").get(0);
        String incompleto = "{\"bloqueId\":" + bloque.path("id").asLong() + ",\"respuestas\":[{\"preguntaCuestionarioId\":"
                + primera.path("preguntaCuestionarioId").asLong() + ",\"opcionCuestionarioId\":"
                + primera.path("opciones").get(0).path("opcionCuestionarioId").asLong() + "}]}";
        HttpResponse<String> rechazado = post("/" + cuestionarioId + "/bloque", incompleto, token);
        assertThat(rechazado.statusCode()).isEqualTo(422);
        String segundaId = String.valueOf(bloque.path("preguntas").get(1).path("preguntaCuestionarioId").asLong());
        assertThat(json.readTree(rechazado.body()).path("erroresValidacion").path(segundaId).asString())
                .isEqualTo("La pregunta 2 no ha sido respondida.");
        assertThat(contar("respuesta_candidato")).isZero();

        // Pasos 5 a 8: se responde "Verdadero" en todo; el último bloque finaliza.
        JsonNode resultado = json.readTree(post("/" + cuestionarioId + "/bloque", responderVerdadero(bloque), token).body());
        assertThat(resultado.path("estado").asString()).isEqualTo("EN_PROCESO");
        assertThat(resultado.path("bloqueActual").asInt()).isEqualTo(2);
        JsonNode ultimo = json.readTree(get("/" + cuestionarioId + "/bloque-actual", token).body());
        assertThat(ultimo.path("ultimo").asBoolean()).isTrue();
        // Un bloque ya completado no se puede volver a enviar.
        assertThat(post("/" + cuestionarioId + "/bloque", responderVerdadero(bloque), token).statusCode()).isEqualTo(422);

        resultado = json.readTree(post("/" + cuestionarioId + "/bloque", responderVerdadero(ultimo), token).body());
        assertThat(resultado.path("estado").asString()).isEqualTo("COMPLETO");
        assertThat(resultado.path("mensaje").asString()).isEqualTo("El Cuestionario ha sido completado con éxito.");

        // Visión = (10 + 8) / 2 = 9; Delegación = (6 + 4) / 2 = 5; Liderazgo = 7; total = 7.
        assertThat(contar("respuesta_candidato")).isEqualTo(4);
        assertThat(jdbc.queryForList("select puntaje_obtenido from resultado_factor order by puntaje_obtenido", BigDecimal.class))
                .extracting(BigDecimal::toPlainString).containsExactly("5.00", "9.00");
        assertThat(jdbc.queryForObject("select puntaje_obtenido from resultado_competencia", BigDecimal.class))
                .isEqualByComparingTo("7.00");
        assertThat(jdbc.queryForMap("select estado, puntaje_total, fecha_fin from cuestionario where id = ?", cuestionarioId))
                .satisfies(fila -> {
                    assertThat(fila.get("ESTADO")).isEqualTo("COMPLETO");
                    assertThat((BigDecimal) fila.get("PUNTAJE_TOTAL")).isEqualByComparingTo("7.00");
                    assertThat(fila.get("FECHA_FIN")).isNotNull();
                });

        // Finalizar es idempotente.
        HttpResponse<String> finalizado = post("/" + cuestionarioId + "/finalizar", null, token);
        assertThat(finalizado.statusCode()).isEqualTo(200);
        assertThat(json.readTree(finalizado.body()).path("estado").asString()).isEqualTo("COMPLETO");
    }

    @Test
    void soloElCandidatoDeLaSesionPuedeUsarSuCuestionario() throws Exception {
        long propio = generarEvaluacionYDevolverCuestionarioDe(10);
        long ajeno = jdbc.queryForObject("select id from cuestionario where candidato_id = 20", Long.class);
        String token = tokenCandidato(propio);

        assertThat(get("/actual", null).statusCode()).isEqualTo(401);
        assertThat(get("/actual", "token-invalido").statusCode()).isEqualTo(401);
        assertThat(get("/actual", tokenConsultor).statusCode()).isEqualTo(403);
        assertThat(post("/" + propio + "/iniciar", null, tokenConsultor).statusCode()).isEqualTo(403);
        assertThat(post("/" + ajeno + "/iniciar", null, token).statusCode()).isEqualTo(403);
        assertThat(get("/" + ajeno + "/bloque-actual", token).statusCode()).isEqualTo(403);
        assertThat(post("/" + ajeno + "/finalizar", null, token).statusCode()).isEqualTo(403);
        assertThat(jdbc.queryForObject("select estado from cuestionario where id = ?", String.class, ajeno))
                .isEqualTo("ACTIVO");

        assertThat(post("/0/iniciar", null, token).statusCode()).isEqualTo(400);
        assertThat(post("/" + propio + "/bloque", "{\"respuestas\":[]}", token).statusCode()).isEqualTo(400);
        assertThat(post("/" + propio + "/finalizar", null, token).statusCode()).isEqualTo(422);
    }

    @Test
    void conElTiempoActivoVencidoQuedaSinContestar() throws Exception {
        long cuestionarioId = generarEvaluacionYDevolverCuestionarioDe(10);
        jdbc.update("update cuestionario set fecha_generacion = ? where id = ?",
                LocalDateTime.now().minusDays(3), cuestionarioId);

        JsonNode actual = json.readTree(get("/actual", tokenCandidato(cuestionarioId)).body());

        assertThat(actual.path("estado").asString()).isEqualTo("SIN_CONTESTAR");
        assertThat(actual.path("mensaje").asString()).contains("Sin Contestar");
        assertThat(jdbc.queryForObject("select estado from cuestionario where id = ?", String.class, cuestionarioId))
                .isEqualTo("SIN_CONTESTAR");
        assertThat(post("/" + cuestionarioId + "/iniciar", null, tokenCandidato(cuestionarioId)).statusCode())
                .isEqualTo(422);
    }

    // ---------------------------------------------------------------------------------------

    private long generarEvaluacionYDevolverCuestionarioDe(long candidatoId) throws Exception {
        HttpResponse<String> creada = CLIENTE.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + puerto + "/api/evaluaciones"))
                .header("Cookie", AuthController.COOKIE_ACCESS + "=" + tokenConsultor)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"puestoId":1,"claves":[
                          {"candidatoId":10,"claveIngreso":"CU26AB23"},
                          {"candidatoId":20,"claveIngreso":"CU26CD45"}]}
                        """))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(creada.statusCode()).isEqualTo(201);
        return jdbc.queryForObject("select id from cuestionario where candidato_id = ?", Long.class, candidatoId);
    }

    private String tokenCandidato(long cuestionarioId) {
        return emisorTokens.emitirAccess(String.valueOf(cuestionarioId), "CANDIDATO", Instant.now().plusSeconds(300));
    }

    private String responderVerdadero(JsonNode bloque) {
        List<String> respuestas = new ArrayList<>();
        for (JsonNode pregunta : bloque.path("preguntas")) {
            for (JsonNode opcion : pregunta.path("opciones")) {
                if (opcion.path("descripcion").asString().equals("Verdadero")) {
                    respuestas.add("{\"preguntaCuestionarioId\":" + pregunta.path("preguntaCuestionarioId").asLong()
                            + ",\"opcionCuestionarioId\":" + opcion.path("opcionCuestionarioId").asLong() + "}");
                }
            }
        }
        return "{\"bloqueId\":" + bloque.path("id").asLong() + ",\"respuestas\":[" + String.join(",", respuestas) + "]}";
    }

    private void insertarPregunta(long id, long factorId, String ponderacionVerdadero, String ponderacionFalso) {
        jdbc.update("""
                insert into pregunta (id, factor_id, opcion_respuesta_id, nombre, enunciado, descripcion, activa, eliminada)
                values (?, ?, 1, ?, ?, null, true, false)
                """, id, factorId, "P" + id, "Enunciado " + id);
        jdbc.update("insert into pregunta_item_opcion (pregunta_id, item_opcion_id, ponderacion) values (?, 1, ?), (?, 2, ?)",
                id, new BigDecimal(ponderacionVerdadero), id, new BigDecimal(ponderacionFalso));
    }

    private int contar(String tabla) {
        Integer cantidad = jdbc.queryForObject("select count(*) from " + tabla, Integer.class);
        return cantidad == null ? 0 : cantidad;
    }

    private HttpRequest.Builder request(String sufijo, String accessToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + puerto + "/api/cuestionarios" + sufijo))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (accessToken != null) {
            builder.header("Cookie", AuthController.COOKIE_ACCESS + "=" + accessToken);
        }
        return builder;
    }

    private HttpResponse<String> get(String sufijo, String accessToken) throws Exception {
        return CLIENTE.send(request(sufijo, accessToken).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String sufijo, String cuerpoJson, String accessToken) throws Exception {
        HttpRequest.Builder builder = request(sufijo, accessToken);
        if (cuerpoJson == null) {
            builder.POST(HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpoJson, StandardCharsets.UTF_8));
        }
        return CLIENTE.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
