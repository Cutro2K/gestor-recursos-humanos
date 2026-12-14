package com.deso.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Body de POST /api/evaluaciones (CU 25, paso 12): puesto elegido y candidatos a evaluar, cada
 * uno con la clave de ingreso que el actor vio en el paso 11. El consultor no viaja en el body:
 * sale de la sesión.
 */
public record EvaluacionDTO(
        @NotNull(message = "Debe seleccionar una función o puesto.")
        @Positive(message = "El ID del puesto debe ser positivo.")
        Long puestoId,

        @NotEmpty(message = "Debe seleccionar uno o más candidatos.")
        @Size(max = 500, message = "No se pueden evaluar más de 500 candidatos a la vez.")
        List<@NotNull(message = "Cada candidato debe tener una clave de ingreso.") @Valid ClaveIngresoDTO> claves
) {
}
