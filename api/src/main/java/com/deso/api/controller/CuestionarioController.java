package com.deso.api.controller;

import com.deso.api.dto.BloqueCuestionarioDTO;
import com.deso.api.dto.BloqueRespondidoDTO;
import com.deso.api.dto.CuestionarioDTO;
import com.deso.api.exception.AccesoDenegadoException;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.GestorAutenticacion;
import com.deso.api.service.GestorCuestionario;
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
public class CuestionarioController {

    private final GestorCuestionario gestorCuestionario;
    private final EmisorTokens emisorTokens;

    public CuestionarioController(GestorCuestionario gestorCuestionario, EmisorTokens emisorTokens) {
        this.gestorCuestionario = gestorCuestionario;
        this.emisorTokens = emisorTokens;
    }

    @GetMapping("/actual")
    public CuestionarioDTO obtenerActual(
            @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        return gestorCuestionario.obtenerActivo(cuestionarioEnSesion(accessToken));
    }

    @PostMapping("/{id}/iniciar")
    public CuestionarioDTO iniciar(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return gestorCuestionario.iniciarCuestionario(id);
    }

    @GetMapping("/{id}/bloque-actual")
    public BloqueCuestionarioDTO bloqueActual(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return gestorCuestionario.obtenerBloqueActual(id);
    }

    @PostMapping(value = "/{id}/bloque", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CuestionarioDTO guardarBloque(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @Valid @RequestBody BloqueRespondidoDTO datos,
            @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return gestorCuestionario.guardarBloque(id, datos);
    }

    @PostMapping("/{id}/finalizar")
    public CuestionarioDTO finalizar(
            @PathVariable @Positive(message = "El ID del cuestionario debe ser positivo.") Long id,
            @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        exigirPropio(id, accessToken);
        return gestorCuestionario.finalizarCuestionario(id);
    }

    /** Id del cuestionario del candidato en sesión; 401 sin sesión y 403 si la sesión es de otro rol. */
    private Long cuestionarioEnSesion(String accessToken) {
        EmisorTokens.DatosAccess datos = emisorTokens.leerAccess(accessToken)
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
        if (!GestorAutenticacion.ROL_CANDIDATO.equals(datos.rol())) {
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
