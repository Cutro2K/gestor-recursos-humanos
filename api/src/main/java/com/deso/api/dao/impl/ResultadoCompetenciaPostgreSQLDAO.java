package com.deso.api.dao.impl;

import com.deso.api.dao.ResultadoCompetenciaDAO;
import com.deso.api.model.entity.ResultadoCompetencia;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
@Transactional(readOnly = true)
public class ResultadoCompetenciaPostgreSQLDAO implements ResultadoCompetenciaDAO {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<ResultadoCompetencia> buscarPorEvaluacion(Long evaluacionId) {
        if (evaluacionId == null) {
            return List.of();
        }

        return entityManager.createQuery("""
                SELECT rc FROM ResultadoCompetencia rc
                JOIN FETCH rc.cuestionario c
                JOIN FETCH rc.modeloCompetencia mc
                WHERE c.evaluacion.id = :evaluacionId
                ORDER BY c.id, mc.id
                """, ResultadoCompetencia.class)
                .setParameter("evaluacionId", evaluacionId)
                .getResultList();
    }
}
