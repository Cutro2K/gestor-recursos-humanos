package com.deso.api.controller;

import com.deso.api.config.OpenApiConfig;
import com.deso.api.dto.ListadoOpcionRespuestaDTO;
import com.deso.api.dto.OpcionRespuestaDTO;
import com.deso.api.dto.UsoOpcionRespuestaDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.ServicioAutenticacion;
import com.deso.api.service.ServicioOpcionesRespuesta;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
 * Controlador REST para la gestión del catálogo de Opciones de Respuesta (/api/opciones-respuesta).
 *
 * Endpoints expuestos:
 * - POST   /api/opciones-respuesta      (CU 29): Da de alta una nueva opción de respuesta con sus ítems de opción.
 * - GET    /api/opciones-respuesta      (CU 24): Busca opciones de respuesta activas filtrando por nombre (paginado).
 * - PUT    /api/opciones-respuesta/{id} (CU 30): Modifica descripción e ítems de una opción de respuesta activa in-place.
 * - DELETE /api/opciones-respuesta/{id} (CU 31): Da de baja lógica una opción de respuesta no usada y registra auditoría.
 * - GET    /api/opciones-respuesta/{id} (CU 21 / CU 22 / CU 30): Obtiene el detalle de una opción de respuesta activa con sus ítems ordenados.
 * - GET    /api/opciones-respuesta/{id}/uso (CU 31): Indica si la opción tiene preguntas activas asociadas, antes de confirmar la baja.
 */
@RestController
@RequestMapping(value = "/api/opciones-respuesta", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Opciones de Respuesta", description = "Gestión, alta, modificación y baja de opciones de respuesta e ítems (CU 24, CU 29, CU 30 y CU 31).")
public class OpcionRespuestaController {

    private final ServicioOpcionesRespuesta servicioOpcionesRespuesta;
    private final EmisorTokens emisorTokens;

    public OpcionRespuestaController(
            ServicioOpcionesRespuesta servicioOpcionesRespuesta,
            EmisorTokens emisorTokens) {
        this.servicioOpcionesRespuesta = servicioOpcionesRespuesta;
        this.emisorTokens = emisorTokens;
    }

    @Operation(summary = "Dar de alta opción de respuesta", description = "Crea una nueva opción de respuesta con sus ítems ordenados.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Opción de respuesta creada"),
            @ApiResponse(responseCode = "400", description = "Datos o ítems inválidos"),
            @ApiResponse(responseCode = "409", description = "Nombre duplicado")
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OpcionRespuestaDTO> darDeAlta(
            @Valid @RequestBody OpcionRespuestaDTO request) {
        OpcionRespuestaDTO creada = servicioOpcionesRespuesta.darDeAlta(request);
        URI location = URI.create("/api/opciones-respuesta/" + creada.getId());
        return ResponseEntity.created(location).body(creada);
    }

    @Operation(summary = "Buscar opciones de respuesta", description = "Lista opciones de respuesta activas filtrando por nombre de forma paginada.")
    @ApiResponse(responseCode = "200", description = "Listado de opciones de respuesta")
    @GetMapping
    public List<ListadoOpcionRespuestaDTO> buscarPorNombre(
            @RequestParam(required = false)
            @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.")
            String nombre,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "El offset no puede ser negativo.")
            Integer offset,
            @RequestParam(defaultValue = "50")
            @Min(value = 1, message = "La cantidad mínima es 1.")
            @Max(value = 100, message = "La cantidad máxima es 100.")
            Integer cantidad) {
        return servicioOpcionesRespuesta.buscarPorNombre(nombre, offset, cantidad);
    }

    @Operation(summary = "Obtener opción de respuesta por ID", description = "Devuelve el detalle de una opción de respuesta activa junto con sus ítems ordenados.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Opción de respuesta encontrada"),
            @ApiResponse(responseCode = "404", description = "Opción de respuesta no encontrada")
    })
    @GetMapping("/{id}")
    public OpcionRespuestaDTO obtenerPorId(
            @PathVariable @Positive(message = "El ID de la opción de respuesta debe ser positivo.") Long id) {
        return servicioOpcionesRespuesta.buscarPorId(id);
    }

    @Operation(summary = "Consultar si la opción está en uso", description = "Indica si la opción de respuesta tiene preguntas activas asociadas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado de uso consultado"),
            @ApiResponse(responseCode = "404", description = "Opción de respuesta no encontrada")
    })
    @GetMapping("/{id}/uso")
    public UsoOpcionRespuestaDTO consultarUso(
            @PathVariable @Positive(message = "El ID de la opción de respuesta debe ser positivo.") Long id) {
        return new UsoOpcionRespuestaDTO(servicioOpcionesRespuesta.estaEnUso(id));
    }

    @Operation(summary = "Modificar opción de respuesta", description = "Actualiza la descripción y el orden/texto de los ítems existentes de la opción.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Opción de respuesta actualizada"),
            @ApiResponse(responseCode = "400", description = "Datos o ítems inválidos"),
            @ApiResponse(responseCode = "404", description = "Opción de respuesta no encontrada")
    })
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OpcionRespuestaDTO> modificar(
            @PathVariable @Positive(message = "El ID de la opción de respuesta debe ser positivo.") Long id,
            @Valid @RequestBody OpcionRespuestaDTO request) {
        request.setId(id);
        OpcionRespuestaDTO actualizada = servicioOpcionesRespuesta.actualizar(request);
        return ResponseEntity.ok(actualizada);
    }

    @Operation(summary = "Eliminar opción de respuesta", description = "Da de baja lógica la opción de respuesta si no está en uso y registra auditoría.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Opción eliminada lógicamente"),
            @ApiResponse(responseCode = "401", description = "Sesión de consultor requerida"),
            @ApiResponse(responseCode = "404", description = "Opción de respuesta no encontrada"),
            @ApiResponse(responseCode = "409", description = "La opción está en uso por preguntas activas")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable @Positive(message = "El ID de la opción de respuesta debe ser positivo.") Long id,
            @Parameter(hidden = true) @CookieValue(name = AuthController.COOKIE_ACCESS, required = false) String accessToken) {
        EmisorTokens.DatosAccess datos = emisorTokens.leerAccess(accessToken)
                .filter(d -> ServicioAutenticacion.ROL_CONSULTOR.equals(d.rol()))
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
        servicioOpcionesRespuesta.eliminarLogicamente(id, datos.sujetoId());
        return ResponseEntity.noContent().build();
    }
}
