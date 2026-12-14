package com.deso.api.dao.impl;

import com.deso.api.dao.GenericDAO;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Implementación base genérica sobre JPA/Hibernate para los DAOs PostgreSQL del sistema.
 * Encapsula la inyección de {@link EntityManager} por constructor, el ciclo estándar de
 * {@code persist}/{@code merge} parametrizado mediante {@link Function} y la consulta segura
 * con retorno {@link Optional}.
 *
 * @param <T> tipo de la entidad JPA gestionada.
 * @param <ID> tipo de su clave primaria.
 */
@Transactional(readOnly = true)
public abstract class AbstractJpaDAO<T, ID> implements GenericDAO<T, ID> {

	protected final EntityManager entityManager;
	private final Class<T> tipoEntidad;
	private final Function<T, ID> extractorId;
	private final boolean sincronizarAlGuardar;

	/**
	 * Construye el DAO base sin sincronización inmediata ({@code flush}) tras guardar.
	 *
	 * @param entityManager gestor de entidades JPA inyectado por Spring.
	 * @param tipoEntidad clase de la entidad gestionada.
	 * @param extractorId función que extrae la clave primaria de la entidad.
	 */
	protected AbstractJpaDAO(EntityManager entityManager, Class<T> tipoEntidad, Function<T, ID> extractorId) {
		this(entityManager, tipoEntidad, extractorId, false);
	}

	/**
	 * Construye el DAO base indicando si debe ejecutar {@code flush()} al persistir o actualizar.
	 *
	 * @param entityManager gestor de entidades JPA inyectado por Spring.
	 * @param tipoEntidad clase de la entidad gestionada.
	 * @param extractorId función que extrae la clave primaria de la entidad.
	 * @param sincronizarAlGuardar {@code true} para forzar {@code entityManager.flush()} en {@link #guardar(Object)}.
	 */
	protected AbstractJpaDAO(
			EntityManager entityManager,
			Class<T> tipoEntidad,
			Function<T, ID> extractorId,
			boolean sincronizarAlGuardar) {
		this.entityManager = entityManager;
		this.tipoEntidad = tipoEntidad;
		this.extractorId = extractorId;
		this.sincronizarAlGuardar = sincronizarAlGuardar;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public Optional<T> buscarPorId(ID id) {
		if (id == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(entityManager.find(tipoEntidad, id));
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public T guardar(T entidad) {
		Objects.requireNonNull(entidad, "La entidad a guardar no puede ser nula.");
		T resultado;
		if (extractorId.apply(entidad) == null) {
			entityManager.persist(entidad);
			resultado = entidad;
		} else {
			resultado = entityManager.merge(entidad);
		}
		if (sincronizarAlGuardar) {
			entityManager.flush();
		}
		return resultado;
	}

	/**
	 * Ejecuta una consulta tipada esperando a lo sumo un único resultado y lo envuelve en {@link Optional}.
	 *
	 * @param consulta consulta JPQL tipada lista para ejecutarse.
	 * @return primer resultado encontrado o {@link Optional#empty()} si no hay coincidencias.
	 */
	protected Optional<T> buscarUnico(TypedQuery<T> consulta) {
		return consulta.setMaxResults(1).getResultStream().findFirst();
	}
}
