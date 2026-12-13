package com.deso.api.service;

import com.deso.api.dto.PuestoDetalleDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Contrato de servicio para la gestión y alta de puestos (CU 08 y CU 09).
 */
@Validated
public interface ServicioPuestos {

    /**
     * Registra un nuevo puesto junto con sus competencias requeridas y ponderaciones mínimas.
     *
     * @param datos DTO del puesto a registrar.
     * @return DTO del puesto persistido con sus competencias asociadas.
     */
    PuestoDetalleDTO darDeAlta(@NotNull @Valid PuestoDetalleDTO datos);

    /**
     * Busca puestos activos filtrando opcionalmente por código, nombre y empresa.
     *
     * @param codigo filtro parcial por código (opcional).
     * @param nombre filtro parcial por nombre (opcional).
     * @param empresa filtro parcial por empresa (opcional).
     * @return lista de puestos activos coincidentes.
     */
    List<PuestoDetalleDTO> buscar(String codigo, String nombre, String empresa);

    /**
     * Obtiene un puesto activo por su identificador primario.
     *
     * @param id identificador del puesto.
     * @return DTO detallado del puesto encontrado.
     */
    PuestoDetalleDTO buscarPorId(Long id);
}
