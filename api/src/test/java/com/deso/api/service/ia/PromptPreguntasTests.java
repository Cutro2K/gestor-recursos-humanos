package com.deso.api.service.ia;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PromptPreguntasTests {

    private static final SolicitudPregunta SOLICITUD = new SolicitudPregunta(
            "Gestión de Proyectos", "TECNICA", "Planificar proyectos.",
            "Gestión del alcance", "Requerimientos y WBS {ver}.",
            "VERDADERO_FALSO", "Opciones dicotómicas.", List.of("Verdadero", "Falso"),
            List.of(new SolicitudPregunta.Ejemplo("Gestión del tiempo", "Camino crítico",
                    "¿El camino crítico es el más largo?", "Evalúa el camino crítico.",
                    Map.of("Verdadero", new BigDecimal("10.00")))),
            List.of("¿Qué es la WBS?"),
            List.of());

    @Test
    void elMensajeIncluyeContextoEjemplosYExistentesSinLlaves() {
        String texto = PromptPreguntas.usuario(SOLICITUD);

        assertThat(texto)
                .contains("Competencia: Gestión de Proyectos (tecnica). Planificar proyectos.")
                .contains("Factor a evaluar: Gestión del alcance. Requerimientos y WBS (ver).")
                .contains("Ítems, en orden: Verdadero, Falso")
                .contains("Factor Gestión del tiempo. Nombre: Camino crítico.")
                .contains("Ponderaciones: Verdadero = 10.")
                .contains("no las repitas):\n- ¿Qué es la WBS?")
                .endsWith("Generá una pregunta nueva para el factor Gestión del alcance.")
                .doesNotContain("{", "}", "rechazó");
        assertThat(PromptPreguntas.SISTEMA).doesNotContain("{", "}")
                .contains("exactamente 10 puntos", "Dirigite al candidato de usted");
    }

    @Test
    void lasIndicacionesDependenDelTipoDeCompetenciaYDeLaCantidadDeItems() {
        assertThat(PromptPreguntas.indicaciones("TECNICA", 2)).isEqualTo(PromptPreguntas.INDICACION_TECNICA_DICOTOMICA);
        assertThat(PromptPreguntas.indicaciones("TECNICA", 5)).isEqualTo(PromptPreguntas.INDICACION_TECNICA_ESCALA);
        assertThat(PromptPreguntas.indicaciones("ACTITUDINAL", 2))
                .isEqualTo(PromptPreguntas.INDICACION_ACTITUDINAL_DICOTOMICA);
        assertThat(PromptPreguntas.indicaciones("ACTITUDINAL", 5)).isEqualTo(PromptPreguntas.INDICACION_ACTITUDINAL_ESCALA);
        assertThat(PromptPreguntas.usuario(SOLICITUD))
                .contains("Cómo plantear esta pregunta: " + PromptPreguntas.INDICACION_TECNICA_DICOTOMICA);
    }

    @Test
    void enUnReintentoIndicaLosMotivosDelRechazo() {
        String texto = PromptPreguntas.usuario(SOLICITUD.reintentoPor(List.of("El nombre es largo.")));

        assertThat(texto).endsWith("rechazó por:\n- El nombre es largo.\nGenerá una pregunta nueva que cumpla las reglas.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void elEsquemaExigeUnaPonderacionPorCadaItem() {
        Map<String, Object> esquema = PromptPreguntas.esquema(List.of("Malo", "Bueno"));

        assertThat((List<String>) esquema.get("required")).containsExactly("nombre", "enunciado", "descripcion", "ponderaciones");
        Map<String, Object> propiedades = (Map<String, Object>) esquema.get("properties");
        assertThat((Map<String, Object>) propiedades.get("nombre")).containsEntry("maxLength", 50);
        Map<String, Object> ponderaciones = (Map<String, Object>) propiedades.get("ponderaciones");
        assertThat((List<String>) ponderaciones.get("required")).containsExactly("Malo", "Bueno");
        assertThat(ponderaciones).containsEntry("additionalProperties", false);
        assertThat(((Map<String, Object>) ponderaciones.get("properties")).keySet()).containsExactly("Malo", "Bueno");
    }
}
