package com.deso.api.dao;

import com.deso.api.model.entity.Factor;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos para la entidad {@link Factor} (CU 16 a CU 19).
 */
public interface FactorDAO extends GenericDAO<Factor, Long> {
    
    /**
     * Busca un factor por su clave primaria sin filtrar por baja lógica.
     *
     * @param id identificador del factor.
     * @return {@link Optional} con el factor encontrado o vacío si no existe.
     */
    @Override
    Optional<Factor> buscarPorId(Long id);
    
    /**
     * Verifica si existe algún factor con el código indicado.
     *
     * @param codigo código del factor a comprobar.
     * @return {@code true} si ya existe un factor con ese código.
     */
    boolean existePorCodigo(String codigo);
    
    /**
     * Verifica si existe algún factor con el nombre indicado.
     *
     * @param nombre nombre del factor a comprobar.
     * @return {@code true} si ya existe un factor con ese nombre.
     */
    boolean existePorNombre(String nombre);
    
    /**
     * Verifica si una competencia ya posee un factor activo en el orden indicado.
     *
     * @param competenciaId identificador de la competencia padre.
     * @param orden número de orden dentro de la competencia.
     * @return {@code true} si el orden ya está ocupado por un factor activo.
     */
    boolean existePorCompetenciaYOrden(Long competenciaId, Integer orden);
    
    /**
     * Lista los factores activos pertenecientes a una competencia ordenados por {@code orden}.
     *
     * @param competenciaId identificador de la competencia.
     * @return lista de factores activos de esa competencia.
     */
    List<Factor> listarActivosPorCompetencia(Long competenciaId);

    /**
     * Busca factores activos filtrando opcionalmente por nombre de competencia y/o nombre de factor.
     *
     * @param nombreCompetencia filtro parcial por nombre de competencia (opcional).
     * @param nombreFactor filtro parcial por nombre de factor (opcional).
     * @param offset desplazamiento inicial de paginación.
     * @param cantidad cantidad máxima de resultados.
     * @return página de factores activos que cumplen los criterios.
     */
    List<Factor> buscarPorNombres(String nombreCompetencia, String nombreFactor, Integer offset, Integer cantidad);

    /**
     * Persiste un nuevo factor o actualiza uno existente.
     *
     * @param factor entidad factor a guardar.
     * @return factor persistido.
     */
    @Override
    Factor guardar(Factor factor);

    /**
     * Realiza la baja lógica de un factor marcándolo como eliminado.
     *
     * @param id identificador del factor a dar de baja.
     */
    void eliminarLogicamente(Long id);
}