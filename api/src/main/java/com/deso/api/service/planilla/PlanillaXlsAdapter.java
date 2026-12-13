package com.deso.api.service.planilla;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Adaptador (patrón <b>Adapter</b>) de Apache POI a {@link ExportadorPlanilla}: genera un
 * libro Excel 97-2003 (.xls, la extensión que pide el CU 25).
 *
 * <p>Distribución de la hoja: los datos del encabezado ocupan las primeras filas (etiqueta en
 * negrita en la columna A, valor en la B), sigue una fila vacía, los títulos de columna en
 * negrita y después las filas de datos. Las columnas se ajustan al contenido.
 */
@Component
public class PlanillaXlsAdapter implements ExportadorPlanilla {

    static final String TIPO_MIME_XLS = "application/vnd.ms-excel";

    /**
     * Exporta la planilla tabular recibida a un archivo Excel 97-2003 ({@code .xls}).
     *
     * @param planilla estructura tabular con encabezado, columnas y filas.
     * @return contenido binario del libro {@code .xls}.
     */
    @Override
    public byte[] exportar(Planilla planilla) {
        try (Workbook libro = new HSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet(planilla.nombreHoja());
            CellStyle negrita = estiloNegrita(libro);

            int numeroFila = 0;
            for (Planilla.Dato dato : planilla.datos()) {
                Row fila = hoja.createRow(numeroFila++);
                escribir(fila, 0, dato.etiqueta(), negrita);
                escribir(fila, 1, dato.valor(), null);
            }
            if (!planilla.datos().isEmpty()) {
                numeroFila++;
            }

            escribirFila(hoja.createRow(numeroFila++), planilla.columnas(), negrita);
            for (List<String> valores : planilla.filas()) {
                escribirFila(hoja.createRow(numeroFila++), valores, null);
            }
            for (int columna = 0; columna < planilla.columnas().size(); columna++) {
                hoja.autoSizeColumn(columna);
            }

            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo generar el archivo Excel.", e);
        }
    }

    @Override
    public String tipoMime() {
        return TIPO_MIME_XLS;
    }

    private static CellStyle estiloNegrita(Workbook libro) {
        CellStyle estilo = libro.createCellStyle();
        Font fuente = libro.createFont();
        fuente.setBold(true);
        estilo.setFont(fuente);
        return estilo;
    }

    private static void escribirFila(Row fila, List<String> valores, CellStyle estilo) {
        for (int i = 0; i < valores.size(); i++) {
            escribir(fila, i, valores.get(i), estilo);
        }
    }

    private static void escribir(Row fila, int columna, String valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(valor);
        if (estilo != null) {
            celda.setCellStyle(estilo);
        }
    }
}
