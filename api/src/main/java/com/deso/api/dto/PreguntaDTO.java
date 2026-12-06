package com.deso.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PreguntaDTO {

    private Long id;

    private Long competenciaId;

    private Long factorId;

    @NotNull(message = "La opción de respuesta es obligatoria.")
    @Positive(message = "El ID de la opción de respuesta debe ser positivo.")
    private Long opcionRespuestaId;

    @NotBlank(message = "El nombre de la pregunta es obligatorio.")
    @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.")
    private String nombre;

    @NotBlank(message = "La pregunta (enunciado) es obligatoria.")
    @Size(max = 255, message = "La pregunta no puede superar los 255 caracteres.")
    private String enunciado;

    private String descripcion;

    private Boolean activa;

    @NotEmpty(message = "Debe ingresar las ponderaciones de las opciones de respuesta.")
    private List<@NotNull @Valid PonderacionItemDTO> ponderaciones;
}