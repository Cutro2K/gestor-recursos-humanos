package com.deso.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Pedido de borrador de pregunta con IA ([GENERAR CON IA] del CU 21). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SolicitudBorradorPreguntaDTO {

    @NotNull(message = "El factor es obligatorio.")
    @Positive(message = "El ID del factor debe ser positivo.")
    private Long factorId;

    @NotNull(message = "La opción de respuesta es obligatoria.")
    @Positive(message = "El ID de la opción de respuesta debe ser positivo.")
    private Long opcionRespuestaId;
}
