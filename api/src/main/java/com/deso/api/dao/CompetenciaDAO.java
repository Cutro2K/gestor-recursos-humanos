package com.deso.api.dao;

import com.deso.api.model.entity.Competencia;
import com.deso.api.model.enums.TipoCompetencia;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Contrato de acceso a datos para la entidad {@link Competencia} (CU 13).
 */
public interface CompetenciaDAO extends GenericDAO<Competencia, Long> {

    /**
     * Lista competencias activas con filtros opcionales de nombre, código y tipo.
     *
     * @param nombre filtro parcial por nombre (opcional).
     * @param codigo filtro parcial por código (opcional).
     * @param tipo filtro exacto por tipo de competencia (opcional).
     * @return lista de competencias activas ordenadas por código y nombre.
     */
    List<Competencia> listarActivas(String nombre, String codigo, TipoCompetencia tipo);

    /**
     * Busca una competencia activa por su clave primaria.
     *
     * @param id identificador de la competencia.
     * @return {@link Optional} con la competencia si existe y no fue dada de baja.
     */
    @Override
    Optional<Competencia> buscarPorId(Long id);

    /**
     * Determina si ya existe una competencia con el código especificado.
     *
     * @param codigo código único a verificar.
     * @return {@code true} si existe una competencia con ese código.
     */
    boolean existePorCodigo(String codigo);

    /**
     * Determina si ya existe una competencia con el nombre especificado.
     *
     * @param nombre nombre único a verificar.
     * @return {@code true} si existe una competencia con ese nombre.
     */
    boolean existePorNombre(String nombre);

    /**
     * Cuenta las competencias activas agrupadas por tipo. Los tipos sin competencias no aparecen.
     *
     * @return mapa con la cantidad de competencias activas por cada {@link TipoCompetencia}.
     */
    Map<TipoCompetencia, Long> contarActivasPorTipo();

    /**
     * Inserta una nueva competencia o actualiza una existente sincronizando el contexto.
     *
     * @param competencia entidad a persistir o actualizar.
     * @return competencia persistida.
     */
    @Override
    Competencia guardar(Competencia competencia);
}
