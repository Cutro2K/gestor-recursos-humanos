package com.deso.api.service;

import com.deso.api.dto.FactorDTO;
import com.deso.api.dto.ListadoGestorFactoresDTO;

import java.util.List;

/**
 * Contrato de servicio para la gestión de factores de evaluación (CU 16 a CU 19).
 */
public interface ServicioFactores {

    /**
     * Registra un nuevo factor asociado a una competencia activa.
     *
     * @param datos DTO con código, nombre, orden, descripción y competencia padre.
     * @return DTO del factor persistido.
     */
    FactorDTO darDeAlta(FactorDTO datos);

    /**
     * Realiza la baja lógica de un factor existente.
     *
     * @param id identificador del factor a dar de baja.
     */
    void eliminarLogicamente(Long id);

    /**
     * Actualiza los datos editables de un factor existente.
     *
     * @param newFactor DTO con los nuevos valores del factor.
     * @return DTO del factor actualizado.
     */
    FactorDTO actualizar(FactorDTO newFactor);

    /**
     * Busca factores activos filtrando por nombre de competencia y/o nombre de factor.
     *
     * @param nombreCompetencia filtro parcial por nombre de competencia (opcional).
     * @param nombreFactor filtro parcial por nombre de factor (opcional).
     * @param offset desplazamiento inicial de paginación.
     * @param cantidad cantidad máxima de resultados.
     * @return lista paginada de factores activos.
     */
    List<ListadoGestorFactoresDTO> buscarPorNombres(
            String nombreCompetencia,
            String nombreFactor,
            Integer offset,
            Integer cantidad
    );

    /**
     * Lista los factores activos pertenecientes a una competencia determinada.
     *
     * @param competenciaId identificador de la competencia.
     * @return lista de factores activos ordenados por su orden configurado.
     */
    List<FactorDTO> listarPorCompetencia(Long competenciaId);

    /**
     * Busca un factor activo por su identificador.
     *
     * @param id identificador del factor.
     * @return DTO del factor encontrado.
     */
    FactorDTO buscarPorId(Long id);
}
