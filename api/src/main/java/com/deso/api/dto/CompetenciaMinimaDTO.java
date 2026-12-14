package com.deso.api.dto;

import java.math.BigDecimal;

/**
 * Competencia congelada en el modelo de la evaluación con la ponderación mínima exigida (CU 28).
 */
public record CompetenciaMinimaDTO(
        Long modeloCompetenciaId,
        String codigo,
        String nombre,
        BigDecimal ponderacionMinima
) {
}
