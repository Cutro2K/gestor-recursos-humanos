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
public interface PreguntaDAO {

    Optional<Pregunta> buscarPorId(Long id);

    boolean existePorFactorYNombre(Long factorId, String nombre);

    boolean existePorFactorYEnunciado(Long factorId, String enunciado);

    List<Pregunta> buscarConFiltros(
            Long competenciaId,
            Long factorId,
            String nombre,
            String enunciado,
            Boolean activa,
            Integer offset,
            Integer cantidad
    );

    Pregunta guardar(Pregunta pregunta);

    /**
     * Preguntas activas y no eliminadas de factores no eliminados de esas competencias, con su
     * factor, competencia, opción de respuesta e ítems ya cargados.
     */
    List<Pregunta> buscarActivasPorCompetencias(Collection<Long> competenciaIds);

    /** Ponderaciones que otorga cada ítem de opción en esas preguntas (pregunta_item_opcion). */
    List<PreguntaItemOpcion> buscarPonderaciones(Collection<Long> preguntaIds);

    void eliminarPonderacionesPorPregunta(Long preguntaId);

    void guardarPonderaciones(List<PreguntaItemOpcion> ponderaciones);

    /** Baja lógica (CU 23): marca la pregunta como eliminada e inactiva. */
    void eliminarLogicamente(Long id);
}
