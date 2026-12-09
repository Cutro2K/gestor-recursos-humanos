package com.deso.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Competencia que un puesto requiere, con su ponderación mínima (CU 09).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompetenciaRequeridaDTO {

    @NotNull(message = "Seleccioná la competencia.")
    private Long competenciaId;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String nombre;

    @NotNull(message = "La ponderación es obligatoria.")
    @DecimalMin(value = "0", message = "La ponderación debe estar entre 0 y 10.")
    @DecimalMax(value = "10", message = "La ponderación debe estar entre 0 y 10.")
    @Digits(integer = 10, fraction = 2, message = "La ponderación admite hasta 2 decimales.")
    private BigDecimal ponderacionMinima;
}
