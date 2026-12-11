package com.deso.api.service.ia;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Textos y esquema JSON que se envían al modelo para generar una pregunta.
 *
 * <p>El prompt no usa llaves: Spring AI interpreta {@code {...}} como variables de plantilla.
 * El esquema JSON se pasa aparte (formato estructurado de Ollama) y obliga al modelo a devolver
 * exactamente los campos de {@link PreguntaGenerada}, con una ponderación por cada ítem.
 */
public final class PromptPreguntas {

    /** Largos que se piden al modelo, con margen respecto de los límites del alta (50, 255 y 200). */
    static final int LARGO_NOMBRE = 40;
    static final int LARGO_ENUNCIADO = 200;
    static final int LARGO_DESCRIPCION = 150;

    static final String SISTEMA = """
            Sos especialista en selección de personal y redactás preguntas para los cuestionarios \
            de evaluación de competencias de una consultora de recursos humanos argentina.

            Cada pregunta mide un factor de una competencia y se responde eligiendo uno de los ítems \
            de una opción de respuesta. Cada ítem otorga un puntaje (ponderación).

            Reglas:
            - Escribí en español, con un registro profesional y claro. Dirigite al candidato de \
            usted (por ejemplo "¿Cómo calificaría usted...?"), nunca con vos ni con tú, aunque \
            algún ejemplo del banco lo haga.
            - nombre: título corto que identifique la pregunta, de hasta %d caracteres.
            - enunciado: una sola pregunta o afirmación, de hasta %d caracteres, que se pueda \
            contestar con los ítems de la opción de respuesta.
            - descripcion: qué evalúa la pregunta, en una oración de hasta %d caracteres que empiece con "Evalúa".
            - ponderaciones: repartí exactamente 10 puntos entre los ítems. El ítem que corresponde a la \
            respuesta correcta o al mejor desempeño recibe más puntos. En opciones de dos ítems (por \
            ejemplo Verdadero y Falso) la respuesta correcta recibe 10 y la incorrecta 0. En escalas, \
            los puntos crecen hacia el mejor nivel.
            - En competencias técnicas preguntá por conocimientos concretos y verificables del factor. \
            En competencias actitudinales planteá situaciones o conductas del candidato.
            - No repitas ni parafrasees preguntas que ya existen en el factor.
            """.formatted(LARGO_NOMBRE, LARGO_ENUNCIADO, LARGO_DESCRIPCION);

    private PromptPreguntas() {
    }

    /** Mensaje del usuario: contexto de la pregunta, ejemplos, existentes y errores del intento anterior. */
    static String usuario(SolicitudPregunta s) {
        StringBuilder texto = new StringBuilder();
        texto.append("Competencia: ").append(s.competencia())
                .append(" (").append(s.tipoCompetencia().toLowerCase()).append(")");
        agregarDescripcion(texto, s.descripcionCompetencia());
        texto.append("\nFactor a evaluar: ").append(s.factor());
        agregarDescripcion(texto, s.descripcionFactor());
        texto.append("\nOpción de respuesta: ").append(s.opcionRespuesta());
        agregarDescripcion(texto, s.descripcionOpcion());
        texto.append("\nÍtems, en orden: ").append(String.join(", ", s.items()));

        if (!s.ejemplos().isEmpty()) {
            texto.append("\n\nEjemplos de preguntas del banco:");
            for (SolicitudPregunta.Ejemplo ejemplo : s.ejemplos()) {
                texto.append("\n- Factor ").append(ejemplo.factor())
                        .append(". Nombre: ").append(ejemplo.nombre())
                        .append(". Enunciado: ").append(ejemplo.enunciado());
                if (ejemplo.descripcion() != null) {
                    texto.append(" Descripción: ").append(ejemplo.descripcion());
                }
                texto.append(" Ponderaciones: ").append(ponderaciones(ejemplo.ponderaciones())).append('.');
            }
        }

        if (!s.existentes().isEmpty()) {
            texto.append("\n\nPreguntas que ya existen en este factor (no las repitas):");
            s.existentes().forEach(enunciado -> texto.append("\n- ").append(enunciado));
        }

        texto.append("\n\nCómo plantear esta pregunta: ")
                .append(indicaciones(s.tipoCompetencia(), s.items().size()));

        if (!s.erroresPrevios().isEmpty()) {
            texto.append("\n\nTu propuesta anterior se rechazó por:");
            s.erroresPrevios().forEach(error -> texto.append("\n- ").append(error));
            texto.append("\nGenerá una pregunta nueva que cumpla las reglas.");
        } else {
            texto.append("\n\nGenerá una pregunta nueva para el factor ").append(s.factor()).append('.');
        }
        return texto.toString().replace("{", "(").replace("}", ")");
    }

