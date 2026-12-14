package com.deso.api.controller;

import com.deso.api.dao.CompetenciaDAO;
import com.deso.api.dao.ConsultorDAO;
import com.deso.api.dao.FactorDAO;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Consultor;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.enums.TipoCompetencia;
import com.deso.api.security.EmisorTokens;
import com.deso.api.exception.GeneracionIaNoDisponibleException;
import com.deso.api.service.GestorAutenticacion;
import com.deso.api.service.ia.GeneradorPreguntas;
import com.deso.api.service.ia.PreguntaGenerada;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:preguntas-controller-tests",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "logging.file.name=target/preguntas-controller-tests.log"
})
class PreguntaControllerTests {

    private static final HttpClient CLIENTE = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @LocalServerPort
    private int puerto;

    @Autowired
    private CompetenciaDAO competenciaDAO;

    @Autowired
    private FactorDAO factorDAO;

    @Autowired
    private ConsultorDAO consultorDAO;

    @Autowired
    private EmisorTokens emisorTokens;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper json;

    /** Reemplaza a Ollama: los tests no dependen de un modelo de lenguaje en ejecución. */
    @MockitoBean
    private GeneradorPreguntas generadorPreguntas;

    private Competencia competencia;
    private Factor factor;
    private Long opcionRespuestaId;
    private Long itemVerdaderoId;
    private Long itemFalsoId;

    @BeforeEach
    void setUp() {
        limpiarBase();
        competencia = competenciaDAO.guardar(
                new Competencia(null, "COMP-01", "Gestión de proyectos", null, TipoCompetencia.TECNICA, false));
        factor = factorDAO.guardar(
                new Factor(null, competencia, "FAC-01", "Alcance", 1, null, false));

        jdbc.update("INSERT INTO opcion_respuesta (nombre, descripcion, eliminada) VALUES ('VERDADERO_FALSO', 'V/F', FALSE)");
        opcionRespuestaId = jdbc.queryForObject("SELECT id FROM opcion_respuesta WHERE nombre = 'VERDADERO_FALSO'", Long.class);

        jdbc.update("INSERT INTO item_opcion (opcion_respuesta_id, orden, descripcion) VALUES (?, 1, 'Verdadero')", opcionRespuestaId);
        jdbc.update("INSERT INTO item_opcion (opcion_respuesta_id, orden, descripcion) VALUES (?, 2, 'Falso')", opcionRespuestaId);
        itemVerdaderoId = jdbc.queryForObject("SELECT id FROM item_opcion WHERE descripcion = 'Verdadero'", Long.class);
        itemFalsoId = jdbc.queryForObject("SELECT id FROM item_opcion WHERE descripcion = 'Falso'", Long.class);
    }

    @AfterEach
    void limpiarBase() {
        jdbc.update("delete from registro_auditoria");
        jdbc.update("delete from pregunta_item_opcion");
        jdbc.update("delete from pregunta");
        jdbc.update("delete from item_opcion");
        jdbc.update("delete from opcion_respuesta");
        jdbc.update("delete from factor");
        jdbc.update("delete from competencia");
        jdbc.update("delete from consultor");
    }

    // ---------------------------------------------------------------- CU 21: alta

    @Test
    void postCreaPreguntaConPonderacionesYDevuelve201ConLocation() throws Exception {
        HttpResponse<String> response = enviar("POST", "", payloadValido("WBS y Alcance", "¿La WBS define el alcance?"));

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode nodo = json.readTree(response.body());
        long id = nodo.path("id").asLong();
        assertThat(id).isPositive();
        assertThat(response.headers().firstValue("Location")).hasValue("/api/preguntas/" + id);
        assertThat(nodo.path("nombre").asString()).isEqualTo("WBS y Alcance");
        assertThat(nodo.path("activa").asBoolean()).isTrue();

        Long cantPonderaciones = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pregunta_item_opcion WHERE pregunta_id = ?", Long.class, id);
        assertThat(cantPonderaciones).isEqualTo(2L);
    }

