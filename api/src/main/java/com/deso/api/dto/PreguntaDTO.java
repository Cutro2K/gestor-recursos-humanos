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

/**
 * Pregunta del banco (CU 20 a CU 23). Se usa para el alta (POST), el detalle (GET /{id}) y la
 * modificación (PUT /{id}). {@code competenciaId} es solo de salida: la competencia se deduce del factor.
 * {@code factorId} solo es obligatorio en el alta (grupo {@link Alta}); en la modificación el factor
 * queda fijo y se ignora el valor recibido.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PreguntaDTO {

    /** Grupo de validación exclusivo del alta (POST /api/preguntas). */
    public interface Alta {
    }

    private Long id;

    private Long competenciaId;

    @NotNull(message = "El factor es obligatorio.", groups = Alta.class)
    private Long factorId;

    @NotNull(message = "La opción de respuesta es obligatoria.")
    @Positive(message = "El ID de la opción de respuesta debe ser positivo.")
    private Long opcionRespuestaId;

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.")
    private String nombre;

    @NotBlank(message = "El enunciado es obligatorio.")
    @Size(max = 255, message = "El enunciado no puede superar los 255 caracteres.")
    private String enunciado;

    @Size(max = 200, message = "La descripción no puede superar los 200 caracteres.")
    private String descripcion;

    private Boolean activa;

    @NotEmpty(message = "Debe asignar ponderaciones a los ítems de la opción de respuesta.")
    private List<@NotNull @Valid PonderacionDTO> ponderaciones;
}
