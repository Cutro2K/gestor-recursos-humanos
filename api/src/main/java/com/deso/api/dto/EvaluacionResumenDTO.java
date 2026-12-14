package com.deso.api.dto;

import java.time.LocalDateTime;

/**
 * Resumen de una evaluación para seleccionar cuál consultar en el Orden de Mérito (CU 28).
 */
public record EvaluacionResumenDTO(
        Long evaluacionId,
        Long puestoId,
        String puestoCodigo,
        String puestoNombre,
        String empresa,
        LocalDateTime fechaCreacion,
        int cantidadCandidatos,
        int cantidadCompletos
) {
}
