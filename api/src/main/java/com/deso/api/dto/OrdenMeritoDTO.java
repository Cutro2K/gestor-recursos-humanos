package com.deso.api.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Respuesta de GET /api/evaluaciones/{id}/orden-merito (CU 28).
 * Incluye los candidatos clasificados según el cumplimiento de competencias mínimas
 * y ordenados por puntaje ponderado descendente.
 */
public record OrdenMeritoDTO(
        Long evaluacionId,
        Long puestoId,
        String puestoCodigo,
        String puestoNombre,
        String empresa,
        LocalDateTime fechaEvaluacion,
        LocalDateTime fechaEmision,
        List<CompetenciaMinimaDTO> competenciasRequeridas,
        List<LineaOrdenMeritoDTO> cumplenMinimos,
        List<LineaOrdenMeritoDTO> noCumplenMinimos,
        List<LineaOrdenMeritoDTO> candidatos
) {
}
