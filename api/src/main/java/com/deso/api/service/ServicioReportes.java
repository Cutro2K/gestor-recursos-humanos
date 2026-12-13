package com.deso.api.service;

import com.deso.api.dto.EvaluacionResumenDTO;
import com.deso.api.dto.OrdenMeritoDTO;

import java.util.List;

/**
 * Contrato de servicio para reportes y emisión del Orden de Mérito (CU 28).
 */
public interface ServicioReportes {

    /**
     * Lista las evaluaciones registradas para seleccionar sobre cuál emitir el orden de mérito.
     *
     * @param consultorId identificador del consultor autenticado.
     * @return lista resumida de evaluaciones registradas.
     */
    List<EvaluacionResumenDTO> listarEvaluaciones(Long consultorId);

    /**
     * Calcula y emite el Orden de Mérito de los candidatos evaluados para una evaluación.
     *
     * @param evaluacionId identificador de la evaluación.
     * @param consultorId identificador del consultor autenticado.
     * @return orden de mérito clasificado entre quienes cumplen y no cumplen mínimos.
     */
    OrdenMeritoDTO emitirOrdenMerito(Long evaluacionId, Long consultorId);
}
