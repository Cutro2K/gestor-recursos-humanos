package com.deso.api.dto;

import java.util.List;

/** Pregunta de un bloque del cuestionario tal como la ve el candidato (CU 26). */
public record PreguntaCuestionarioDTO(
        Long preguntaCuestionarioId,
        Integer orden,
        String enunciado,
        List<OpcionCuestionarioDTO> opciones
) {
}