    /**
     * Indicaciones según la combinación de tipo de competencia y opción de respuesta. Todas las
     * combinaciones se aceptan; algunas necesitan guía para no caer en autoevaluaciones (técnica con
     * escala) o en opiniones con respuesta "correcta" (actitudinal con dos ítems).
     *
     * @param cantidadItems 2 = opción dicotómica (por ejemplo Verdadero/Falso); más = escala
     */
    static String indicaciones(String tipoCompetencia, int cantidadItems) {
        boolean tecnica = "TECNICA".equalsIgnoreCase(tipoCompetencia);
        boolean dicotomica = cantidadItems <= 2;
        if (tecnica && dicotomica) {
            return INDICACION_TECNICA_DICOTOMICA;
        }
        if (tecnica) {
            return INDICACION_TECNICA_ESCALA;
        }
        return dicotomica ? INDICACION_ACTITUDINAL_DICOTOMICA : INDICACION_ACTITUDINAL_ESCALA;
    }

    static final String INDICACION_TECNICA_DICOTOMICA = """
            escribí una afirmación técnica concreta sobre el factor que un especialista pueda \
            calificar sin dudar según la práctica aceptada. Evitá afirmaciones discutibles, ambiguas \
            o que dependan del contexto.""";

    static final String INDICACION_TECNICA_ESCALA = """
            no le pidas al candidato que se autoevalúe. El enunciado tiene que tener tres partes: \
            una situación concreta del factor, la decisión concreta que alguien tomó en ella (que sea \
            la correcta según la práctica aceptada; nunca describas una decisión equivocada, porque \
            el mejor puntaje va a "Excelente") y la pregunta "¿Cómo valora usted esa decisión?". \
            Forma: "<situación>. <persona> decidió <decisión>. ¿Cómo valora usted esa decisión?". \
            Así el mejor nivel es la respuesta de quien domina el tema.""";

    static final String INDICACION_ACTITUDINAL_DICOTOMICA = """
            escribí una afirmación en segunda persona (usted) sobre una conducta concreta del \
            candidato en una situación laboral, propia de este factor, cuya respuesta refleje con \
            claridad si tiene el factor. Forma: "Cuando <situación laboral>, usted <conducta>.". \
            No escribas opiniones generales ni afirmaciones sobre el equipo o la organización.""";

    static final String INDICACION_ACTITUDINAL_ESCALA = """
            no pidas una autocalificación general ("¿cómo calificaría su compromiso?"). Describí \
            una situación laboral concreta propia de este factor y preguntá cómo valora usted su \
            forma de actuar en ella. Forma: "Cuando <situación laboral concreta>, ¿cómo valora \
            usted su desempeño para <conducta esperada>?". El mejor nivel corresponde a la \
            conducta esperada.""";

    /**
     * Esquema JSON de la respuesta: nombre, enunciado, descripción y un número ≥ 0 por cada ítem
     * de la opción de respuesta (todos obligatorios, sin ítems extra).
     */
    static Map<String, Object> esquema(List<String> items) {
        Map<String, Object> propiedadesPonderacion = new LinkedHashMap<>();
        items.forEach(item -> propiedadesPonderacion.put(item, Map.of("type", "number", "minimum", 0)));

        Map<String, Object> propiedades = new LinkedHashMap<>();
        propiedades.put("nombre", texto(50));
        propiedades.put("enunciado", texto(255));
        propiedades.put("descripcion", texto(200));
        propiedades.put("ponderaciones", Map.of(
                "type", "object",
                "properties", propiedadesPonderacion,
                "required", List.copyOf(items),
                "additionalProperties", false));

        return Map.of(
                "type", "object",
                "properties", propiedades,
                "required", List.of("nombre", "enunciado", "descripcion", "ponderaciones"),
                "additionalProperties", false);
    }

    private static Map<String, Object> texto(int largoMaximo) {
        return Map.of("type", "string", "minLength", 1, "maxLength", largoMaximo);
    }

    private static void agregarDescripcion(StringBuilder texto, String descripcion) {
        if (descripcion != null && !descripcion.isBlank()) {
            texto.append(". ").append(descripcion.strip());
        }
    }

    private static String ponderaciones(Map<String, BigDecimal> ponderaciones) {
        return ponderaciones.entrySet().stream()
                .map(e -> e.getKey() + " = " + e.getValue().stripTrailingZeros().toPlainString())
                .collect(Collectors.joining(", "));
    }
}
