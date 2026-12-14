package com.deso.api.controller;

import com.deso.api.config.OpenApiConfig;
import com.deso.api.dto.ArchivoDTO;
import com.deso.api.dto.CandidatosAEvaluarDTO;
import com.deso.api.dto.ClaveIngresoDTO;
import com.deso.api.dto.CompetenciaPuestoDTO;
import com.deso.api.dto.EvaluacionDTO;
import com.deso.api.dto.EvaluacionResultadoDTO;
import com.deso.api.dto.EvaluacionResumenDTO;
import com.deso.api.dto.OrdenMeritoDTO;
import com.deso.api.dto.PuestoDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.ServicioAutenticacion;
import com.deso.api.service.ServicioEvaluacion;
import com.deso.api.service.ServicioReportes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Controlador REST de Evaluaciones y Reportes (CU 25 y CU 28: /api/evaluaciones).
 *
 * Endpoints expuestos:
 * - GET  /api/evaluaciones                               (CU 28): evaluaciones registradas para emitir orden de mérito.
 * - GET  /api/evaluaciones/puestos                       (CU 25, paso 8): puestos que se pueden elegir.
 * - GET  /api/evaluaciones/puestos/{id}/competencias     (CU 25, paso 9 / 9.A): competencias, ponderación y si son evaluables.
 * - POST /api/evaluaciones/verificacion-candidatos       (CU 25, paso 6 / 6.A): 204 o 409 si alguno tiene un cuestionario abierto.
 * - POST /api/evaluaciones/claves                        (CU 25, paso 11): genera las claves de ingreso sin guardarlas.
 * - POST /api/evaluaciones                               (CU 25, pasos 12–13): guarda la evaluación con las claves del paso 11.
 * - GET  /api/evaluaciones/{id}/claves                   (CU 25, pasos 15–17): exporta las claves a Excel (.xls).
 * - GET  /api/evaluaciones/{id}/orden-merito             (CU 28): calcula y emite el orden de mérito de la evaluación.
 *
 * Listar evaluaciones, generar la evaluación, exportar las claves y emitir el orden de mérito
 * requieren una sesión de consultor.
 */
