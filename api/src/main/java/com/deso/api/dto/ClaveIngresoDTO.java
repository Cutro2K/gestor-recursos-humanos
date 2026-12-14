package com.deso.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * Clave de ingreso asignada a un candidato antes de guardar la evaluación (CU 25, paso 11).
 * El sistema la genera en POST /api/evaluaciones/claves y el actor la ve antes de Finalizar;
 * al finalizar vuelve en el body de POST /api/evaluaciones para guardarse tal como se mostró.
 */
public record ClaveIngresoDTO(
        @NotNull(message = "El ID de candidato no puede ser nulo.")
        @Positive(message = "El ID de candidato debe ser positivo.")
        Long candidatoId,

        @NotNull(message = "Cada candidato debe tener una clave de ingreso.")
        @Pattern(regexp = "[A-Z0-9]{8}", message = "La clave de ingreso debe tener 8 letras mayúsculas o dígitos.")
        String claveIngreso
) {
}
