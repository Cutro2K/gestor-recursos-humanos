package com.deso.api.controller;

import com.deso.api.config.OpenApiConfig;
import com.deso.api.dto.ListadoPreguntaDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.dto.SolicitudBorradorPreguntaDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.ServicioAutenticacion;
import com.deso.api.service.ServicioGeneracionPreguntas;
import com.deso.api.service.ServicioPreguntas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * Controlador REST del banco de Preguntas (/api/preguntas).
 *
 * <ul>
 *   <li>{@code GET    /api/preguntas} (CU 20): lista y filtra preguntas no eliminadas, paginado.</li>
 *   <li>{@code GET    /api/preguntas/{id}} (CU 22, CU 23): detalle de una pregunta con sus ponderaciones.</li>
 *   <li>{@code POST   /api/preguntas} (CU 21): da de alta una pregunta.</li>
 *   <li>{@code POST   /api/preguntas/borrador} (CU 21, [GENERAR CON IA]): genera un borrador sin guardarlo.</li>
 *   <li>{@code PUT    /api/preguntas/{id}} (CU 22): modifica datos y ponderaciones (el factor no cambia).</li>
 *   <li>{@code DELETE /api/preguntas/{id}} (CU 23): baja lógica con registro de auditoría.</li>
 * </ul>
 */
@RestController
@RequestMapping(value = "/api/preguntas", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Preguntas", description = "Gestión, alta, modificación y baja lógica del banco de preguntas (CU 20 a CU 23).")
public class PreguntaController {

    private final ServicioPreguntas servicioPreguntas;
    private final ServicioGeneracionPreguntas servicioGeneracion;
    private final EmisorTokens emisorTokens;

    public PreguntaController(ServicioPreguntas servicioPreguntas,
                              ServicioGeneracionPreguntas servicioGeneracion,
                              EmisorTokens emisorTokens) {
        this.servicioPreguntas = servicioPreguntas;
        this.servicioGeneracion = servicioGeneracion;
        this.emisorTokens = emisorTokens;
    }

    @Operation(summary = "Listar preguntas", description = "Busca preguntas no eliminadas filtrando por competencia, factor, nombre, enunciado y estado activo.")
    @ApiResponse(responseCode = "200", description = "Listado paginado de preguntas")
    @GetMapping
    public List<ListadoPreguntaDTO> listar(
            @RequestParam(required = false)
            @Positive(message = "El ID de competencia debe ser positivo.")
            Long competenciaId,
            @RequestParam(required = false)
            @Positive(message = "El ID de factor debe ser positivo.")
            Long factorId,
            @RequestParam(required = false)
            @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.")
            String nombre,
            @RequestParam(required = false)
            @Size(max = 255, message = "El enunciado no puede superar los 255 caracteres.")
            String enunciado,
            @RequestParam(required = false)
            Boolean activa,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "El offset no puede ser negativo.")
            Integer offset,
            @RequestParam(defaultValue = "50")
            @Min(value = 1, message = "La cantidad mínima es 1.")
            @Max(value = 100, message = "La cantidad máxima es 100.")
            Integer cantidad) {
        return servicioPreguntas.buscarConFiltros(
                competenciaId, factorId, nombre, enunciado, activa, offset, cantidad);
    }

    @Operation(summary = "Obtener pregunta por ID", description = "Devuelve el detalle de una pregunta activa con su opción de respuesta y ponderaciones.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pregunta encontrada"),
            @ApiResponse(responseCode = "404", description = "Pregunta no encontrada")
    })
    @GetMapping("/{id}")
    public PreguntaDTO obtenerPorId(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id) {
        return servicioPreguntas.buscarPorId(id);
    }

    @Operation(summary = "Dar de alta pregunta", description = "Registra una nueva pregunta asociándola a un factor, una opción de respuesta y ponderaciones cuya suma sea 10.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pregunta creada"),
            @ApiResponse(responseCode = "400", description = "Datos o ponderaciones inválidas"),
            @ApiResponse(responseCode = "404", description = "Factor u opción de respuesta no encontrados"),
            @ApiResponse(responseCode = "409", description = "Nombre o enunciado duplicado en el factor")
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PreguntaDTO> darDeAlta(
            @Validated({Default.class, PreguntaDTO.Alta.class}) @RequestBody PreguntaDTO request) {
        PreguntaDTO creada = servicioPreguntas.darDeAlta(request);
        URI location = URI.create("/api/preguntas/" + creada.getId());
        return ResponseEntity.created(location).body(creada);
    }

    @Operation(summary = "Generar borrador con IA",
            description = "Redacta con un modelo de lenguaje local el nombre, enunciado, descripción y ponderaciones "
                    + "de una pregunta para el factor y la opción de respuesta indicados. No guarda nada: el consultor "
                    + "revisa el borrador y lo da de alta con POST /api/preguntas.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Borrador generado (sin ID, ponderaciones que suman 10)"),
            @ApiResponse(responseCode = "400", description = "Falta el factor o la opción de respuesta"),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida"),
            @ApiResponse(responseCode = "404", description = "Factor u opción de respuesta no encontrados o eliminados"),
            @ApiResponse(responseCode = "422", description = "El modelo no generó una pregunta válida en los intentos configurados"),
            @ApiResponse(responseCode = "503", description = "El servidor del modelo (Ollama) no está disponible")
    })
    @PostMapping(value = "/borrador", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PreguntaDTO generarBorrador(
            @Valid @RequestBody SolicitudBorradorPreguntaDTO request,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirConsultor(accessToken);
        return servicioGeneracion.generarBorrador(request.getFactorId(), request.getOpcionRespuestaId());
    }

    @Operation(summary = "Modificar pregunta", description = "Actualiza los datos, opción de respuesta, estado y ponderaciones de una pregunta existente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pregunta actualizada"),
            @ApiResponse(responseCode = "400", description = "Datos o ponderaciones inválidas"),
            @ApiResponse(responseCode = "404", description = "Pregunta u opción de respuesta no encontradas"),
            @ApiResponse(responseCode = "409", description = "Nombre o enunciado duplicado en el factor")
    })
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PreguntaDTO modificar(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id,
            @Valid @RequestBody PreguntaDTO request) {
        request.setId(id);
        return servicioPreguntas.actualizar(request);
    }

    @Operation(summary = "Eliminar pregunta", description = "Realiza la baja lógica de una pregunta y registra el evento en auditoría.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Pregunta eliminada lógicamente"),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida"),
            @ApiResponse(responseCode = "404", description = "Pregunta no encontrada")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        EmisorTokens.DatosAccess datos = exigirConsultor(accessToken);
        servicioPreguntas.eliminarLogicamente(id, datos.sujetoId());
        return ResponseEntity.noContent().build();
    }

    private EmisorTokens.DatosAccess exigirConsultor(String accessToken) {
        return emisorTokens.leerAccess(accessToken)
                .filter(d -> ServicioAutenticacion.ROL_CONSULTOR.equals(d.rol()))
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
    }
}
