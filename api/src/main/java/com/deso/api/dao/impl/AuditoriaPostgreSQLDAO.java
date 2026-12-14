package com.deso.api.dao.impl;

import com.deso.api.dao.AuditoriaDAO;
import com.deso.api.model.entity.RegistroAuditoria;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementación JPA/PostgreSQL de {@link AuditoriaDAO}.
 */
@Repository
@Transactional(readOnly = true)
public class AuditoriaPostgreSQLDAO extends AbstractJpaDAO<RegistroAuditoria, Long> implements AuditoriaDAO {

    /**
     * Construye el DAO de auditoría con el {@link EntityManager} inyectado por constructor.
     *
     * @param entityManager gestor de entidades JPA.
     */
    public AuditoriaPostgreSQLDAO(EntityManager entityManager) {
        super(entityManager, RegistroAuditoria.class, RegistroAuditoria::getId);
    }
}
