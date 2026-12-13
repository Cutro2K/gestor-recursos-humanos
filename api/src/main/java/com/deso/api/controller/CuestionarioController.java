package com.deso.api.controller;

import com.deso.api.config.OpenApiConfig;
import com.deso.api.dto.BloqueCuestionarioDTO;
import com.deso.api.dto.BloqueRespondidoDTO;
import com.deso.api.dto.CuestionarioDTO;
import com.deso.api.exception.AccesoDenegadoException;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.ServicioAutenticacion;
import com.deso.api.service.ServicioCuestionario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CU 26 - Completar cuestionario. Solo lo usa el candidato: el CU 01 lo autentica por su
 * cuestionario, así que el sujeto de su sesión es el id del cuestionario.
 * <ul>
 *   <li>{@code GET  /actual}: estado e instrucciones del cuestionario de la sesión (flujos 1.A y 1.B).</li>
 *   <li>{@code POST /{id}/iniciar}: acepta las instrucciones, sortea las preguntas y arma los bloques.</li>
 *   <li>{@code GET  /{id}/bloque-actual}: bloque pendiente del wizard.</li>
 *   <li>{@code POST /{id}/bloque}: guarda el bloque respondido y finaliza si era el último.</li>
 *   <li>{@code POST /{id}/finalizar}: calcula los puntajes si ya no quedan bloques (idempotente).</li>
 * </ul>
 * Sin sesión de candidato responde 401; con la sesión de otro rol o de otro cuestionario, 403.
 */
@RestController
@RequestMapping(value = "/api/cuestionarios", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Cuestionarios", description = "Resolución de cuestionarios por bloques para el candidato autenticado (CU 26).")
@SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
public class CuestionarioController {

    private final ServicioCuestionario servicioCuestionario;
    private final EmisorTokens emisorTokens;

    public CuestionarioController(ServicioCuestionario servicioCuestionario, EmisorTokens emisorTokens) {
        this.servicioCuestionario = servicioCuestionario;
        this.emisorTokens = emisorTokens;
    }

    @Operation(summary = "Obtener cuestionario actual", description = "Devuelve el estado e instrucciones del cuestionario del candidato en sesión aplicando el control de plazos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado del cuestionario"),
            @ApiResponse(responseCode = "401", description = "Sesión ausente o vencida"),
            @ApiResponse(responseCode = "403", description = "Rol no autorizado"),
            @ApiResponse(responseCode = "404", description = "Cuestionario no encontrado")
    })
    @GetMapping("/actual")
    public CuestionarioDTO obtenerActual(
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        return servicioCuestionario.obtenerActivo(cuestionarioEnSesion(accessToken));
    }

    @Operation(summary = "Iniciar cuestionario", description = "Acepta las instrucciones, sortea las preguntas del modelo congelado y arma los bloques del cuestionario.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cuestionario iniciado"),
            @ApiResponse(responseCode = "401", description = "Sesión ausente o vencida"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado a otro cuestionario o rol"),
            @ApiResponse(responseCode = "404", description = "Cuestionario no encontrado"),
            @ApiResponse(responseCode = "422", description = "El cuestionario venció o ya fue finalizado")
    })
    @PostMapping("/{id}/iniciar")
    public CuestionarioDTO iniciar(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return servicioCuestionario.iniciarCuestionario(id);
    }

    @Operation(summary = "Obtener bloque actual", description = "Devuelve el siguiente bloque pendiente de respuesta en el cuestionario.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bloque pendiente"),
            @ApiResponse(responseCode = "401", description = "Sesión ausente o vencida"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado"),
            @ApiResponse(responseCode = "404", description = "Cuestionario no encontrado"),
            @ApiResponse(responseCode = "422", description = "Cuestionario no iniciado o vencido")
    })
    @GetMapping("/{id}/bloque-actual")
    public BloqueCuestionarioDTO bloqueActual(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return servicioCuestionario.obtenerBloqueActual(id);
    }

    @Operation(summary = "Guardar respuestas del bloque", description = "Registra todas las respuestas del bloque pendiente y, si es el último, finaliza y puntúa el cuestionario.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bloque registrado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o preguntas sin responder"),
            @ApiResponse(responseCode = "401", description = "Sesión ausente o vencida"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado"),
            @ApiResponse(responseCode = "404", description = "Cuestionario no encontrado"),
            @ApiResponse(responseCode = "422", description = "Bloque inválido o cuestionario vencido")
    })
    @PostMapping(value = "/{id}/bloque", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CuestionarioDTO guardarBloque(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @Valid @RequestBody BloqueRespondidoDTO datos,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return servicioCuestionario.guardarBloque(id, datos);
    }

    @Operation(summary = "Finalizar cuestionario", description = "Finaliza el cuestionario cuando no quedan bloques pendientes y calcula los puntajes (idempotente).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cuestionario finalizado"),
            @ApiResponse(responseCode = "401", description = "Sesión ausente o vencida"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado"),
            @ApiResponse(responseCode = "404", description = "Cuestionario no encontrado"),
            @ApiResponse(responseCode = "422", description = "Aún quedan bloques sin responder o plazo vencido")
    })
    @PostMapping("/{id}/finalizar")
    public CuestionarioDTO finalizar(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return servicioCuestionario.finalizarCuestionario(id);
    }

    /** Id del cuestionario del candidato en sesión; 401 sin sesión y 403 si la sesión es de otro rol. */
    private Long cuestionarioEnSesion(String accessToken) {
        EmisorTokens.DatosAccess datos = emisorTokens.leerAccess(accessToken)
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
        if (!ServicioAutenticacion.ROL_CANDIDATO.equals(datos.rol())) {
            throw new AccesoDenegadoException("Solo el candidato puede completar su cuestionario.");
        }
        return datos.sujetoId();
    }

    private void exigirPropio(Long id, String accessToken) {
        if (!cuestionarioEnSesion(accessToken).equals(id)) {
            throw new AccesoDenegadoException("No puede acceder al cuestionario de otro candidato.");
        }
    }
}
