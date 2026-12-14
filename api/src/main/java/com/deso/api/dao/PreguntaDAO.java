package com.deso.api.dao;

import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a las preguntas del catálogo: gestión, alta, modificación y baja
 * (CU 20 a CU 23) y evaluación de candidatos (CU 25).
 */
public interface PreguntaDAO extends GenericDAO<Pregunta, Long> {

    /**
     * Busca una pregunta por su identificador primario.
     *
     * @param id identificador de la pregunta.
     * @return {@link Optional} con la pregunta encontrada o vacío.
     */
    @Override
    Optional<Pregunta> buscarPorId(Long id);

    /**
     * Indica si ya existe una pregunta con ese nombre dentro del mismo factor.
     *
     * @param factorId identificador del factor.
     * @param nombre nombre de la pregunta.
     * @return {@code true} si ya existe una pregunta con ese nombre en el factor.
     */
    boolean existePorFactorYNombre(Long factorId, String nombre);

    /**
     * Indica si ya existe una pregunta con ese enunciado dentro del mismo factor.
     *
     * @param factorId identificador del factor.
     * @param enunciado enunciado de la pregunta.
     * @return {@code true} si ya existe una pregunta con ese enunciado en el factor.
     */
    boolean existePorFactorYEnunciado(Long factorId, String enunciado);

    /**
     * Lista preguntas activas/no eliminadas aplicando filtros dinámicos y paginación.
     *
     * @param competenciaId filtro opcional por competencia.
     * @param factorId filtro opcional por factor.
     * @param nombre filtro parcial por nombre de pregunta (opcional).
     * @param enunciado filtro parcial por enunciado (opcional).
     * @param activa filtro opcional por estado activo/inactivo.
     * @param offset desplazamiento inicial.
     * @param cantidad límite de resultados.
     * @return lista de preguntas coincidentes.
     */
    List<Pregunta> buscarConFiltros(
            Long competenciaId,
            Long factorId,
            String nombre,
            String enunciado,
            Boolean activa,
            Integer offset,
            Integer cantidad
    );

    /**
     * Persiste una nueva pregunta o actualiza una existente sincronizando el contexto.
     *
     * @param pregunta entidad pregunta a guardar.
     * @return pregunta persistida.
     */
    @Override
    Pregunta guardar(Pregunta pregunta);

    /**
     * Preguntas activas y no eliminadas de factores no eliminados de esas competencias, con su
     * factor, competencia, opción de respuesta e ítems ya cargados.
     *
     * @param competenciaIds colección de identificadores de competencia.
     * @return preguntas activas disponibles para sortear cuestionarios.
     */
    List<Pregunta> buscarActivasPorCompetencias(Collection<Long> competenciaIds);

    /**
     * Ponderaciones que otorga cada ítem de opción en esas preguntas ({@code pregunta_item_opcion}).
     *
     * @param preguntaIds colección de identificadores de pregunta.
     * @return lista de ponderaciones configuradas para esas preguntas.
     */
    List<PreguntaItemOpcion> buscarPonderaciones(Collection<Long> preguntaIds);

    /**
     * Baja lógica (CU 23): marca la pregunta como eliminada e inactiva.
     *
     * @param id identificador de la pregunta a dar de baja.
     */
    void eliminarLogicamente(Long id);
}
