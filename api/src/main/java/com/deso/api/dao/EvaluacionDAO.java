package com.deso.api.dao;

import com.deso.api.model.entity.Evaluacion;
import com.deso.api.model.entity.ModeloCompetencia;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos de las evaluaciones (CU 25 y CU 28).
 */
public interface EvaluacionDAO extends GenericDAO<Evaluacion, Long> {

    /**
     * Inserta la evaluación junto con su modelo y sus cuestionarios (en cascada).
     *
     * @param evaluacion evaluación a persistir.
     * @return evaluación persistida.
     */
    @Override
    Evaluacion guardar(Evaluacion evaluacion);

    /**
     * Busca una evaluación con su puesto y sus cuestionarios (con candidato) ya cargados.
     *
     * @param id identificador de la evaluación.
     * @return {@link Optional} con la evaluación y sus asociaciones cargadas.
     */
    Optional<Evaluacion> buscarConCuestionarios(Long id);

    /**
     * Lista las evaluaciones registradas junto con su puesto y sus cuestionarios.
     *
     * @return lista de evaluaciones ordenadas de la más reciente a la más antigua.
     */
    List<Evaluacion> listarConPuestoYCuestionarios();

    /**
     * Obtiene las competencias congeladas en el modelo de la evaluación indicada.
     *
     * @param evaluacionId identificador de la evaluación.
     * @return lista de competencias del modelo de evaluación.
     */
    List<ModeloCompetencia> listarCompetenciasModelo(Long evaluacionId);
}
