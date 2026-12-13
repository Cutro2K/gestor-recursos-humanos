package com.deso.api.config;

import com.deso.api.dto.ErrorResponseDTO;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocAnnotationsUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración de la especificación OpenAPI 3 y Swagger UI ({@code /swagger-ui/index.html})
 * para documentar todos los endpoints REST del sistema Capit@l Humano.
 */
@Configuration
public class OpenApiConfig {

	/** Nombre del esquema de autenticación por cookie HttpOnly usado en OpenAPI. */
	public static final String ESQUEMA_COOKIE_AUTH = "cookieAuth";

	/** Nombre del esquema de autenticación por cookie de refresco usado en {@code /api/auth/refresco}. */
	public static final String ESQUEMA_COOKIE_REFRESH = "cookieRefreshAuth";

	/**
	 * Define la metadata general y el esquema de seguridad de la API REST expuesta en Swagger.
	 *
	 * @return configuración de {@link OpenAPI} registrada como bean de Spring.
	 */
	@Bean
	public OpenAPI openAPI() {
		return new OpenAPI()
				.info(new Info()
						.title("API — Gestor de Recursos Humanos (Capit@l Humano)")
						.version("1.0.0")
						.description("API REST del Trabajo Práctico de Desarrollo de Software (2026) para la "
								+ "gestión de puestos, competencias, factores, preguntas, opciones de respuesta, "
								+ "evaluación de candidatos, resolución de cuestionarios y emisión de orden de mérito.")
						.contact(new Contact().name("Cátedra Desarrollo de Software — UTN FRSF")))
				.components(new Components()
						.addSecuritySchemes(ESQUEMA_COOKIE_AUTH, new SecurityScheme()
								.type(SecurityScheme.Type.APIKEY)
								.in(SecurityScheme.In.COOKIE)
								.name("access_token")
								.description("Cookie HttpOnly con el access token JWT emitido al iniciar sesión."))
						.addSecuritySchemes(ESQUEMA_COOKIE_REFRESH, new SecurityScheme()
								.type(SecurityScheme.Type.APIKEY)
								.in(SecurityScheme.In.COOKIE)
								.name("refresh_token")
								.description("Cookie HttpOnly con el refresh token rotable emitido al iniciar sesión.")));
	}

	/**
	 * Unifica el esquema de respuesta de todas las respuestas {@code 4xx} y {@code 5xx} en OpenAPI
	 * usando {@link ErrorResponseDTO} en {@code application/json}, reflejando el formato real que
	 * devuelve {@link com.deso.api.exception.GlobalExceptionHandler}.
	 *
	 * @return personalizador de {@link OpenAPI} aplicado al documento generado por Springdoc.
	 */
	@Bean
	public OpenApiCustomizer respuestasErrorOpenApiCustomizer() {
		return openApi -> {
			if (openApi.getPaths() == null) {
				return;
			}
			Components components = openApi.getComponents();
			if (components == null) {
				components = new Components();
				openApi.setComponents(components);
			}
			Schema<?> esquemaError = SpringDocAnnotationsUtils.resolveSchemaFromType(
					ErrorResponseDTO.class, components, null, null, openApi.getSpecVersion());

			openApi.getPaths().values().forEach(pathItem ->
					pathItem.readOperations().forEach(operation -> {
						if (operation.getResponses() == null) {
							return;
						}
						operation.getResponses().forEach((codigo, respuesta) -> {
							if (codigo != null && respuesta != null
									&& (codigo.startsWith("4") || codigo.startsWith("5"))) {
								respuesta.setContent(new Content().addMediaType(
										org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
										new MediaType().schema(esquemaError)));
							}
						});
					}));
		};
	}
}