@RestController
@RequestMapping(value = "/api/evaluaciones", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Evaluaciones y Orden de Mérito", description = "Evaluación de candidatos, exportación de claves y emisión de orden de mérito (CU 25 y CU 28).")
public class EvaluacionController {

    private final ServicioEvaluacion servicioEvaluacion;
    private final ServicioReportes servicioReportes;
    private final EmisorTokens emisorTokens;

    public EvaluacionController(
            ServicioEvaluacion servicioEvaluacion,
            ServicioReportes servicioReportes,
            EmisorTokens emisorTokens) {
        this.servicioEvaluacion = servicioEvaluacion;
        this.servicioReportes = servicioReportes;
        this.emisorTokens = emisorTokens;
    }

    @Operation(summary = "Listar evaluaciones", description = "Lista las evaluaciones registradas para consultar o emitir su orden de mérito.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de evaluaciones"),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida")
    })
    @GetMapping
    public List<EvaluacionResumenDTO> listarEvaluaciones(
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        return servicioReportes.listarEvaluaciones(consultorEnSesion(accessToken));
    }

    @Operation(summary = "Listar puestos evaluables", description = "Lista los puestos activos disponibles para seleccionar en una evaluación.")
    @ApiResponse(responseCode = "200", description = "Listado de puestos activos")
    @GetMapping("/puestos")
    public List<PuestoDTO> listarPuestos() {
        return servicioEvaluacion.listarPuestosActivos();
    }

    @Operation(summary = "Consultar competencias del puesto", description = "Devuelve las competencias del puesto con su ponderación mínima y si son evaluables.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Competencias consultadas"),
            @ApiResponse(responseCode = "404", description = "Puesto no encontrado")
    })
    @GetMapping("/puestos/{puestoId}/competencias")
    public List<CompetenciaPuestoDTO> consultarCompetenciasPuesto(
            @PathVariable @Positive(message = "El ID del puesto debe ser positivo.") Long puestoId) {
        return servicioEvaluacion.consultarCompetenciasPuesto(puestoId);
    }

    @Operation(summary = "Verificar candidatos", description = "Comprueba que los candidatos seleccionados no tengan cuestionarios activos o en proceso.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Candidatos habilitados para evaluar"),
            @ApiResponse(responseCode = "409", description = "Uno o más candidatos ya tienen cuestionario abierto")
    })
    @PostMapping(value = "/verificacion-candidatos", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> verificarCandidatos(@Valid @RequestBody CandidatosAEvaluarDTO datos) {
        servicioEvaluacion.verificarCandidatos(datos.candidatoIds());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Generar claves de ingreso", description = "Genera una clave única por candidato para mostrarla antes de Finalizar. No guarda nada.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Claves generadas"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida")
    })
    @PostMapping(value = "/claves", consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<ClaveIngresoDTO> generarClaves(
            @Valid @RequestBody CandidatosAEvaluarDTO datos,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        consultorEnSesion(accessToken);
        return servicioEvaluacion.generarClaves(datos.candidatoIds());
    }

    @Operation(summary = "Evaluar candidatos", description = "Guarda la evaluación congelando el modelo del puesto y creando los cuestionarios con las claves generadas en el paso 11.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Evaluación generada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida"),
            @ApiResponse(responseCode = "404", description = "Puesto o candidatos no encontrados"),
            @ApiResponse(responseCode = "409", description = "Candidatos con cuestionario abierto, puesto no evaluable o clave ya en uso"),
            @ApiResponse(responseCode = "422", description = "Claves de ingreso inválidas, repetidas o faltantes")
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EvaluacionResultadoDTO> evaluarCandidatos(
            @Valid @RequestBody EvaluacionDTO datos,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        EvaluacionResultadoDTO resultado = servicioEvaluacion.evaluarCandidatos(datos, consultorEnSesion(accessToken));
        URI location = URI.create("/api/evaluaciones/" + resultado.evaluacionId());
        return ResponseEntity.created(location).body(resultado);
    }

    @Operation(summary = "Exportar claves en Excel", description = "Descarga una planilla .xls con las credenciales de acceso generadas para la evaluación.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo Excel generado",
                    content = @Content(mediaType = "application/vnd.ms-excel",
                            schema = @Schema(type = "string", format = "binary"))),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida"),
            @ApiResponse(responseCode = "404", description = "Evaluación no encontrada")
    })
    @GetMapping(value = "/{evaluacionId}/claves", produces = {"application/vnd.ms-excel", MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<byte[]> exportarClaves(
            @PathVariable @Positive(message = "El ID de la evaluación debe ser positivo.") Long evaluacionId,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        consultorEnSesion(accessToken);
        ArchivoDTO archivo = servicioEvaluacion.exportarClavesExcel(evaluacionId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(archivo.nombre(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(archivo.contenido());
    }

    @Operation(summary = "Emitir orden de mérito", description = "Calcula el ranking de candidatos evaluados clasificando entre quienes cumplen y no cumplen mínimos.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orden de mérito calculado"),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida"),
            @ApiResponse(responseCode = "404", description = "Evaluación no encontrada")
    })
    @GetMapping("/{evaluacionId}/orden-merito")
    public OrdenMeritoDTO emitirOrdenMerito(
            @PathVariable @Positive(message = "El ID de la evaluación debe ser positivo.") Long evaluacionId,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        return servicioReportes.emitirOrdenMerito(evaluacionId, consultorEnSesion(accessToken));
    }

    private Long consultorEnSesion(String accessToken) {
        return emisorTokens.leerAccess(accessToken)
                .filter(d -> ServicioAutenticacion.ROL_CONSULTOR.equals(d.rol()))
                .map(EmisorTokens.DatosAccess::sujetoId)
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
    }
}
