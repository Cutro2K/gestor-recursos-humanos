package com.deso.api.dto;

/** Opción elegida por el candidato para una pregunta del bloque (CU 26). */
public record RespuestaDTO(
        Long preguntaCuestionarioId,
        Long opcionCuestionarioId
) {
}
