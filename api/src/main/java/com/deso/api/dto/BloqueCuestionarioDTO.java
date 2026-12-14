package com.deso.api.dto;

import java.util.List;

/** Paso del wizard del CU 26: bloque pendiente con sus preguntas y opciones, sin ponderaciones. */
public record BloqueCuestionarioDTO(
        Long id,
        Integer numero,
        Integer totalBloques,
        Boolean ultimo,
        List<PreguntaCuestionarioDTO> preguntas
) {
}
