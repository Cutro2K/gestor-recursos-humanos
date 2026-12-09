package com.deso.api.dao;

import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Puesto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos para la entidad Puesto (CU 08, CU 09 y CU 25).
 */
public interface PuestoDAO {

    /** Competencia que requiere un puesto junto con la ponderación mínima exigida. */
    record CompetenciaPonderada(Competencia competencia, BigDecimal ponderacionMinima) {}

    /** Lista los puestos no eliminados ordenados por nombre. */
    List<Puesto> listarActivos();

    /**
     * Lista los puestos no eliminados cuyo código, nombre y empresa contienen los textos indicados
     * (filtros opcionales, sin distinguir mayúsculas). Trae también sus competencias requeridas.
     */
    List<Puesto> buscar(String codigo, String nombre, String empresa);

    /**
     * Busca un puesto no eliminado por su clave primaria, con sus competencias requeridas.
     */
    Optional<Puesto> buscarPorId(Long id);

    /** Competencias asociadas al puesto con su ponderación mínima, ordenadas por nombre. */
    List<CompetenciaPonderada> listarCompetenciasRequeridas(Long puestoId);

    /**
     * Determina si ya existe un puesto (incluidos los eliminados) con el código especificado.
     */
    boolean existePorCodigo(String codigo);

    /**
     * Determina si ya existe un puesto (incluidos los eliminados) con el nombre especificado.
     */
    boolean existePorNombre(String nombre);

    /**
     * Inserta un nuevo puesto o actualiza uno existente, junto con sus competencias requeridas.
     */
    Puesto guardar(Puesto puesto);
}