    @Test
    void postDevuelve400SiFaltanCamposObligatorios() throws Exception {
        HttpResponse<String> response = enviar("POST", "", """
                {"factorId": null, "opcionRespuestaId": null, "nombre": "", "enunciado": "", "ponderaciones": []}
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        JsonNode errores = json.readTree(response.body()).path("erroresValidacion");
        assertThat(errores.has("factorId")).isTrue();
        assertThat(errores.has("opcionRespuestaId")).isTrue();
        assertThat(errores.has("nombre")).isTrue();
        assertThat(errores.has("enunciado")).isTrue();
        assertThat(errores.has("ponderaciones")).isTrue();
    }

    @Test
    void postDevuelve400SiFaltaPonderacionDeAlgunItem() throws Exception {
        String body = """
                {
                    "factorId": %d,
                    "opcionRespuestaId": %d,
                    "nombre": "Pregunta Incompleta",
                    "enunciado": "¿Falta un ítem?",
                    "ponderaciones": [
                        {"itemOpcionId": %d, "ponderacion": 10.0}
                    ]
                }
                """.formatted(factor.getId(), opcionRespuestaId, itemVerdaderoId);

        assertThat(enviar("POST", "", body).statusCode()).isEqualTo(400);
    }

    @Test
    void postDevuelve400SiLasPonderacionesNoSumanDiez() throws Exception {
        String body = payloadValido("P1", "E1").replace("\"ponderacion\": 10.0", "\"ponderacion\": 9.5");

        HttpResponse<String> response = enviar("POST", "", body);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json.readTree(response.body()).path("message").asString())
                .contains("La sumatoria de puntajes no es exactamente 10");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pregunta", Long.class)).isZero();
    }

    @Test
    void postDevuelve400SiUnaPonderacionTieneItemNoPositivoOValorNegativo() throws Exception {
        String itemNoPositivo = payloadValido("P1", "E1").replace("\"itemOpcionId\": " + itemFalsoId, "\"itemOpcionId\": 0");
        assertThat(enviar("POST", "", itemNoPositivo).statusCode()).isEqualTo(400);

        String valorNegativo = payloadValido("P2", "E2").replace("\"ponderacion\": 0.0", "\"ponderacion\": -1.0");
        assertThat(enviar("POST", "", valorNegativo).statusCode()).isEqualTo(400);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pregunta", Long.class)).isZero();
    }

    @Test
    void postDevuelve409SiNombreOEnunciadoYaExistenEnElMismoFactor() throws Exception {
        assertThat(enviar("POST", "", payloadValido("WBS", "¿Qué es WBS?")).statusCode()).isEqualTo(201);

        assertThat(enviar("POST", "", payloadValido("wbs", "¿Otro enunciado?")).statusCode()).isEqualTo(409);
        assertThat(enviar("POST", "", payloadValido("Otro nombre", "¿qué es wbs?")).statusCode()).isEqualTo(409);
    }

    @Test
    void postDevuelve404SiFactorOOpcionNoExisten() throws Exception {
        String sinFactor = payloadValido("P1", "E1").replace("\"factorId\": " + factor.getId(), "\"factorId\": 9999");
        assertThat(enviar("POST", "", sinFactor).statusCode()).isEqualTo(404);

        String sinOpcion = payloadValido("P2", "E2").replace("\"opcionRespuestaId\": " + opcionRespuestaId, "\"opcionRespuestaId\": 9999");
        assertThat(enviar("POST", "", sinOpcion).statusCode()).isEqualTo(404);
    }

    @Test
    void postConActivaFalseCreaLaPreguntaInactiva() throws Exception {
        HttpResponse<String> response = enviar("POST", "", conCampo(payloadValido("WBS", "¿Qué es WBS?"), "\"activa\": false"));

        assertThat(response.statusCode()).isEqualTo(201);
        long id = json.readTree(response.body()).path("id").asLong();
        assertThat(json.readTree(response.body()).path("activa").asBoolean()).isFalse();
        assertThat(jdbc.queryForObject("SELECT activa FROM pregunta WHERE id = ?", Boolean.class, id)).isFalse();
    }

    @Test
    void postDevuelve400SiLaDescripcionSuperaLos200Caracteres() throws Exception {
        String body = payloadValido("WBS", "¿Qué es WBS?")
                .replace("Descripción de prueba", "x".repeat(201));

        HttpResponse<String> response = enviar("POST", "", body);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json.readTree(response.body()).path("erroresValidacion").has("descripcion")).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pregunta", Long.class)).isZero();
    }

    // ---------------------------------------------------------------- CU 21: [GENERAR CON IA]

    @Test
    void postBorradorDevuelveLaPreguntaGeneradaSinGuardarlaYConPonderacionesQueSumanDiez() throws Exception {
        when(generadorPreguntas.generar(any())).thenReturn(new PreguntaGenerada(
                "Alcance del proyecto", "¿La WBS descompone el alcance en entregables?", "Mide la noción de WBS.",
                Map.of("Verdadero", new BigDecimal("3"), "Falso", new BigDecimal("1"))));

        HttpResponse<String> response = enviar("POST", "/borrador", solicitudBorrador(), tokenConsultor());

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode nodo = json.readTree(response.body());
        assertThat(nodo.path("id").isNull()).isTrue();
        assertThat(nodo.path("factorId").asLong()).isEqualTo(factor.getId());
        assertThat(nodo.path("competenciaId").asLong()).isEqualTo(competencia.getId());
        assertThat(nodo.path("opcionRespuestaId").asLong()).isEqualTo(opcionRespuestaId);
        assertThat(nodo.path("nombre").asString()).isEqualTo("Alcance del proyecto");
        JsonNode ponderaciones = nodo.path("ponderaciones");
        assertThat(ponderaciones.get(0).path("itemOpcionId").asLong()).isEqualTo(itemVerdaderoId);
        assertThat(ponderaciones.get(0).path("ponderacion").decimalValue()).isEqualByComparingTo("7.5");
        assertThat(ponderaciones.get(1).path("ponderacion").decimalValue()).isEqualByComparingTo("2.5");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pregunta", Long.class)).isZero();
    }

    @Test
    void postBorradorSinSesionDevuelve401SinLlamarAlModelo() throws Exception {
        assertThat(enviar("POST", "/borrador", solicitudBorrador()).statusCode()).isEqualTo(401);
        verifyNoInteractions(generadorPreguntas);
    }

    @Test
    void postBorradorDevuelve400SiFaltanFactorUOpcion() throws Exception {
        HttpResponse<String> response = enviar("POST", "/borrador", "{}", tokenConsultor());

        assertThat(response.statusCode()).isEqualTo(400);
        JsonNode errores = json.readTree(response.body()).path("erroresValidacion");
        assertThat(errores.has("factorId")).isTrue();
        assertThat(errores.has("opcionRespuestaId")).isTrue();
    }

    @Test
    void postBorradorDevuelve404SiElFactorNoExiste() throws Exception {
        String body = solicitudBorrador().replace("\"factorId\": " + factor.getId(), "\"factorId\": 9999");
        assertThat(enviar("POST", "/borrador", body, tokenConsultor()).statusCode()).isEqualTo(404);
        verifyNoInteractions(generadorPreguntas);
    }

    @Test
    void postBorradorDevuelve503SiElModeloNoEstaDisponible() throws Exception {
        when(generadorPreguntas.generar(any())).thenThrow(
                new GeneracionIaNoDisponibleException("No se pudo conectar con el modelo de lenguaje.", null));

        HttpResponse<String> response = enviar("POST", "/borrador", solicitudBorrador(), tokenConsultor());

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(json.readTree(response.body()).path("message").asString())
                .contains("No se pudo conectar con el modelo");
    }

    @Test
    void postBorradorDevuelve422SiElModeloNoCumpleLasReglasEnNingunIntento() throws Exception {
        when(generadorPreguntas.generar(any())).thenReturn(
                new PreguntaGenerada("", "", null, Map.of()));

        assertThat(enviar("POST", "/borrador", solicitudBorrador(), tokenConsultor()).statusCode()).isEqualTo(422);
    }

    // ---------------------------------------------------------------- CU 20: listado y detalle

    @Test
    void getListarFiltraPorCompetenciaFactorYNombre() throws Exception {
        assertThat(enviar("POST", "", payloadValido("WBS y Alcance", "¿Define alcance?")).statusCode()).isEqualTo(201);
        assertThat(enviar("POST", "", payloadValido("Línea Base", "¿Requiere línea base?")).statusCode()).isEqualTo(201);

        HttpResponse<String> response = enviar(
                "GET", "?competenciaId=" + competencia.getId() + "&factorId=" + factor.getId() + "&nombre=wbs", null);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode nodo = json.readTree(response.body());
        assertThat(nodo.isArray()).isTrue();
        assertThat(nodo.size()).isEqualTo(1);
        assertThat(nodo.get(0).path("nombre").asString()).isEqualTo("WBS y Alcance");
        assertThat(nodo.get(0).path("nombreFactor").asString()).isEqualTo("Alcance");
        assertThat(nodo.get(0).path("nombreCompetencia").asString()).isEqualTo("Gestión de proyectos");
    }

    @Test
    void getPorIdDevuelveLaPreguntaO404() throws Exception {
        long id = crear("WBS", "¿Enunciado?");

        HttpResponse<String> ok = enviar("GET", "/" + id, null);
        assertThat(ok.statusCode()).isEqualTo(200);
        JsonNode nodo = json.readTree(ok.body());
        assertThat(nodo.path("nombre").asString()).isEqualTo("WBS");
        assertThat(nodo.path("competenciaId").asLong()).isEqualTo(competencia.getId());
        assertThat(nodo.path("factorId").asLong()).isEqualTo(factor.getId());
        JsonNode ponderaciones = nodo.path("ponderaciones");
        assertThat(ponderaciones.size()).isEqualTo(2);
        assertThat(ponderaciones.get(0).path("itemOpcionId").asLong()).isEqualTo(itemVerdaderoId);
        assertThat(ponderaciones.get(0).path("ponderacion").decimalValue()).isEqualByComparingTo("10");
        assertThat(ponderaciones.get(1).path("itemOpcionId").asLong()).isEqualTo(itemFalsoId);
        assertThat(ponderaciones.get(1).path("ponderacion").decimalValue()).isEqualByComparingTo("0");

        assertThat(enviar("GET", "/9999", null).statusCode()).isEqualTo(404);
    }

    // ---------------------------------------------------------------- CU 22: modificación

    @Test
    void putModificaDatosSinPasarAMayusculasYReemplazaPonderacionesConservandoElFactor() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");

        HttpResponse<String> response = enviar("PUT", "/" + id,
                payloadModificacion("wbs actualizada", "¿qué define la wbs?", "7.5", "2.5"));

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode nodo = json.readTree(response.body());
        assertThat(nodo.path("id").asLong()).isEqualTo(id);
        assertThat(nodo.path("nombre").asString()).isEqualTo("wbs actualizada");
        assertThat(nodo.path("enunciado").asString()).isEqualTo("¿qué define la wbs?");
        assertThat(nodo.path("factorId").asLong()).isEqualTo(factor.getId());

        Map<String, Object> fila = jdbc.queryForMap("SELECT nombre, factor_id FROM pregunta WHERE id = ?", id);
        assertThat(fila.get("NOMBRE")).isEqualTo("wbs actualizada");
        assertThat(((Number) fila.get("FACTOR_ID")).longValue()).isEqualTo(factor.getId());

        assertThat(ponderacionEnBase(id, itemVerdaderoId)).isEqualByComparingTo("7.5");
        assertThat(ponderacionEnBase(id, itemFalsoId)).isEqualByComparingTo("2.5");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM pregunta_item_opcion WHERE pregunta_id = ?", Long.class, id)).isEqualTo(2L);
    }

    @Test
    void putConOtraOpcionDeRespuestaBorraLasPonderacionesAnterioresYCreaLasNuevas() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");
        jdbc.update("INSERT INTO opcion_respuesta (nombre, descripcion, eliminada) VALUES ('ESCALA', 'Escala', FALSE)");
        Long escalaId = jdbc.queryForObject("SELECT id FROM opcion_respuesta WHERE nombre = 'ESCALA'", Long.class);
        jdbc.update("INSERT INTO item_opcion (opcion_respuesta_id, orden, descripcion) VALUES (?, 1, 'Nunca')", escalaId);
        jdbc.update("INSERT INTO item_opcion (opcion_respuesta_id, orden, descripcion) VALUES (?, 2, 'A veces')", escalaId);
        jdbc.update("INSERT INTO item_opcion (opcion_respuesta_id, orden, descripcion) VALUES (?, 3, 'Siempre')", escalaId);
        Long nunca = jdbc.queryForObject("SELECT id FROM item_opcion WHERE descripcion = 'Nunca'", Long.class);
        Long aVeces = jdbc.queryForObject("SELECT id FROM item_opcion WHERE descripcion = 'A veces'", Long.class);
        Long siempre = jdbc.queryForObject("SELECT id FROM item_opcion WHERE descripcion = 'Siempre'", Long.class);

        // Sin factorId: en la modificación no es obligatorio (el factor queda fijo).
        HttpResponse<String> response = enviar("PUT", "/" + id, """
                {
                    "opcionRespuestaId": %d,
                    "nombre": "WBS",
                    "enunciado": "¿Qué es WBS?",
                    "ponderaciones": [
                        {"itemOpcionId": %d, "ponderacion": 0},
                        {"itemOpcionId": %d, "ponderacion": 4},
                        {"itemOpcionId": %d, "ponderacion": 6}
                    ]
                }
                """.formatted(escalaId, nunca, aVeces, siempre));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM pregunta_item_opcion WHERE pregunta_id = ?", Long.class, id)).isEqualTo(3L);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM pregunta_item_opcion WHERE pregunta_id = ? AND item_opcion_id IN (?, ?)",
                Long.class, id, itemVerdaderoId, itemFalsoId)).isZero();
        assertThat(ponderacionEnBase(id, siempre)).isEqualByComparingTo("6");
        assertThat(jdbc.queryForObject("SELECT opcion_respuesta_id FROM pregunta WHERE id = ?", Long.class, id))
                .isEqualTo(escalaId);
    }

    @Test
    void putIgnoraElFactorRecibidoYConservaElOriginal() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");
        Factor otroFactor = factorDAO.guardar(new Factor(null, competencia, "FAC-02", "Costos", 2, null, false));

        String body = payloadModificacion("WBS", "¿Qué es WBS?", "10", "0")
                .replace("\"factorId\": " + factor.getId(), "\"factorId\": " + otroFactor.getId());
        HttpResponse<String> response = enviar("PUT", "/" + id, body);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json.readTree(response.body()).path("factorId").asLong()).isEqualTo(factor.getId());
        assertThat(jdbc.queryForObject("SELECT factor_id FROM pregunta WHERE id = ?", Long.class, id))
                .isEqualTo(factor.getId());
    }

    @Test
    void putPermiteConservarNombreYEnunciadoPropiosAunqueCambienMayusculas() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");

        assertThat(enviar("PUT", "/" + id, payloadModificacion("wbs", "¿qué es wbs?", "10", "0")).statusCode())
                .isEqualTo(200);
    }

    @Test
    void putDevuelve409SiElNombreLoUsaOtraPreguntaDelFactor() throws Exception {
        crear("WBS", "¿Qué es WBS?");
        long otra = crear("Línea base", "¿Qué es la línea base?");

        HttpResponse<String> response = enviar("PUT", "/" + otra,
                payloadModificacion("wbs", "¿Qué es la línea base?", "10", "0"));

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(json.readTree(response.body()).path("erroresValidacion").has("nombre")).isTrue();
    }

    @Test
    void putDevuelve400SiLasPonderacionesNoSumanDiez() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");

        HttpResponse<String> response = enviar("PUT", "/" + id,
                payloadModificacion("WBS", "¿Qué es WBS?", "5", "3"));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(ponderacionEnBase(id, itemVerdaderoId)).isEqualByComparingTo("10");
    }

    @Test
    void putConActivaFalseInactivaYSinActivaConservaElEstado() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");

        HttpResponse<String> inactivar = enviar("PUT", "/" + id,
                conCampo(payloadModificacion("WBS", "¿Qué es WBS?", "10", "0"), "\"activa\": false"));
        assertThat(inactivar.statusCode()).isEqualTo(200);
        assertThat(json.readTree(inactivar.body()).path("activa").asBoolean()).isFalse();
        assertThat(jdbc.queryForObject("SELECT activa FROM pregunta WHERE id = ?", Boolean.class, id)).isFalse();

        HttpResponse<String> sinActiva = enviar("PUT", "/" + id,
                payloadModificacion("WBS", "¿Qué es WBS?", "10", "0"));
        assertThat(sinActiva.statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT activa FROM pregunta WHERE id = ?", Boolean.class, id)).isFalse();

        HttpResponse<String> filtradas = enviar("GET", "?activa=false", null);
        assertThat(json.readTree(filtradas.body()).size()).isEqualTo(1);
    }

    @Test
    void putDevuelve400SiLaDescripcionSuperaLos200Caracteres() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");

        HttpResponse<String> response = enviar("PUT", "/" + id, conCampo(
                payloadModificacion("WBS", "¿Qué es WBS?", "10", "0"), "\"descripcion\": \"" + "x".repeat(201) + "\""));

        assertThat(response.statusCode()).isEqualTo(400);
        // El PUT valida también el @PathVariable: Spring lanza HandlerMethodValidationException y los
        // errores salen agrupados por parámetro, no por campo; se verifica el mensaje.
        assertThat(response.body()).contains("La descripción no puede superar los 200 caracteres.");
        assertThat(jdbc.queryForObject("SELECT descripcion FROM pregunta WHERE id = ?", String.class, id))
                .isEqualTo("Descripción de prueba");
    }

    @Test
    void putDevuelve404SiLaPreguntaNoExiste() throws Exception {
        assertThat(enviar("PUT", "/9999", payloadModificacion("X", "Y", "10", "0")).statusCode()).isEqualTo(404);
    }

    // ---------------------------------------------------------------- CU 23: baja

    @Test
    void deleteDaDeBajaLogicaYRegistraAuditoria() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");
        Consultor consultor = consultorDAO.guardar(new Consultor(
                null, "consultor_cu23", "Ana", "Gómez", "cu23@capitalhumano.test", true,
                LocalDateTime.of(2026, 4, 1, 9, 0)));
        String token = emisorTokens.emitirAccess(
                String.valueOf(consultor.getId()), GestorAutenticacion.ROL_CONSULTOR, Instant.now().plusSeconds(300));

        assertThat(enviar("DELETE", "/" + id, null, token).statusCode()).isEqualTo(204);

        Map<String, Object> fila = jdbc.queryForMap("SELECT activa, eliminada FROM pregunta WHERE id = ?", id);
        assertThat(fila.get("ELIMINADA")).isEqualTo(true);
        assertThat(fila.get("ACTIVA")).isEqualTo(false);

        Map<String, Object> auditoria = jdbc.queryForMap(
                "select consultor_id, accion, entidad, entidad_id from registro_auditoria");
        assertThat(((Number) auditoria.get("CONSULTOR_ID")).longValue()).isEqualTo(consultor.getId());
        assertThat(auditoria.get("ACCION")).isEqualTo("BAJA");
        assertThat(auditoria.get("ENTIDAD")).isEqualTo("PREGUNTA");
        assertThat(((Number) auditoria.get("ENTIDAD_ID")).longValue()).isEqualTo(id);

        assertThat(enviar("GET", "/" + id, null).statusCode()).isEqualTo(404);
        assertThat(json.readTree(enviar("GET", "", null).body()).size()).isZero();
    }

    @Test
    void deleteSinSesionDevuelve401YNoDaDeBaja() throws Exception {
        long id = crear("WBS", "¿Qué es WBS?");

        assertThat(enviar("DELETE", "/" + id, null).statusCode()).isEqualTo(401);
        assertThat(jdbc.queryForObject("SELECT eliminada FROM pregunta WHERE id = ?", Boolean.class, id)).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from registro_auditoria", Integer.class)).isZero();
    }

    private long crear(String nombre, String enunciado) throws Exception {
        HttpResponse<String> creada = enviar("POST", "", payloadValido(nombre, enunciado));
        assertThat(creada.statusCode()).isEqualTo(201);
        return json.readTree(creada.body()).path("id").asLong();
    }

    private BigDecimal ponderacionEnBase(long preguntaId, long itemId) {
        return jdbc.queryForObject(
                "SELECT ponderacion FROM pregunta_item_opcion WHERE pregunta_id = ? AND item_opcion_id = ?",
                BigDecimal.class, preguntaId, itemId);
    }

    private String payloadValido(String nombre, String enunciado) {
        return """
                {
                    "factorId": %d,
                    "opcionRespuestaId": %d,
                    "nombre": "%s",
                    "enunciado": "%s",
                    "descripcion": "Descripción de prueba",
                    "ponderaciones": [
                        {"itemOpcionId": %d, "ponderacion": 10.0},
                        {"itemOpcionId": %d, "ponderacion": 0.0}
                    ]
                }
                """.formatted(factor.getId(), opcionRespuestaId, nombre, enunciado, itemVerdaderoId, itemFalsoId);
    }

    private String payloadModificacion(String nombre, String enunciado, String ponderacionV, String ponderacionF) {
        return """
                {
                    "factorId": %d,
                    "opcionRespuestaId": %d,
                    "nombre": "%s",
                    "enunciado": "%s",
                    "ponderaciones": [
                        {"itemOpcionId": %d, "ponderacion": %s},
                        {"itemOpcionId": %d, "ponderacion": %s}
                    ]
                }
                """.formatted(factor.getId(), opcionRespuestaId, nombre, enunciado,
                itemVerdaderoId, ponderacionV, itemFalsoId, ponderacionF);
    }

    /** Agrega un campo JSON (p. ej. {@code "activa": false}) antes de las ponderaciones. */
    private String conCampo(String payload, String campo) {
        return payload.replace("\"ponderaciones\": [", campo + ",\n    \"ponderaciones\": [");
    }

    private String solicitudBorrador() {
        return """
                {"factorId": %d, "opcionRespuestaId": %d}
                """.formatted(factor.getId(), opcionRespuestaId);
    }

    private String tokenConsultor() {
        Consultor consultor = consultorDAO.guardar(new Consultor(
                null, "consultor_ia", "Ana", "Gómez", "ia@capitalhumano.test", true,
                LocalDateTime.of(2026, 4, 1, 9, 0)));
        return emisorTokens.emitirAccess(
                String.valueOf(consultor.getId()), GestorAutenticacion.ROL_CONSULTOR, Instant.now().plusSeconds(300));
    }

    private HttpResponse<String> enviar(String metodo, String sufijo, String cuerpo) throws Exception {
        return enviar(metodo, sufijo, cuerpo, null);
    }

    private HttpResponse<String> enviar(String metodo, String sufijo, String cuerpo, String accessToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + puerto + "/api/preguntas" + sufijo))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (accessToken != null) {
            builder.header("Cookie", AuthController.COOKIE_ACCESS + "=" + accessToken);
        }
        if (cuerpo == null) {
            builder.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        }
        return CLIENTE.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
