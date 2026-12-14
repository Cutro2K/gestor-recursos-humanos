package com.deso.api.service;

import com.deso.api.dto.BloqueCuestionarioDTO;
import com.deso.api.dto.BloqueRespondidoDTO;
import com.deso.api.dto.CuestionarioDTO;

/**
 * Contrato de servicio para la resolución de cuestionarios por parte del candidato (CU 26).
 */
public interface ServicioCuestionario {

    /**
     * Obtiene el estado actual y las instrucciones del cuestionario del candidato, verificando plazos.
     *
     * @param cuestionarioId identificador del cuestionario.
     * @return estado actual e instrucciones del cuestionario.
     */
    CuestionarioDTO obtenerActivo(Long cuestionarioId);

    /**
     * Inicia el cuestionario aceptando las instrucciones y sorteando sus bloques de preguntas.
     *
     * @param cuestionarioId identificador del cuestionario.
     * @return estado actualizado del cuestionario iniciado.
     */
    CuestionarioDTO iniciarCuestionario(Long cuestionarioId);

    /**
     * Recupera el bloque pendiente actual que debe responder el candidato.
     *
     * @param cuestionarioId identificador del cuestionario.
     * @return bloque actual con sus preguntas y opciones.
     */
    BloqueCuestionarioDTO obtenerBloqueActual(Long cuestionarioId);

    /**
     * Registra las respuestas de un bloque y finaliza el cuestionario si era el último pendiente.
     *
     * @param cuestionarioId identificador del cuestionario.
     * @param datos respuestas seleccionadas para el bloque actual.
     * @return estado actualizado del cuestionario tras guardar el bloque.
     */
    CuestionarioDTO guardarBloque(Long cuestionarioId, BloqueRespondidoDTO datos);

    /**
     * Finaliza el cuestionario cuando todos sus bloques fueron respondidos y calcula los puntajes.
     *
     * @param cuestionarioId identificador del cuestionario.
     * @return estado final del cuestionario completado.
     */
    CuestionarioDTO finalizarCuestionario(Long cuestionarioId);
}
