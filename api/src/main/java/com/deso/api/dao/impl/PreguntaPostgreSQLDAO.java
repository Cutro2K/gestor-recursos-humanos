package com.deso.api.dao.impl;

import com.deso.api.dao.PreguntaDAO;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PreguntaPostgreSQLDAO implements PreguntaDAO {

    private final EntityManager entityManager;

    public PreguntaPostgreSQLDAO(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Pregunta> buscarPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(entityManager.find(Pregunta.class, id));
    }

    @Override
    public boolean existePorFactorYNombre(Long factorId, String nombre) {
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
    public List<Pregunta> buscarConFiltros(
            Long competenciaId,
            Long factorId,
            String nombre,
            String enunciado,
            Boolean activa,
            Integer offset,
            Integer cantidad
    ) {
        int primerResultado = (offset != null && offset >= 0) ? offset : 0;
        int maxResultados = (cantidad != null && cantidad > 0) ? cantidad : 50;

        return entityManager.createQuery("""
                SELECT p FROM Pregunta p
                JOIN FETCH p.factor f
                JOIN FETCH f.competencia c
                JOIN FETCH p.opcionRespuesta o
                WHERE p.eliminada = false
                  AND (:competenciaId IS NULL OR c.id = :competenciaId)
                  AND (:factorId IS NULL OR f.id = :factorId)
                  AND (:nombre IS NULL OR lower(p.nombre) LIKE :nombre ESCAPE '!')
                  AND (:enunciado IS NULL OR lower(p.enunciado) LIKE :enunciado ESCAPE '!')
                  AND (:activa IS NULL OR p.activa = :activa)
                ORDER BY p.nombre ASC, p.id ASC
                """, Pregunta.class)
                .setParameter("competenciaId", competenciaId)
                .setParameter("factorId", factorId)
                .setParameter("nombre", patronDeBusqueda(nombre))
                .setParameter("enunciado", patronDeBusqueda(enunciado))
                .setParameter("activa", activa)
                .setFirstResult(primerResultado)
                .setMaxResults(maxResultados)
                .getResultList();
    }

    @Override
    @Transactional
    public Pregunta guardar(Pregunta pregunta) {
        if (pregunta.getId() == null) {
            entityManager.persist(pregunta);
            entityManager.flush();
            return pregunta;
        }
        Pregunta mergeada = entityManager.merge(pregunta);
        entityManager.flush();
        return mergeada;
    }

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

        // Los ítems se traen aparte, una fila por opción: varias preguntas comparten la misma
        // opción de respuesta y traerlos en la consulta anterior los repetía en la colección.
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

    private String patronDeBusqueda(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String texto = valor.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + texto + "%";
    }
}
