package com.deso.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Puesto con todos sus datos y competencias requeridas (CU 08 y CU 09). El CU 09 exige todos los
 * datos, descripción incluida. El resumen que usa la evaluación de candidatos es {@link PuestoDTO}.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PuestoDetalleDTO {

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long id;

    @NotBlank(message = "El código del puesto es obligatorio.")
    @Size(max = 20, message = "El código no puede tener más de 20 caracteres.")
    private String codigo;

    @NotBlank(message = "El nombre del puesto es obligatorio.")
    @Size(max = 75, message = "El nombre no puede tener más de 75 caracteres.")
    private String nombre;

    @NotBlank(message = "La descripción del puesto es obligatoria.")
    @Size(max = 1000, message = "La descripción no puede tener más de 1000 caracteres.")
    private String descripcion;

    @NotBlank(message = "La empresa es obligatoria.")
    @Size(max = 100, message = "La empresa no puede tener más de 100 caracteres.")
    private String empresa;

    @NotEmpty(message = "El puesto debe tener al menos una competencia.")
    @Builder.Default
    private List<@NotNull(message = "La competencia no puede ser nula.") @Valid CompetenciaRequeridaDTO> competencias =
            new ArrayList<>();
}
