package com.deso.api.service.planilla;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Contenido de una planilla, independiente del formato del archivo: un encabezado con datos
 * "etiqueta: valor", una fila de títulos de columna y las filas de datos.
 *
 * @param nombreHoja nombre de la hoja
 * @param datos      datos del encabezado, uno por fila
 * @param columnas   títulos de las columnas de la tabla
 * @param filas      filas de la tabla, con un valor por columna (null = celda vacía)
 */
public record Planilla(String nombreHoja, List<Dato> datos, List<String> columnas, List<List<String>> filas) {

    public Planilla {
        Objects.requireNonNull(nombreHoja, "El nombre de la hoja es obligatorio");
        datos = List.copyOf(datos);
        columnas = List.copyOf(columnas);
        filas = filas.stream().map(Planilla::copiaAdmitiendoVacios).toList();
    }

    /** Las celdas pueden venir vacías (null): se copian sin rechazarlas. */
    private static List<String> copiaAdmitiendoVacios(List<String> valores) {
        return Collections.unmodifiableList(new ArrayList<>(valores));
    }

    /** Dato del encabezado: la etiqueta se muestra resaltada y el valor a su derecha. */
    public record Dato(String etiqueta, String valor) {
    }
}
