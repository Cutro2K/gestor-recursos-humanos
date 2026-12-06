package com.deso.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PonderacionItemDTO {

    @NotNull(message = "El ID del ítem de opción es obligatorio.")
    @Positive(message = "El ID del ítem de opción debe ser positivo.")
    private Long itemOpcionId;

    @NotNull(message = "La ponderación es obligatoria.")
    @DecimalMin(value = "0.00", message = "La ponderación debe ser mayor o igual a 0.")
    private BigDecimal ponderacion;
}
