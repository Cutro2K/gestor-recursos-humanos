package com.deso.api.dao.impl;

import com.deso.api.dao.ConsultorDAO;
import com.deso.api.model.entity.Consultor;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Implementación JPA/PostgreSQL de {@link ConsultorDAO}.
 */
@Repository
@Transactional(readOnly = true)
public class ConsultorPostgreSQLDAO extends AbstractJpaDAO<Consultor, Long> implements ConsultorDAO {

    /**
     * Construye el DAO de consultores con el {@link EntityManager} inyectado por constructor.
     *
     * @param entityManager gestor de entidades JPA.
     */
    public ConsultorPostgreSQLDAO(EntityManager entityManager) {
        super(entityManager, Consultor.class, Consultor::getId);
    }

    @Override
    public Optional<Consultor> buscarPorUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }

        return buscarUnico(entityManager.createQuery("""
                SELECT c FROM Consultor c
                WHERE c.username = :username
                  AND c.activo = true
                """, Consultor.class)
                .setParameter("username", username.strip()));
    }

    @Override
    public Optional<Consultor> buscarPorEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return buscarUnico(entityManager.createQuery("""
                SELECT c FROM Consultor c
                WHERE lower(c.email) = lower(:email)
                  AND c.activo = true
                """, Consultor.class)
                .setParameter("email", email.strip()));
    }
}