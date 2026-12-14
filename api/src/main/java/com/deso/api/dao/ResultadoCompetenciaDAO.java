package com.deso.api.dao;

import com.deso.api.model.entity.ResultadoCompetencia;

import java.util.List;

/**
 * Contrato de acceso a datos para los puntajes obtenidos por competencia (CU 28).
 */
public interface ResultadoCompetenciaDAO {

    /**
     * Recupera los resultados por competencia de todos los cuestionarios de una evaluación,
     * con el cuestionario y la competencia del modelo ya cargados.
     */
    List<ResultadoCompetencia> buscarPorEvaluacion(Long evaluacionId);
}
