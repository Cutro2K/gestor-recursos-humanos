package com.deso.api.config;

import com.deso.api.service.ServicioCompetencias;
import com.deso.api.service.ServicioPuestos;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifica que Swagger UI y la especificación OpenAPI 3 queden expuestas y documenten
 * los endpoints, esquemas de error y seguridad de todos los controladores del sistema.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.datasource.url=jdbc:h2:mem:openapi-tests",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa", "spring.datasource.password=",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
		"logging.file.name=target/openapi-tests.log"
})
class OpenApiTests {

	private static final HttpClient CLIENTE = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NORMAL)
			.connectTimeout(Duration.ofSeconds(10))
			.build();

	@LocalServerPort
	private int puerto;

	@Autowired
	private JsonMapper json;

	@Autowired
	private ServicioCompetencias servicioCompetencias;

	@Autowired
	private ServicioPuestos servicioPuestos;

	@Test
	void exponeEspecificacionOpenApiConTodosLosControladoresYSeguridad() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/v3/api-docs"))
				.timeout(Duration.ofSeconds(10))
				.GET()
				.build();

		HttpResponse<String> response = CLIENTE.send(request, HttpResponse.BodyHandlers.ofString());

		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode root = json.readTree(response.body());
		assertThat(root.path("openapi").asString()).startsWith("3.");
		assertThat(root.path("info").path("title").asString()).contains("Gestor de Recursos Humanos");
		assertThat(root.path("components").path("securitySchemes").has(OpenApiConfig.ESQUEMA_COOKIE_AUTH)).isTrue();
		assertThat(root.path("components").path("securitySchemes").has(OpenApiConfig.ESQUEMA_COOKIE_REFRESH)).isTrue();
		assertThat(root.path("components").path("schemas").has("ErrorResponseDTO")).isTrue();
		JsonNode errorProps = root.path("components").path("schemas").path("ErrorResponseDTO").path("properties");
		assertThat(errorProps.has("timestamp")).isTrue();
		assertThat(errorProps.has("status")).isTrue();
		assertThat(errorProps.has("error")).isTrue();
		assertThat(errorProps.has("message")).isTrue();
		assertThat(errorProps.has("path")).isTrue();
		assertThat(errorProps.has("erroresValidacion")).isTrue();

		JsonNode paths = root.path("paths");
		assertThat(paths.has("/api/auth/consultor")).isTrue();
		assertThat(paths.has("/api/candidatos")).isTrue();
		assertThat(paths.has("/api/competencias")).isTrue();
		assertThat(paths.has("/api/cuestionarios/actual")).isTrue();
		assertThat(paths.has("/api/evaluaciones")).isTrue();
		assertThat(paths.has("/api/factores")).isTrue();
		assertThat(paths.has("/api/opciones-respuesta")).isTrue();
		assertThat(paths.has("/api/preguntas")).isTrue();
		assertThat(paths.has("/api/puestos")).isTrue();

		assertThat(paths.path("/api/cuestionarios/actual").path("get").path("security").toString())
				.contains(OpenApiConfig.ESQUEMA_COOKIE_AUTH);
		assertThat(paths.path("/api/evaluaciones").path("post").path("security").toString())
				.contains(OpenApiConfig.ESQUEMA_COOKIE_AUTH);
		assertThat(paths.path("/api/preguntas/{id}").path("delete").path("security").toString())
				.contains(OpenApiConfig.ESQUEMA_COOKIE_AUTH);
		assertThat(paths.path("/api/auth/refresco").path("post").path("security").toString())
				.contains(OpenApiConfig.ESQUEMA_COOKIE_REFRESH);

		JsonNode factores200Content = paths.path("/api/factores").path("get").path("responses").path("200").path("content");
		assertThat(factores200Content.has("application/json")).isTrue();
		assertThat(factores200Content.has("*/*")).isFalse();

		JsonNode login200Content = paths.path("/api/auth/consultor").path("post").path("responses").path("200").path("content");
		assertThat(login200Content.has("application/json")).isTrue();
		assertThat(login200Content.has("*/*")).isFalse();

		JsonNode deleteFactorResponses = paths.path("/api/factores/{id}").path("delete").path("responses");
		assertThat(deleteFactorResponses.has("404")).isTrue();
		assertThat(deleteFactorResponses.has("409")).isFalse();
		assertErrorRef(deleteFactorResponses.path("404"));

		assertErrorRef(paths.path("/api/competencias").path("post").path("responses").path("409"));

		JsonNode clavesResponses = paths.path("/api/evaluaciones/{evaluacionId}/claves").path("get").path("responses");
		assertThat(clavesResponses.path("200").path("content").has("application/vnd.ms-excel")).isTrue();
		assertThat(clavesResponses.path("200").path("content").has("application/json")).isFalse();
		assertThat(clavesResponses.path("200").path("content").path("application/vnd.ms-excel")
				.path("schema").path("format").asString()).isEqualTo("binary");
		assertErrorRef(clavesResponses.path("401"));
		assertErrorRef(clavesResponses.path("404"));
		assertThat(clavesResponses.path("401").path("content").has("application/vnd.ms-excel")).isFalse();
		assertThat(clavesResponses.path("404").path("content").has("application/vnd.ms-excel")).isFalse();

		assertThat(paths.path("/api/candidatos/importar").path("post")
				.path("requestBody").path("content").path("multipart/form-data")
				.path("schema").path("properties").path("archivo").path("format").asString())
				.isEqualTo("binary");
	}

	@Test
	void interfacesDeServicioValidadasRechazanEntradaNula() {
		assertThatThrownBy(() -> servicioCompetencias.darDeAlta(null))
				.isInstanceOf(ConstraintViolationException.class);
		assertThatThrownBy(() -> servicioPuestos.darDeAlta(null))
				.isInstanceOf(ConstraintViolationException.class);
	}

	@Test
	void exponeSwaggerUiHtml() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(
				URI.create("http://localhost:" + puerto + "/swagger-ui/index.html"))
				.timeout(Duration.ofSeconds(10))
				.GET()
				.build();

		HttpResponse<String> response = CLIENTE.send(request, HttpResponse.BodyHandlers.ofString());

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("Swagger UI");
	}

	private static void assertErrorRef(JsonNode respuesta) {
		JsonNode content = respuesta.path("content");
		assertThat(content.has("application/json")).isTrue();
		assertThat(content.path("application/json").path("schema").path("$ref").asString())
				.endsWith("/ErrorResponseDTO");
	}
}
