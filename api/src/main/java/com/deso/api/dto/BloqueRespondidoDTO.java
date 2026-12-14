package com.deso.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;
import java.util.Objects;

/**
 * Respuestas de un bloque enviadas con Siguiente / Finalizar (CU 26, pasos 5 a 8).
 * Las preguntas sin responder se validan en el gestor para informar cuáles faltan (6.A).
 */
public record BloqueRespondidoDTO(
        @NotNull(message = "El bloque es obligatorio.")
        @Positive(message = "El ID del bloque debe ser positivo.")
        Long bloqueId,
        List<RespuestaDTO> respuestas
) {
    public BloqueRespondidoDTO {
        respuestas = respuestas == null ? List.of() : respuestas.stream().filter(Objects::nonNull).toList();
    }
}
