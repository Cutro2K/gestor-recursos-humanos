package com.deso.api.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Parámetros operativos de los cuestionarios (CU 25, CU 26 y CU 32),
 * leídos de {@code cuestionario.*} en application.properties.
 *
 * @param instrucciones texto inicial mostrado al candidato antes de comenzar.
 * @param cantidadMaximaAccesos número máximo de ingresos permitidos por cuestionario.
 * @param minutosMaximosActivo minutos de vigencia en estado {@code ACTIVO} antes de vencer.
 * @param minutosMaximosResolucion minutos máximos para completar el cuestionario una vez iniciado.
 * @param preguntasPorBloque cantidad de preguntas incluidas en cada bloque del cuestionario.
 */
@Validated
@ConfigurationProperties("cuestionario")
public record PropiedadesCuestionario(
        @NotBlank String instrucciones,
        @Positive int cantidadMaximaAccesos,
        @Positive int minutosMaximosActivo,
        @Positive int minutosMaximosResolucion,
        @Positive int preguntasPorBloque
) {
}
