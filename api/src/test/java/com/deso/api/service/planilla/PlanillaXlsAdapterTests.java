package com.deso.api.service.planilla;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Patrón Adapter: la planilla independiente del formato se traduce a un .xls de Apache POI. */
class PlanillaXlsAdapterTests {

    private final ExportadorPlanilla exportador = new PlanillaXlsAdapter();

    @Test
    void escribeEncabezadoFilaVaciaTitulosYFilas() throws IOException {
        Planilla planilla = new Planilla(
                "Claves de ingreso",
                List.of(new Planilla.Dato("Función o puesto", "Analista (Acme)"),
                        new Planilla.Dato("Fecha de generación", "29/10/2026 10:00")),
                List.of("Apellido", "Nombre", "Clave"),
                List.of(List.of("Pérez", "Juan", "A2B3C4D5"), List.of("Gómez", "Ana", "Z9Y8X7W6")));

        try (Workbook libro = leer(exportador.exportar(planilla))) {
            Sheet hoja = libro.getSheet("Claves de ingreso");
            assertThat(hoja).isNotNull();
            assertThat(texto(hoja, 0, 0)).isEqualTo("Función o puesto");
            assertThat(texto(hoja, 0, 1)).isEqualTo("Analista (Acme)");
            assertThat(texto(hoja, 1, 1)).isEqualTo("29/10/2026 10:00");
            assertThat(hoja.getRow(2)).isNull();
            assertThat(texto(hoja, 3, 2)).isEqualTo("Clave");
            assertThat(texto(hoja, 4, 0)).isEqualTo("Pérez");
            assertThat(texto(hoja, 5, 2)).isEqualTo("Z9Y8X7W6");
            assertThat(hoja.getLastRowNum()).isEqualTo(5);

            assertThat(negrita(libro, hoja.getRow(0).getCell(0))).isTrue();
            assertThat(negrita(libro, hoja.getRow(0).getCell(1))).isFalse();
            assertThat(negrita(libro, hoja.getRow(3).getCell(0))).isTrue();
            assertThat(negrita(libro, hoja.getRow(4).getCell(0))).isFalse();
        }
    }

    @Test
    void sinDatosDeEncabezadoLosTitulosVanEnLaPrimeraFila() throws IOException {
        Planilla planilla = new Planilla("Hoja", List.of(), List.of("A", "B"), List.of(List.of("1", "2")));

        try (Workbook libro = leer(exportador.exportar(planilla))) {
            Sheet hoja = libro.getSheetAt(0);
            assertThat(texto(hoja, 0, 0)).isEqualTo("A");
            assertThat(texto(hoja, 1, 1)).isEqualTo("2");
        }
    }

    @Test
    void unValorNuloQuedaComoCeldaVacia() throws IOException {
        Planilla planilla = new Planilla("Hoja", List.of(), List.of("A", "B"), List.of(Arrays.asList("1", null)));

        try (Workbook libro = leer(exportador.exportar(planilla))) {
            Cell celda = libro.getSheetAt(0).getRow(1).getCell(1);
            assertThat(celda.getCellType()).isEqualTo(CellType.BLANK);
        }
    }

    @Test
    void informaElTipoMimeDeExcel97() {
        assertThat(exportador.tipoMime()).isEqualTo("application/vnd.ms-excel");
    }

    private static Workbook leer(byte[] contenido) throws IOException {
        return new HSSFWorkbook(new ByteArrayInputStream(contenido));
    }

    private static String texto(Sheet hoja, int fila, int columna) {
        return hoja.getRow(fila).getCell(columna).getStringCellValue();
    }

    private static boolean negrita(Workbook libro, Cell celda) {
        return libro.getFontAt(celda.getCellStyle().getFontIndex()).getBold();
    }
}
