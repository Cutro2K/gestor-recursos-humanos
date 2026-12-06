package com.deso.api.dao;

import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PreguntaDAO {

    List<Pregunta> buscarActivasPorCompetencias(Collection<Long> competenciaIds);

    List<PreguntaItemOpcion> buscarPonderaciones(Collection<Long> preguntaIds);

    Optional<Pregunta> buscarPorId(Long id);

    boolean existePorFactorYNombre(Long factorId, String nombre);

    boolean existePorFactorYEnunciado(Long factorId, String enunciado);

    Pregunta guardar(Pregunta pregunta);

    void eliminarPonderacionesPorPregunta(Long preguntaId);

    void guardarPonderaciones(List<PreguntaItemOpcion> ponderaciones);

    void eliminarLogicamente(Long id);
}