package com.deso.api.dao;

import com.deso.api.model.entity.Cuestionario;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos para la entidad {@link Cuestionario}.
 */
public interface CuestionarioDAO extends GenericDAO<Cuestionario, Long> {

    /**
     * Busca un cuestionario por su clave única de ingreso.
     *
     * @param claveIngreso clave de acceso al cuestionario.
     * @return {@link Optional} con el cuestionario encontrado o vacío.
     */
    Optional<Cuestionario> buscarPorClave(String claveIngreso);

    /**
     * Busca un cuestionario activo o en proceso para un candidato específico.
     * Utilizado en la autenticación del candidato (CU 01).
     *
     * @param candidatoId identificador del candidato.
     * @return {@link Optional} con el cuestionario abierto si existe.
     */
    Optional<Cuestionario> buscarActivoOEnProcesoPorCandidato(Long candidatoId);

    /**
     * Busca los cuestionarios activos o en proceso de varios candidatos, con su candidato cargado.
     * Utilizado para avisar quiénes no pueden ser evaluados nuevamente (CU 25, flujo 6.A).
     *
     * @param candidatoIds colección de identificadores de candidatos.
     * @return lista de cuestionarios abiertos encontrados.
     */
    List<Cuestionario> buscarActivosOEnProcesoPorCandidatos(Collection<Long> candidatoIds);

    /**
     * Busca un cuestionario por su identificador primario.
     *
     * @param id identificador primario del cuestionario.
     * @return {@link Optional} con el cuestionario encontrado o vacío.
     */
    @Override
    Optional<Cuestionario> buscarPorId(Long id);

    /**
     * Busca todos los cuestionarios asociados a una lista de IDs de evaluaciones.
     *
     * @param evaluacionIds lista de identificadores de evaluación.
     * @return cuestionarios pertenecientes a las evaluaciones indicadas.
     */
    List<Cuestionario> buscarPorEvaluaciones(List<Long> evaluacionIds);

    /**
     * Suma un acceso si el cuestionario sigue abierto y no llegó al máximo permitido (CU 26).
     * Es una sola operación atómica: dos ingresos simultáneos no pueden tomar el mismo acceso.
     *
     * @param cuestionarioId identificador del cuestionario.
     * @param ingreso fecha y hora del intento de acceso.
     * @return {@code true} si se registró el acceso; {@code false} si ya no quedaban.
     */
    boolean registrarAcceso(Long cuestionarioId, LocalDateTime ingreso);

    /**
     * Pasa a {@code INCOMPLETO} un cuestionario activo o en proceso (CU 26).
     *
     * @param cuestionarioId identificador del cuestionario.
     * @param fechaCambio marca temporal del cambio de estado.
     */
    void marcarIncompleto(Long cuestionarioId, LocalDateTime fechaCambio);

    /**
     * Guarda o actualiza un cuestionario en la base de datos.
     *
     * @param cuestionario entidad cuestionario a persistir.
     * @return cuestionario persistido.
     */
    @Override
    Cuestionario guardar(Cuestionario cuestionario);
}
