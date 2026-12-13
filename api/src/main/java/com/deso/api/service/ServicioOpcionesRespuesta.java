package com.deso.api.service;

import com.deso.api.dto.ListadoOpcionRespuestaDTO;
import com.deso.api.dto.OpcionRespuestaDTO;

import java.util.List;

/**
 * Contrato de servicio para la gestión de opciones de respuesta (CU 24, CU 29, CU 30 y CU 31).
 */
public interface ServicioOpcionesRespuesta {

    /**
     * Registra una nueva opción de respuesta junto con sus ítems ordenados.
     *
     * @param datos DTO con nombre, descripción e ítems de la opción de respuesta.
     * @return DTO de la opción persistida.
     */
    OpcionRespuestaDTO darDeAlta(OpcionRespuestaDTO datos);

    /**
     * Modifica la descripción y los ítems existentes de una opción de respuesta activa.
     *
     * @param datos DTO con los cambios solicitados.
     * @return DTO de la opción actualizada.
     */
    OpcionRespuestaDTO actualizar(OpcionRespuestaDTO datos);

    /**
     * Da de baja lógicamente una opción de respuesta sin uso y registra auditoría.
     *
     * @param id identificador de la opción de respuesta.
     * @param consultorId identificador del consultor autenticado.
     */
    void eliminarLogicamente(Long id, Long consultorId);

    /**
     * Indica si la opción de respuesta activa está siendo utilizada por alguna pregunta activa.
     *
     * @param id identificador de la opción de respuesta.
     * @return {@code true} si existe al menos una pregunta no eliminada asociada.
     */
    boolean estaEnUso(Long id);

    /**
     * Busca opciones de respuesta activas filtrando por nombre de manera paginada.
     *
     * @param nombre filtro parcial por nombre (opcional).
     * @param offset desplazamiento inicial.
     * @param cantidad cantidad máxima de resultados.
     * @return listado resumido de opciones de respuesta activas.
     */
    List<ListadoOpcionRespuestaDTO> buscarPorNombre(String nombre, Integer offset, Integer cantidad);

    /**
     * Obtiene el detalle completo de una opción de respuesta activa por su identificador.
     *
     * @param id identificador de la opción de respuesta.
     * @return DTO detallado con sus ítems ordenados.
     */
    OpcionRespuestaDTO buscarPorId(Long id);
}
