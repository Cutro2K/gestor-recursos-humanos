package com.deso.api.dao;

import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Puesto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos para la entidad {@link Puesto} (CU 08, CU 09 y CU 25).
 */
public interface PuestoDAO extends GenericDAO<Puesto, Long> {

    /**
     * Competencia que requiere un puesto junto con la ponderación mínima exigida.
     *
     * @param competencia competencia requerida por el puesto.
     * @param ponderacionMinima puntaje mínimo exigido para la competencia.
     */
    record CompetenciaPonderada(Competencia competencia, BigDecimal ponderacionMinima) {}

    /**
     * Lista los puestos no eliminados ordenados por nombre.
     *
     * @return lista de puestos activos.
     */
    List<Puesto> listarActivos();

    /**
     * Lista los puestos no eliminados cuyo código, nombre y empresa contienen los textos indicados
     * (filtros opcionales, sin distinguir mayúsculas). Trae también sus competencias requeridas.
     *
     * @param codigo filtro parcial por código (opcional).
     * @param nombre filtro parcial por nombre (opcional).
     * @param empresa filtro parcial por empresa (opcional).
     * @return puestos activos coincidentes con sus competencias cargadas.
     */
    List<Puesto> buscar(String codigo, String nombre, String empresa);

    /**
     * Busca un puesto no eliminado por su clave primaria, con sus competencias requeridas.
     *
     * @param id identificador del puesto.
     * @return {@link Optional} con el puesto activo encontrado o vacío si no existe o fue eliminado.
     */
    @Override
    Optional<Puesto> buscarPorId(Long id);

    /**
     * Competencias asociadas al puesto con su ponderación mínima, ordenadas por nombre.
     *
     * @param puestoId identificador del puesto.
     * @return lista de competencias requeridas con su ponderación mínima.
     */
    List<CompetenciaPonderada> listarCompetenciasRequeridas(Long puestoId);

    /**
     * Determina si ya existe un puesto (incluidos los eliminados) con el código especificado.
     *
     * @param codigo código único del puesto.
     * @return {@code true} si existe un puesto con ese código.
     */
    boolean existePorCodigo(String codigo);

    /**
     * Determina si ya existe un puesto (incluidos los eliminados) con el nombre especificado.
     *
     * @param nombre nombre único del puesto.
     * @return {@code true} si existe un puesto con ese nombre.
     */
    boolean existePorNombre(String nombre);

    /**
     * Inserta un nuevo puesto o actualiza uno existente, junto con sus competencias requeridas.
     *
     * @param puesto entidad puesto a guardar.
     * @return puesto persistido.
     */
    @Override
    Puesto guardar(Puesto puesto);
}
