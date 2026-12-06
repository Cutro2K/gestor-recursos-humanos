package com.deso.api.dao.impl;

import com.deso.api.dao.PreguntaDAO;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PreguntaPostgreSQLDAO implements PreguntaDAO {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Pregunta> buscarActivasPorCompetencias(Collection<Long> competenciaIds) {
        if (competenciaIds == null || competenciaIds.isEmpty()) {
            return List.of();
        }
        List<Pregunta> preguntas = entityManager.createQuery("""
                SELECT p FROM Pregunta p
                JOIN FETCH p.factor f
                JOIN FETCH f.competencia c
                JOIN FETCH p.opcionRespuesta o
                WHERE p.activa = true AND p.eliminada = false
                  AND f.eliminado = false
                  AND c.id IN :competenciaIds
                ORDER BY p.id ASC
                """, Pregunta.class)
                .setParameter("competenciaIds", competenciaIds)
                .getResultList();

        List<Long> opcionIds = preguntas.stream().map(p -> p.getOpcionRespuesta().getId()).distinct().toList();
        if (!opcionIds.isEmpty()) {
            entityManager.createQuery(
                    "SELECT DISTINCT o FROM OpcionRespuesta o LEFT JOIN FETCH o.items WHERE o.id IN :ids",
                    OpcionRespuesta.class)
                    .setParameter("ids", opcionIds)
                    .getResultList();
        }
        return preguntas;
    }

    @Override
    public List<PreguntaItemOpcion> buscarPonderaciones(Collection<Long> preguntaIds) {
        if (preguntaIds == null || preguntaIds.isEmpty()) {
            return List.of();
        }
        return entityManager.createQuery(
                "SELECT pio FROM PreguntaItemOpcion pio WHERE pio.id.preguntaId IN :preguntaIds",
                PreguntaItemOpcion.class)
                .setParameter("preguntaIds", preguntaIds)
                .getResultList();
    }

    @Override
    public Optional<Pregunta> buscarPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return entityManager.createQuery("""
                SELECT p FROM Pregunta p
                JOIN FETCH p.factor f
                JOIN FETCH f.competencia c
                JOIN FETCH p.opcionRespuesta o
                WHERE p.id = :id
                """, Pregunta.class)
                .setParameter("id", id)
                .getResultList()
                .stream()
                .findFirst();
    }

    @Override
    public boolean existePorFactorYNombre(Long factorId, String nombre) {
        if (factorId == null || nombre == null || nombre.isBlank()) {
            return false;
        }
        Long count = entityManager.createQuery("""
                SELECT COUNT(p) FROM Pregunta p
                WHERE p.factor.id = :factorId
                  AND lower(p.nombre) = lower(:nombre)
                """, Long.class)
                .setParameter("factorId", factorId)
                .setParameter("nombre", nombre.strip())
                .getSingleResult();
        return count > 0;
    }

    @Override
    public boolean existePorFactorYEnunciado(Long factorId, String enunciado) {
        if (factorId == null || enunciado == null || enunciado.isBlank()) {
            return false;
        }
        Long count = entityManager.createQuery("""
                SELECT COUNT(p) FROM Pregunta p
                WHERE p.factor.id = :factorId
                  AND lower(p.enunciado) = lower(:enunciado)
                """, Long.class)
                .setParameter("factorId", factorId)
                .setParameter("enunciado", enunciado.strip())
                .getSingleResult();
        return count > 0;
    }

    @Override
    @Transactional
    public Pregunta guardar(Pregunta pregunta) {
        if (pregunta.getId() == null) {
            entityManager.persist(pregunta);
            return pregunta;
        }
        return entityManager.merge(pregunta);
    }

    @Override
    @Transactional
    public void eliminarPonderacionesPorPregunta(Long preguntaId) {
        if (preguntaId == null) {
            return;
        }
        entityManager.createQuery("DELETE FROM PreguntaItemOpcion pio WHERE pio.id.preguntaId = :preguntaId")
                .setParameter("preguntaId", preguntaId)
                .executeUpdate();
        entityManager.flush();
    }

    @Override
    @Transactional
    public void guardarPonderaciones(List<PreguntaItemOpcion> ponderaciones) {
        for (PreguntaItemOpcion pio : ponderaciones) {
            entityManager.persist(pio);
        }
        entityManager.flush();
    }

    @Override
    @Transactional
    public void eliminarLogicamente(Long id) {
        if (id == null) {
            return;
        }
        Pregunta pregunta = entityManager.find(Pregunta.class, id);
        if (pregunta != null) {
            pregunta.setEliminada(true);
            pregunta.setActiva(false);
        }
    }
}