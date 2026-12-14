package com.deso.api.dao;

import java.util.Optional;

/**
 * Contrato genérico base para el acceso a datos mediante el patrón DAO.
 * Centraliza las operaciones comunes de búsqueda por clave primaria y persistencia
 * para las entidades del dominio, devolviendo {@link Optional} en consultas opcionales.
 *
 * @param <T> tipo de la entidad gestionada por el DAO.
 * @param <ID> tipo del identificador primario de la entidad.
 */
public interface GenericDAO<T, ID> {

	/**
	 * Busca una entidad por su identificador primario.
	 *
	 * @param id identificador primario de la entidad; si es {@code null} devuelve {@link Optional#empty()}.
	 * @return {@link Optional} con la entidad encontrada o vacío si no existe.
	 */
	Optional<T> buscarPorId(ID id);

	/**
	 * Persiste una nueva entidad o actualiza una existente de forma transaccional.
	 *
	 * @param entidad instancia de la entidad a guardar.
	 * @return la entidad persistida o sincronizada en el contexto de persistencia.
	 */
	T guardar(T entidad);
}
