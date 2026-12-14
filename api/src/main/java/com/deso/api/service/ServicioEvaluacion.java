package com.deso.api.service;

import com.deso.api.dto.ArchivoDTO;
import com.deso.api.dto.ClaveIngresoDTO;
import com.deso.api.dto.CompetenciaPuestoDTO;
import com.deso.api.dto.EvaluacionDTO;
import com.deso.api.dto.EvaluacionResultadoDTO;
import com.deso.api.dto.PuestoDTO;

import java.util.Collection;
import java.util.List;

/**
 * Contrato de servicio para la evaluación de candidatos y generación de cuestionarios (CU 25).
 */
public interface ServicioEvaluacion {

    /**
     * Lista los puestos activos disponibles para ser evaluados.
     *
     * @return lista resumida de puestos activos.
     */
    List<PuestoDTO> listarPuestosActivos();

    /**
     * Consulta las competencias de un puesto indicando cuáles cuentan con preguntas evaluables.
     *
     * @param puestoId identificador del puesto.
     * @return competencias requeridas del puesto con su ponderación y evaluabilidad.
     */
    List<CompetenciaPuestoDTO> consultarCompetenciasPuesto(Long puestoId);

    /**
     * Verifica que ninguno de los candidatos seleccionados posea un cuestionario abierto.
     *
     * @param candidatoIds colección de identificadores de candidatos a validar.
     */
    void verificarCandidatos(Collection<Long> candidatoIds);

    /**
     * Genera una clave de ingreso única para cada candidato, sin guardarla (CU 25, paso 11).
     *
     * @param candidatoIds identificadores de los candidatos a evaluar.
     * @return una clave por candidato, en el orden recibido y sin repetir candidatos.
     */
    List<ClaveIngresoDTO> generarClaves(Collection<Long> candidatoIds);

    /**
     * Genera la evaluación congelando el modelo del puesto y creando los cuestionarios de acceso.
     *
     * @param datos puesto y candidatos seleccionados para evaluar.
     * @param consultorId identificador del consultor autenticado que emite la evaluación.
     * @return resultado de la evaluación con las credenciales generadas.
     */
    EvaluacionResultadoDTO evaluarCandidatos(EvaluacionDTO datos, Long consultorId);

    /**
     * Exporta las claves de ingreso de una evaluación en formato de planilla Excel.
     *
     * @param evaluacionId identificador de la evaluación.
     * @return archivo binario generado con su nombre y tipo MIME.
     */
    ArchivoDTO exportarClavesExcel(Long evaluacionId);
}
