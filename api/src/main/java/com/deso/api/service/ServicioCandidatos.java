package com.deso.api.service;

import com.deso.api.dto.ListadoCandidatosDTO;
import com.deso.api.dto.PrevisualizacionCandidatosDTO;
import com.deso.api.dto.ResultadoImportacionCandidatosDTO;

import java.io.IOException;
import java.io.InputStream;

/**
 * Contrato de servicio para la gestión e importación de candidatos (CU 06 y CU 25).
 */
public interface ServicioCandidatos {

	/**
	 * Lista candidatos activos paginados por cursor con filtros opcionales.
	 *
	 * @param apellido filtro parcial por apellido (opcional).
	 * @param nombre filtro parcial por nombre (opcional).
	 * @param nroCandidato filtro exacto por número de candidato (opcional).
	 * @param cursor identificador del último elemento de la página anterior (opcional).
	 * @param limite cantidad máxima de registros por página.
	 * @return página de candidatos activos y cursor siguiente.
	 */
	ListadoCandidatosDTO listarCandidatos(
			String apellido, String nombre, Long nroCandidato, Long cursor, int limite);

	/**
	 * Analiza un archivo CSV de candidatos sin persistir cambios en la base de datos.
	 *
	 * @param archivo flujo de entrada del archivo CSV.
	 * @return resumen de filas válidas, actualizaciones, bajas y errores detectados.
	 * @throws IOException si ocurre un error de lectura del archivo.
	 */
	PrevisualizacionCandidatosDTO previsualizarCSV(InputStream archivo) throws IOException;

	/**
	 * Importa un archivo CSV de candidatos validando cada fila y persistiendo las válidas.
	 *
	 * @param archivo flujo de entrada del archivo CSV.
	 * @return resultado consolidado de altas, actualizaciones, bajas y rechazos.
	 * @throws IOException si ocurre un error de lectura del archivo.
	 */
	ResultadoImportacionCandidatosDTO importarCSV(InputStream archivo) throws IOException;
}
