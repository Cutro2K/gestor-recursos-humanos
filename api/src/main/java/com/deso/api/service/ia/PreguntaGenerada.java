package com.deso.api.service.ia;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Respuesta del modelo, tal como llega: todavía no está validada ni normalizada.
 *
 * @param ponderaciones puntaje propuesto para cada ítem, por descripción del ítem
 */
public record PreguntaGenerada(String nombre, String enunciado, String descripcion,
                               Map<String, BigDecimal> ponderaciones) {
}
