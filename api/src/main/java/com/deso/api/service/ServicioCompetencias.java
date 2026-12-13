package com.deso.api.service;

import com.deso.api.dto.CompetenciaDTO;
import com.deso.api.dto.TotalesCompetenciasDTO;
import com.deso.api.model.enums.TipoCompetencia;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Contrato de servicio para la gestión y alta de competencias (CU 12 y CU 13).
 */
@Validated
public interface ServicioCompetencias {

    /**
     * Registra una nueva competencia validando reglas de unicidad y campos obligatorios.
     *
     * @param datos DTO con los datos de la competencia a registrar.
     * @return competencia persistida con su identificador asignado.
     */
    CompetenciaDTO darDeAlta(@NotNull @Valid CompetenciaDTO datos);

    /**
     * Lista competencias activas aplicando filtros opcionales.
     *
     * @param nombre filtro parcial por nombre (opcional).
     * @param codigo filtro parcial por código (opcional).
     * @param tipo filtro exacto por tipo de competencia (opcional).
     * @return lista de competencias activas.
     */
    List<CompetenciaDTO> listar(String nombre, String codigo, TipoCompetencia tipo);

    /**
     * Obtiene los totales del catálogo de competencias activas discriminados por tipo.
     *
     * @return totales globales de competencias activas.
     */
    TotalesCompetenciasDTO obtenerTotales();

    /**
     * Busca una competencia activa por su identificador.
     *
     * @param id identificador de la competencia.
     * @return DTO de la competencia encontrada.
     */
    CompetenciaDTO buscarPorId(Long id);
}
