package com.deso.api.dto;

import com.deso.api.model.enums.EstadoCuestionario;
import com.deso.api.model.enums.TipoDocumento;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Fila del Orden de Mérito correspondiente a un candidato evaluado (CU 28).
 */
public record LineaOrdenMeritoDTO(
        Integer posicion,
        Long candidatoId,
        TipoDocumento tipoDocumento,
        String nroDocumento,
        String apellido,
        String nombre,
        BigDecimal puntajeObtenido,
        EstadoCuestionario estado,
        boolean cumpleMinimos,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        LocalDateTime ultimoIngreso,
        Integer cantidadAccesos,
        List<PuntajeCompetenciaDTO> competencias
) {
}
