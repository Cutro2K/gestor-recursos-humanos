package com.deso.api.service.ia;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Todo lo que el modelo necesita saber para redactar una pregunta del banco (CU 21): a qué
 * competencia y factor pertenece, con qué opción de respuesta se contesta, ejemplos del banco y
 * las preguntas que ya existen en el factor para no repetirlas.
 *
 * @param competencia            nombre de la competencia
 * @param tipoCompetencia        TECNICA o ACTITUDINAL
 * @param descripcionCompetencia descripción de la competencia (puede ser null)
 * @param factor                 nombre del factor que mide la pregunta
 * @param descripcionFactor      descripción del factor (puede ser null)
 * @param opcionRespuesta        nombre de la opción de respuesta (por ejemplo VERDADERO_FALSO)
 * @param descripcionOpcion      descripción de la opción de respuesta
 * @param items                  descripciones de los ítems de la opción, en orden
 * @param ejemplos               preguntas del banco que sirven de modelo (pocas)
 * @param existentes             enunciados ya cargados en el factor, que no se deben repetir
 * @param erroresPrevios         motivos por los que se rechazó el intento anterior (vacío en el primero)
 */
public record SolicitudPregunta(
        String competencia,
        String tipoCompetencia,
        String descripcionCompetencia,
        String factor,
        String descripcionFactor,
        String opcionRespuesta,
        String descripcionOpcion,
        List<String> items,
        List<Ejemplo> ejemplos,
        List<String> existentes,
        List<String> erroresPrevios) {

    public SolicitudPregunta {
        items = List.copyOf(items);
        ejemplos = List.copyOf(ejemplos);
        existentes = List.copyOf(existentes);
        erroresPrevios = List.copyOf(erroresPrevios);
    }

    /** La misma solicitud, indicando por qué se rechazó el intento anterior. */
    public SolicitudPregunta reintentoPor(List<String> errores) {
        return new SolicitudPregunta(competencia, tipoCompetencia, descripcionCompetencia, factor,
                descripcionFactor, opcionRespuesta, descripcionOpcion, items, ejemplos, existentes, errores);
    }

    /**
     * Pregunta del banco usada como ejemplo.
     *
     * @param ponderaciones puntaje de cada ítem, en el orden de la opción de respuesta
     */
    public record Ejemplo(String factor, String nombre, String enunciado, String descripcion,
                          Map<String, BigDecimal> ponderaciones) {
    }
}
