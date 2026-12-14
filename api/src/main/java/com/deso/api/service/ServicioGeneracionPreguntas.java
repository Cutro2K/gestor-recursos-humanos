package com.deso.api.service;

import com.deso.api.dto.PreguntaDTO;

/**
 * Contrato de servicio para generar con IA el borrador de una pregunta del banco
 * ([GENERAR CON IA] del CU 21).
 */
public interface ServicioGeneracionPreguntas {

    /**
     * Genera el borrador de una pregunta para el factor, que se responde con la opción de
     * respuesta indicada. El borrador no se guarda: el consultor lo revisa y lo da de alta con el
     * CU 21.
     *
     * @param factorId          factor que mide la pregunta.
     * @param opcionRespuestaId opción de respuesta con la que se contesta.
     * @return DTO de la pregunta sin ID, con las ponderaciones sumando 10.
     */
    PreguntaDTO generarBorrador(Long factorId, Long opcionRespuestaId);
}
