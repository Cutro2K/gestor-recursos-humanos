package com.deso.api.dao;

import com.deso.api.model.entity.OpcionRespuesta;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos para las opciones de respuesta e ítems asociados (CU 24, CU 29, CU 30, CU 31).
 */
public interface OpcionRespuestaDAO extends GenericDAO<OpcionRespuesta, Long> {

    /**
     * Busca una opción de respuesta por su identificador cargando sus ítems ordenados.
     *
     * @param id identificador de la opción de respuesta.
     * @return {@link Optional} con la opción encontrada o vacío si no existe.
     */
    @Override
    Optional<OpcionRespuesta> buscarPorId(Long id);

    /**
     * Verifica si existe una opción de respuesta activa con ese nombre.
     *
     * @param nombre nombre a verificar sin distinguir mayúsculas.
     * @return {@code true} si existe una opción activa con ese nombre.
     */
    boolean existeActivaPorNombre(String nombre);

    /**
     * Busca opciones de respuesta activas filtrando por nombre de forma paginada.
     *
     * @param nombre filtro parcial de nombre (opcional).
     * @param offset desplazamiento inicial.
     * @param cantidad límite de resultados.
     * @return lista de opciones activas coincidentes.
     */
    List<OpcionRespuesta> buscarActivasPorNombre(String nombre, Integer offset, Integer cantidad);

    /**
     * Determina si la opción de respuesta está referenciada por al menos una pregunta activa.
     *
     * @param id identificador de la opción de respuesta.
     * @return {@code true} si alguna pregunta no eliminada la utiliza.
     */
    boolean estaEnUso(Long id);

    /**
     * Persiste una nueva opción de respuesta o actualiza una existente.
     *
     * @param opcionRespuesta entidad a guardar.
     * @return opción de respuesta persistida.
     */
    @Override
    OpcionRespuesta guardar(OpcionRespuesta opcionRespuesta);

    /**
     * Realiza la baja lógica de una opción de respuesta.
     *
     * @param id identificador de la opción de respuesta.
     */
    void eliminarLogicamente(Long id);

    /** Sincroniza de inmediato los cambios pendientes con la base de datos. */
    void sincronizar();
}
