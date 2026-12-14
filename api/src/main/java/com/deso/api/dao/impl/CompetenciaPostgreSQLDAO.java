package com.deso.api.dao.impl;

import com.deso.api.dao.CompetenciaDAO;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.enums.TipoCompetencia;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Implementación JPA/PostgreSQL de {@link CompetenciaDAO}.
 */
@Repository
@Transactional(readOnly = true)
public class CompetenciaPostgreSQLDAO extends AbstractJpaDAO<Competencia, Long> implements CompetenciaDAO {

    /**
     * Construye el DAO de competencias con sincronización inmediata tras guardar.
     *
     * @param entityManager gestor de entidades JPA.
     */
    public CompetenciaPostgreSQLDAO(EntityManager entityManager) {
        super(entityManager, Competencia.class, Competencia::getId, true);
    }

    @Override
    public List<Competencia> listarActivas(String nombre, String codigo, TipoCompetencia tipo) {
        return entityManager.createQuery("""
                SELECT c FROM Competencia c
                WHERE c.eliminada = false
                  AND (:nombre IS NULL OR lower(c.nombre) LIKE :nombre ESCAPE '!')
                  AND (:codigo IS NULL OR lower(c.codigo) LIKE :codigo ESCAPE '!')
                  AND (:tipo IS NULL OR c.tipo = :tipo)
                ORDER BY c.codigo ASC, c.nombre ASC
                """, Competencia.class)
                .setParameter("nombre", patronDeBusqueda(nombre))
                .setParameter("codigo", patronDeBusqueda(codigo))
                .setParameter("tipo", tipo)
                .getResultList();
    }

    @Override
    public Optional<Competencia> buscarPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        Competencia competencia = entityManager.find(Competencia.class, id);
        if (competencia == null || Boolean.TRUE.equals(competencia.getEliminada())) {
            return Optional.empty();
        }
        return Optional.of(competencia);
    }

    @Override
    public boolean existePorCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return false;
        }

        Long count = entityManager.createQuery("""
                SELECT count(c) FROM Competencia c
                WHERE lower(c.codigo) = lower(:codigo)
                """, Long.class)
                .setParameter("codigo", codigo.strip().toLowerCase(Locale.ROOT))
                .getSingleResult();

        return count != null && count > 0;
    }

    @Override
    public boolean existePorNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return false;
        }

        Long count = entityManager.createQuery("""
                SELECT count(c) FROM Competencia c
                WHERE lower(c.nombre) = lower(:nombre)
                """, Long.class)
                .setParameter("nombre", nombre.strip().toLowerCase(Locale.ROOT))
                .getSingleResult();

        return count != null && count > 0;
    }

    @Override
    public Map<TipoCompetencia, Long> contarActivasPorTipo() {
        Map<TipoCompetencia, Long> totales = new EnumMap<>(TipoCompetencia.class);
        entityManager.createQuery("""
                SELECT c.tipo, count(c) FROM Competencia c
                WHERE c.eliminada = false
                GROUP BY c.tipo
                """, Object[].class)
                .getResultList()
                .forEach(fila -> totales.put((TipoCompetencia) fila[0], (Long) fila[1]));
        return totales;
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
