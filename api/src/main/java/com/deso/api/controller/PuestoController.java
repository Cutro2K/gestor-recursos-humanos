package com.deso.api.controller;

import com.deso.api.dto.PuestoDetalleDTO;
import com.deso.api.service.GestorPuestos;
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
public class PuestoController {

    private final GestorPuestos gestorPuestos;

    public PuestoController(GestorPuestos gestorPuestos) {
        this.gestorPuestos = gestorPuestos;
    }

    /**
     * Consulta los puestos activos con sus competencias requeridas, con filtros opcionales.
     *
     * @param codigo  Filtro parcial por código.
     * @param nombre  Filtro parcial por nombre.
     * @param empresa Filtro parcial por empresa.
     * @return Lista de puestos encontrados.
     */
    @GetMapping
    public List<PuestoDetalleDTO> listar(
            @RequestParam(required = false) @Size(max = 20, message = "Máximo 20 caracteres.") String codigo,
            @RequestParam(required = false) @Size(max = 75, message = "Máximo 75 caracteres.") String nombre,
            @RequestParam(required = false) @Size(max = 100, message = "Máximo 100 caracteres.") String empresa) {
        return gestorPuestos.buscar(codigo, nombre, empresa);
    }

    /**
     * Obtiene el detalle de un puesto por su ID.
     */
    @GetMapping("/{id}")
    public PuestoDetalleDTO obtenerPorId(
            @PathVariable @Positive(message = "El ID del puesto debe ser positivo.") Long id) {
        return gestorPuestos.buscarPorId(id);
    }

    /**
     * Da de alta un nuevo puesto con sus competencias requeridas (CU 09).
     *
     * @param request Datos del puesto a registrar.
     * @return Puesto creado con código HTTP 201 Created.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PuestoDetalleDTO> darDeAlta(@Valid @RequestBody PuestoDetalleDTO request) {
        PuestoDetalleDTO creado = gestorPuestos.darDeAlta(request);
        URI location = URI.create("/api/puestos/" + creado.getId());
        return ResponseEntity.created(location).body(creado);
    }
}
