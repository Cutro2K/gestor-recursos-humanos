package com.deso.api.controller;

import com.deso.api.dto.ListadoPreguntaDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.GestorAutenticacion;
import com.deso.api.service.GestorPreguntas;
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
 *   <li>{@code PUT    /api/preguntas/{id}} (CU 22): modifica datos y ponderaciones (el factor no cambia).</li>
 *   <li>{@code DELETE /api/preguntas/{id}} (CU 23): baja lógica con registro de auditoría.</li>
 * </ul>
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
        return gestorPreguntas.buscarConFiltros(
                competenciaId, factorId, nombre, enunciado, activa, offset, cantidad);
    }

    @GetMapping("/{id}")
    public PreguntaDTO obtenerPorId(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id) {
        return gestorPreguntas.buscarPorId(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PreguntaDTO> darDeAlta(
            @Validated({Default.class, PreguntaDTO.Alta.class}) @RequestBody PreguntaDTO request) {
        PreguntaDTO creada = gestorPreguntas.darDeAlta(request);
        URI location = URI.create("/api/preguntas/" + creada.getId());
        return ResponseEntity.created(location).body(creada);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PreguntaDTO modificar(
            @PathVariable @Positive(message = "El ID de la pregunta debe ser positivo.") Long id,
            @Valid @RequestBody PreguntaDTO request) {
        request.setId(id);
        return gestorPreguntas.actualizar(request);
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
