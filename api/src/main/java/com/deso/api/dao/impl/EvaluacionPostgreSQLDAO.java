package com.deso.api.dao.impl;

import com.deso.api.dao.EvaluacionDAO;
import com.deso.api.model.entity.Evaluacion;
import com.deso.api.model.entity.ModeloCompetencia;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Implementación JPA/PostgreSQL de {@link EvaluacionDAO}.
 */
@Repository
@Transactional(readOnly = true)
public class EvaluacionPostgreSQLDAO extends AbstractJpaDAO<Evaluacion, Long> implements EvaluacionDAO {

    /**
     * Construye el DAO de evaluaciones con el {@link EntityManager} inyectado por constructor.
     *
     * @param entityManager gestor de entidades JPA.
     */
    public EvaluacionPostgreSQLDAO(EntityManager entityManager) {
        super(entityManager, Evaluacion.class, Evaluacion::getId);
    }

    @Override
    public Optional<Evaluacion> buscarConCuestionarios(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return entityManager.createQuery("""
                SELECT DISTINCT e FROM Evaluacion e
                JOIN FETCH e.puesto
                LEFT JOIN FETCH e.cuestionarios cu
                LEFT JOIN FETCH cu.candidato
                WHERE e.id = :id
                """, Evaluacion.class)
                .setParameter("id", id)
                .getResultStream()
                .findFirst();
    }

    @Override
    public List<Evaluacion> listarConPuestoYCuestionarios() {
        return entityManager.createQuery("""
                SELECT DISTINCT e FROM Evaluacion e
                JOIN FETCH e.puesto
                LEFT JOIN FETCH e.cuestionarios
                ORDER BY e.fechaCreacion DESC, e.id DESC
                """, Evaluacion.class)
                .getResultList();
    }

    @Override
    public List<ModeloCompetencia> listarCompetenciasModelo(Long evaluacionId) {
        if (evaluacionId == null) {
            return List.of();
        }
        return entityManager.createQuery("""
                SELECT mc FROM ModeloCompetencia mc
                WHERE mc.modeloEvaluacion.evaluacion.id = :evaluacionId
                ORDER BY mc.id
                """, ModeloCompetencia.class)
                .setParameter("evaluacionId", evaluacionId)
                .getResultList();
    }
}
