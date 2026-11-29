package com.deso.api.dto;

import java.math.BigDecimal;

/**
 * Puntaje obtenido por un candidato en una competencia del modelo evaluado (CU 28).
 */
public record PuntajeCompetenciaDTO(
        Long modeloCompetenciaId,
        String codigo,
        String nombre,
        BigDecimal ponderacionMinima,
        BigDecimal puntajeObtenido,
        boolean aprobada
) {
}
