package com.deso.api.dto;

import com.deso.api.model.enums.EstadoCuestionario;

/**
 * Estado del cuestionario del candidato y datos de la pantalla de instrucciones (CU 26).
 * {@code mensaje} trae el aviso de los flujos alternativos (1.A, 1.B) o el de finalización.
 */
public record CuestionarioDTO(
        Long id,
        EstadoCuestionario estado,
        String puesto,
        String instrucciones,
        Integer bloqueActual,
        Integer totalBloques,
        Integer cantidadAccesos,
        Integer cantidadMaximaAccesos,
        Integer tiempoMaximoMinutos,
        String mensaje
) {
}
