package com.deso.api.controller;

import com.deso.api.dto.CompetenciaDTO;
import com.deso.api.dto.TotalesCompetenciasDTO;
import com.deso.api.model.enums.TipoCompetencia;
import com.deso.api.service.ServicioCompetencias;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * Controlador REST para el catálogo de Competencias (CU 13).
 */
@RestController
@RequestMapping(value = "/api/competencias", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Competencias", description = "Gestión y alta del catálogo de competencias (CU 12 y CU 13).")
public class CompetenciaController {

    private final ServicioCompetencias servicioCompetencias;

    public CompetenciaController(ServicioCompetencias servicioCompetencias) {
        this.servicioCompetencias = servicioCompetencias;
    }

    /**
     * Consulta el listado de competencias activas con filtros opcionales.
     *
     * @param nombre Filtro parcial por nombre.
     * @param codigo Filtro parcial por código.
     * @param tipo   Filtro por tipo (TECNICA o ACTITUDINAL).
     * @return Lista de competencias encontradas.
     */
    @Operation(summary = "Listar competencias", description = "Consulta las competencias activas filtrando opcionalmente por nombre, código y tipo.")
    @ApiResponse(responseCode = "200", description = "Listado de competencias")
    @GetMapping
    public List<CompetenciaDTO> listar(
            @RequestParam(required = false) @Size(max = 75, message = "Máximo 75 caracteres.") String nombre,
            @RequestParam(required = false) @Size(max = 20, message = "Máximo 20 caracteres.") String codigo,
            @RequestParam(required = false) TipoCompetencia tipo) {
        return servicioCompetencias.listar(nombre, codigo, tipo);
    }

    /**
     * Totales del catálogo de competencias activas (total, técnicas y actitudinales),
     * independientes de los filtros del listado.
     */
    @Operation(summary = "Obtener totales de competencias", description = "Devuelve los conteos totales de competencias activas discriminados por tipo.")
    @ApiResponse(responseCode = "200", description = "Totales calculados")
    @GetMapping("/totales")
    public TotalesCompetenciasDTO obtenerTotales() {
        return servicioCompetencias.obtenerTotales();
    }

    /**
     * Obtiene el detalle de una competencia por su ID.
     */
    @Operation(summary = "Obtener competencia por ID", description = "Recupera el detalle de una competencia activa mediante su identificador.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Competencia encontrada"),
            @ApiResponse(responseCode = "404", description = "Competencia no encontrada")
    })
    @GetMapping("/{id}")
    public CompetenciaDTO obtenerPorId(@PathVariable Long id) {
        return servicioCompetencias.buscarPorId(id);
    }

    /**
     * Da de alta una nueva competencia en el sistema (CU 13).
     *
     * @param request Datos de la competencia a registrar.
     * @return Competencia creada con código HTTP 201 Created.
     */
    @Operation(summary = "Dar de alta competencia", description = "Registra una nueva competencia verificando unicidad de código y nombre.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Competencia creada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "409", description = "Código o nombre duplicado")
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CompetenciaDTO> darDeAlta(@Valid @RequestBody CompetenciaDTO request) {
        CompetenciaDTO creada = servicioCompetencias.darDeAlta(request);
        URI location = URI.create("/api/competencias/" + creada.getId());
        return ResponseEntity.created(location).body(creada);
    }
}
