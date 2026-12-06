package com.deso.api.controller;

import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.GestorAutenticacion;
import com.deso.api.service.GestorPreguntas;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST para la gestión de Preguntas (/api/preguntas).
 *
 * Endpoints expuestos:
 * - GET    /api/preguntas/{id} (CU 22): Obtiene el detalle de una pregunta activa con sus ponderaciones.
 * - PUT    /api/preguntas/{id} (CU 22): Modifica los datos y ponderaciones de una pregunta activa.
 * - DELETE /api/preguntas/{id} (CU 23): Da de baja lógica una pregunta y registra auditoría.
 */
@RestController
@RequestMapping(value = "/api/preguntas", produces = MediaType.APPLICATION_JSON_VALUE)
public class PreguntaController {

    private final GestorPreguntas gestorPreguntas;
    private final EmisorTokens emisorTokens;

    public PreguntaController(GestorPreguntas gestorPreguntas, EmisorTokens emisorTokens) {
        this.gestorPreguntas = gestorPreguntas;
        this.emisorTokens = emisorTokens;
    }

    @GetMapping("/{id}")
    public PreguntaDTO obtenerPorId(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id) {
        return gestorPreguntas.buscarPorId(id);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PreguntaDTO> modificar(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id,
            @Valid @RequestBody PreguntaDTO request) {
        request.setId(id);
        PreguntaDTO actualizada = gestorPreguntas.actualizar(request);
        return ResponseEntity.ok(actualizada);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id,
            @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        EmisorTokens.DatosAccess datos = emisorTokens.leerAccess(accessToken)
                .filter(d -> GestorAutenticacion.ROL_CONSULTOR.equals(d.rol()))
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
        gestorPreguntas.eliminarLogicamente(id, datos.sujetoId());
        return ResponseEntity.noContent().build();
    }
}