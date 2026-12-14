package com.deso.api.dao;

import com.deso.api.model.entity.RegistroAuditoria;

/**
 * Contrato de acceso a datos para persistir Registros de Auditoría ante bajas de catálogo.
 */
public interface AuditoriaDAO extends GenericDAO<RegistroAuditoria, Long> {

    /**
     * Persiste un Registro de Auditoría y devuelve la entidad con su identificador asignado.
     *
     * @param registro entidad de auditoría a registrar.
     * @return registro persistido con su identificador asignado.
     */
    @Override
    RegistroAuditoria guardar(RegistroAuditoria registro);
}
