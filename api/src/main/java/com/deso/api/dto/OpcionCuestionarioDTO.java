package com.deso.api.dto;

/** Opción de respuesta de una pregunta del cuestionario; la ponderación no se envía (CU 26). */
public record OpcionCuestionarioDTO(
        Long opcionCuestionarioId,
        Integer orden,
        String descripcion
) {
}
