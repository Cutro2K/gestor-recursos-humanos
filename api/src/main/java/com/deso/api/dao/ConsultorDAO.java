package com.deso.api.dao;

import com.deso.api.model.entity.Consultor;
import java.util.Optional;

/**
 * Contrato de acceso a datos para la entidad {@link Consultor}.
 */
public interface ConsultorDAO extends GenericDAO<Consultor, Long> {
    
    /**
     * Busca un consultor activo por su nombre de usuario (para inicio de sesión en CU 01).
     *
     * @param username nombre de usuario del consultor.
     * @return {@link Optional} con el consultor activo si existe.
     */
    Optional<Consultor> buscarPorUsername(String username);
    /**
     * Busca un consultor por su identificador primario (ID).
     *
     * @param id clave primaria del consultor.
     * @return {@link Optional} con el consultor encontrado o vacío si no existe.
     */
    @Override
    Optional<Consultor> buscarPorId(Long id);
    /**
     * Busca un consultor por su dirección de email (útil para validar unicidad).
     *
     * @param email correo electrónico a buscar.
     * @return {@link Optional} con el consultor activo encontrado o vacío.
     */
    Optional<Consultor> buscarPorEmail(String email);
    /**
     * Inserta un nuevo consultor o actualiza uno existente de forma transaccional.
     *
     * @param consultor entidad consultor a persistir o actualizar.
     * @return consultor persistido.
     */
    @Override
    Consultor guardar(Consultor consultor);
}