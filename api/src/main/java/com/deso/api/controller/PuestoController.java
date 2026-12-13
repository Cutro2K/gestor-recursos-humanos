package com.deso.api.controller;

import com.deso.api.dto.PuestoDetalleDTO;
import com.deso.api.service.ServicioPuestos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * Controlador REST para el catálogo de Puestos (CU 09: Dar de alta Puesto, con su listado).
 */
@RestController
@RequestMapping(value = "/api/puestos", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Puestos", description = "Gestión y alta de puestos con sus competencias requeridas (CU 08 y CU 09).")
public class PuestoController {

    private final ServicioPuestos servicioPuestos;

    public PuestoController(ServicioPuestos servicioPuestos) {
        this.servicioPuestos = servicioPuestos;
    }

    /**
     * Consulta los puestos activos con sus competencias requeridas, con filtros opcionales.
     *
     * @param codigo  Filtro parcial por código.
     * @param nombre  Filtro parcial por nombre.
     * @param empresa Filtro parcial por empresa.
     * @return Lista de puestos encontrados.
     */
    @Operation(summary = "Listar puestos", description = "Lista los puestos activos con sus competencias requeridas filtrando por código, nombre y empresa.")
    @ApiResponse(responseCode = "200", description = "Listado de puestos")
    @GetMapping
    public List<PuestoDetalleDTO> listar(
            @RequestParam(required = false) @Size(max = 20, message = "Máximo 20 caracteres.") String codigo,
            @RequestParam(required = false) @Size(max = 75, message = "Máximo 75 caracteres.") String nombre,
            @RequestParam(required = false) @Size(max = 100, message = "Máximo 100 caracteres.") String empresa) {
        return servicioPuestos.buscar(codigo, nombre, empresa);
    }

    /**
     * Obtiene el detalle de un puesto por su ID.
     */
    @Operation(summary = "Obtener puesto por ID", description = "Devuelve el detalle de un puesto activo junto con sus competencias requeridas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Puesto encontrado"),
            @ApiResponse(responseCode = "404", description = "Puesto no encontrado")
    })
    @GetMapping("/{id}")
    public PuestoDetalleDTO obtenerPorId(
            @PathVariable @Positive(message = "El ID del puesto debe ser positivo.") Long id) {
        return servicioPuestos.buscarPorId(id);
    }

    /**
     * Da de alta un nuevo puesto con sus competencias requeridas (CU 09).
     *
     * @param request Datos del puesto a registrar.
     * @return Puesto creado con código HTTP 201 Created.
     */
    @Operation(summary = "Dar de alta puesto", description = "Registra un nuevo puesto con sus competencias requeridas y ponderaciones mínimas.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Puesto creado"),
            @ApiResponse(responseCode = "400", description = "Datos o ponderaciones inválidas"),
            @ApiResponse(responseCode = "404", description = "Alguna competencia requerida no existe"),
            @ApiResponse(responseCode = "409", description = "Código o nombre duplicado")
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PuestoDetalleDTO> darDeAlta(@Valid @RequestBody PuestoDetalleDTO request) {
        PuestoDetalleDTO creado = servicioPuestos.darDeAlta(request);
        URI location = URI.create("/api/puestos/" + creado.getId());
        return ResponseEntity.created(location).body(creado);
    }
}
