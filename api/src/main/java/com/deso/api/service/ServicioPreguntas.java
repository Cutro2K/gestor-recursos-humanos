package com.deso.api.service;

import com.deso.api.dto.ListadoPreguntaDTO;
import com.deso.api.dto.PreguntaDTO;

import java.util.List;

/**
 * Contrato de servicio para la gestión del banco de preguntas (CU 20 a CU 23).
 */
public interface ServicioPreguntas {

    /**
     * Da de alta una nueva pregunta asociada a un factor y una opción de respuesta con ponderaciones.
     *
     * @param datos DTO con los datos y ponderaciones de la pregunta.
     * @return DTO de la pregunta persistida.
     */
    PreguntaDTO darDeAlta(PreguntaDTO datos);

    /**
     * Lista preguntas no eliminadas aplicando filtros dinámicos y paginación.
     *
     * @param competenciaId filtro opcional por competencia.
     * @param factorId filtro opcional por factor.
     * @param nombre filtro parcial por nombre (opcional).
     * @param enunciado filtro parcial por enunciado (opcional).
     * @param activa filtro opcional por estado activo/inactivo.
     * @param offset desplazamiento inicial.
     * @param cantidad cantidad máxima de resultados.
     * @return lista paginada de preguntas coincidentes.
     */
    List<ListadoPreguntaDTO> buscarConFiltros(
            Long competenciaId,
            Long factorId,
            String nombre,
            String enunciado,
            Boolean activa,
            Integer offset,
            Integer cantidad
    );

    /**
     * Obtiene el detalle completo de una pregunta no eliminada por su identificador.
     *
     * @param id identificador de la pregunta.
     * @return DTO completo con sus ponderaciones ordenadas.
     */
    PreguntaDTO buscarPorId(Long id);

    /**
     * Actualiza los datos editables, opción de respuesta y ponderaciones de una pregunta existente.
     *
     * @param datos DTO con los valores actualizados.
     * @return DTO de la pregunta modificada.
     */
    PreguntaDTO actualizar(PreguntaDTO datos);

    /**
     * Realiza la baja lógica de una pregunta y registra el evento en auditoría.
     *
     * @param id identificador de la pregunta.
     * @param consultorId identificador del consultor autenticado.
     */
    void eliminarLogicamente(Long id, Long consultorId);
}
