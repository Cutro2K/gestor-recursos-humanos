package com.deso.api.dao.impl;

import com.deso.api.dao.PuestoDAO;
import com.deso.api.model.entity.CompetenciaRequerida;
import com.deso.api.model.entity.Puesto;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PuestoPostgreSQLDAO implements PuestoDAO {

    private final EntityManager entityManager;

    public PuestoPostgreSQLDAO(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Puesto> listarActivos() {
        return entityManager.createQuery(
                "SELECT p FROM Puesto p WHERE p.eliminado = false ORDER BY p.nombre ASC",
                Puesto.class
        ).getResultList();
    }

    @Override
    public List<Puesto> buscar(String codigo, String nombre, String empresa) {
        return entityManager.createQuery("""
                SELECT DISTINCT p FROM Puesto p
                LEFT JOIN FETCH p.competencias cr
                LEFT JOIN FETCH cr.competencia
                WHERE p.eliminado = false
                  AND (:codigo IS NULL OR lower(p.codigo) LIKE :codigo ESCAPE '!')
                  AND (:nombre IS NULL OR lower(p.nombre) LIKE :nombre ESCAPE '!')
                  AND (:empresa IS NULL OR lower(p.empresa) LIKE :empresa ESCAPE '!')
                ORDER BY p.codigo ASC, p.nombre ASC
                """, Puesto.class)
                .setParameter("codigo", patronDeBusqueda(codigo))
                .setParameter("nombre", patronDeBusqueda(nombre))
                .setParameter("empresa", patronDeBusqueda(empresa))
                .getResultList();
    }

    @Override
    public Optional<Puesto> buscarPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return entityManager.createQuery("""
                SELECT p FROM Puesto p
                LEFT JOIN FETCH p.competencias cr
                LEFT JOIN FETCH cr.competencia
                WHERE p.id = :id AND p.eliminado = false
                """, Puesto.class)
                .setParameter("id", id)
                .getResultStream()
                .findFirst();
    }

    @Override
    public List<CompetenciaPonderada> listarCompetenciasRequeridas(Long puestoId) {
        return entityManager.createQuery("""
                SELECT cr FROM CompetenciaRequerida cr
                JOIN FETCH cr.competencia c
                WHERE cr.puesto.id = :puestoId
                ORDER BY lower(c.nombre) ASC
                """, CompetenciaRequerida.class)
                .setParameter("puestoId", puestoId)
                .getResultStream()
                .map(cr -> new CompetenciaPonderada(cr.getCompetencia(), cr.getPonderacionMinima()))
                .toList();
    }

    @Override
    public boolean existePorCodigo(String codigo) {
        return existePorCampo("codigo", codigo);
    }

    @Override
    public boolean existePorNombre(String nombre) {
        return existePorCampo("nombre", nombre);
    }

    @Override
    @Transactional
    public Puesto guardar(Puesto puesto) {
        if (puesto.getId() == null) {
            entityManager.persist(puesto);
            entityManager.flush();
            return puesto;
        }
        Puesto mergeado = entityManager.merge(puesto);
        entityManager.flush();
        return mergeado;
    }

    // Cuenta también los eliminados: el UNIQUE de la tabla no los excluye.
    // `campo` solo recibe las constantes de este DAO, nunca datos del usuario.
    private boolean existePorCampo(String campo, String valor) {
        if (valor == null || valor.isBlank()) {
            return false;
        }

        Long count = entityManager.createQuery(
                        "SELECT count(p) FROM Puesto p WHERE lower(p." + campo + ") = :valor", Long.class)
                .setParameter("valor", valor.strip().toLowerCase(Locale.ROOT))
                .getSingleResult();

        return count != null && count > 0;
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
