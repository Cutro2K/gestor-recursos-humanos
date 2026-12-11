package com.deso.api.service.ia;

import com.deso.api.dao.FactorDAO;
import com.deso.api.dao.OpcionRespuestaDAO;
import com.deso.api.dao.PreguntaDAO;
import com.deso.api.dto.PonderacionDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.ReglaNegocioException;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ItemOpcion;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import com.deso.api.model.entity.PreguntaItemOpcionId;
import com.deso.api.model.enums.TipoCompetencia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Evaluación manual de la calidad del modelo contra los datos de {@code db/02-data.sql}. No corre
 * en el build: necesita Ollama con el modelo descargado.
 *
 * <pre>
 * ./mvnw test -Dtest=GeneracionPreguntasEvaluacionTests -Dia.evaluar=true \
 *     [-Dia.modelo=qwen3.5:4b] [-Dia.repeticiones=2]
 * </pre>
 *
 * Escribe el resultado en {@code target/ia-evaluacion-<modelo>.md}.
 */
@EnabledIfSystemProperty(named = "ia.evaluar", matches = "true")
class GeneracionPreguntasEvaluacionTests {

    @Test
    void generarPreguntasParaLosFactoresDelSeed() throws IOException {
        String modelo = System.getProperty("ia.modelo", "qwen3.5:4b");
        int repeticiones = Integer.getInteger("ia.repeticiones", 2);

        // --- Datos de db/02-data.sql ---
        Competencia proyectos = new Competencia(1L, "COMP-01", "Gestión de Proyectos",
                "Capacidad para planificar, ejecutar y controlar proyectos de software.", TipoCompetencia.TECNICA, false);
        Competencia lealtad = new Competencia(3L, "COMP-03", "Lealtad",
                "Compromiso e integridad profesional hacia el equipo y la organización.", TipoCompetencia.ACTITUDINAL, false);
        List<Factor> factores = List.of(
                new Factor(1L, proyectos, "FAC-01", "Gestión del alcance", 1,
                        "Definición de requerimientos y estructura de desglose de trabajo (WBS).", false),
                new Factor(2L, proyectos, "FAC-02", "Gestión del tiempo", 2,
                        "Secuenciación de actividades, camino crítico y Valor Ganado.", false),
                new Factor(3L, lealtad, "FAC-03", "Credibilidad", 1,
                        "Confiabilidad e integridad en el cumplimiento de responsabilidades.", false),
                new Factor(4L, lealtad, "FAC-04", "Compromiso", 2, "Orientación al logro de objetivos colectivos.", false));
        OpcionRespuesta verdaderoFalso = opcion(1L, "VERDADERO_FALSO", "Opciones dicotómicas de Verdadero o Falso.",
                "Verdadero", "Falso");
        OpcionRespuesta escala = opcion(2L, "ESCALA_DESEMPENO", "Escala valorativa de cinco niveles (Malo a Excelente).",
                "Malo", "Regular", "Bueno", "Muy Bueno", "Excelente");
        List<Pregunta> banco = List.of(
                pregunta(1L, factores.get(0), verdaderoFalso, "WBS y Alcance",
                        "¿La descomposición de estructura de trabajo (WBS) forma parte de la definición del alcance?",
                        "Evalúa conceptos base de PMBOK sobre alcance.", "10", "0"),
                pregunta(2L, factores.get(0), verdaderoFalso, "Línea Base Alcance",
                        "¿Cuándo se define un alcance, debe definirse una línea base de los requerimientos?",
                        "Evalúa gestión de línea base.", "10", "0"),
                pregunta(3L, factores.get(1), escala, "Valor Ganado",
                        "¿La metodología de Valor Ganado permite predecir cuánto dinero se gastará en un proyecto?",
                        "Evalúa control de costos y cronograma.", "0", "3", "6", "8.5", "10"),
                pregunta(4L, factores.get(2), escala, "Identificación Profesional",
                        "¿Con cuál de los siguientes niveles calificás tu cumplimiento íntegro de las tareas asignadas?",
                        "Evalúa credibilidad actitudinal.", "0", "3", "6", "8.5", "10"));

        FactorDAO factorDAO = mock(FactorDAO.class);
        OpcionRespuestaDAO opcionDAO = mock(OpcionRespuestaDAO.class);
        PreguntaDAO preguntaDAO = mock(PreguntaDAO.class);
        factores.forEach(f -> when(factorDAO.buscarPorId(f.getId())).thenReturn(Optional.of(f)));
        when(opcionDAO.buscarPorId(1L)).thenReturn(Optional.of(verdaderoFalso));
        when(opcionDAO.buscarPorId(2L)).thenReturn(Optional.of(escala));
        when(preguntaDAO.buscarConFiltros(isNull(), isNull(), isNull(), isNull(), eq(true), any(), any())).thenReturn(banco);
        for (Factor f : factores) {
            when(preguntaDAO.buscarConFiltros(isNull(), eq(f.getId()), isNull(), isNull(), isNull(), any(), any()))
                    .thenReturn(banco.stream().filter(p -> p.getFactor() == f).toList());
        }
        when(preguntaDAO.existePorFactorYNombre(anyLong(), anyString())).thenAnswer(inv -> banco.stream().anyMatch(p ->
                p.getFactor().getId().equals(inv.getArgument(0)) && p.getNombre().equalsIgnoreCase(inv.getArgument(1))));
        when(preguntaDAO.existePorFactorYEnunciado(anyLong(), anyString())).thenAnswer(inv -> banco.stream().anyMatch(p ->
                p.getFactor().getId().equals(inv.getArgument(0)) && p.getEnunciado().equalsIgnoreCase(inv.getArgument(1))));

        // --- Modelo real ---
        OllamaChatModel chatModel = OllamaChatModel.builder()
                .ollamaApi(OllamaApi.builder().baseUrl(System.getProperty("ia.url", "http://localhost:11434")).build())
                .options(OllamaChatOptions.builder().model(modelo).temperature(0.7).build())
                .build();
        GeneradorPreguntasOllama ollama = new GeneradorPreguntasOllama(ChatClient.builder(chatModel));
        AtomicInteger llamadas = new AtomicInteger();
        GeneradorPreguntas contador = solicitud -> {
            llamadas.incrementAndGet();
            return ollama.generar(solicitud);
        };
        GestorGeneracionPreguntas gestor = new GestorGeneracionPreguntas(contador, factorDAO, opcionDAO, preguntaDAO, 3);

        // --- Casos ---
        List<long[]> casos = List.of(new long[] {1, 1}, new long[] {2, 1}, new long[] {2, 2},
                new long[] {3, 2}, new long[] {4, 2}, new long[] {4, 1});
        StringBuilder reporte = new StringBuilder("# Evaluación de generación de preguntas: " + modelo + "\n");
        List<Long> tiempos = new ArrayList<>();
        int fallidas = 0;
        for (long[] caso : casos) {
            Factor factor = factores.get((int) caso[0] - 1);
            OpcionRespuesta opcion = caso[1] == 1 ? verdaderoFalso : escala;
            reporte.append("\n## ").append(factor.getCompetencia().getNombre()).append(" / ")
                    .append(factor.getNombre()).append(" / ").append(opcion.getNombre()).append('\n');
            for (int i = 0; i < repeticiones; i++) {
                llamadas.set(0);
                long inicio = System.nanoTime();
                try {
                    PreguntaDTO borrador = gestor.generarBorrador(factor.getId(), opcion.getId());
                    long ms = (System.nanoTime() - inicio) / 1_000_000;
                    tiempos.add(ms);
                    reporte.append("\n- **").append(borrador.getNombre()).append("**: ").append(borrador.getEnunciado())
                            .append("\n  - ").append(borrador.getDescripcion())
                            .append("\n  - Ponderaciones: ").append(ponderaciones(borrador, opcion))
                            .append("\n  - ").append(ms).append(" ms, ").append(llamadas.get()).append(" intento(s)\n");
                } catch (ReglaNegocioException e) {
                    fallidas++;
                    reporte.append("\n- FALLÓ tras ").append(llamadas.get()).append(" intentos: ")
                            .append(e.getErrores()).append('\n');
                }
            }
        }
        reporte.append("\n---\nGeneradas: ").append(tiempos.size()).append(", fallidas: ").append(fallidas)
                .append(", tiempo promedio: ")
                .append(tiempos.stream().mapToLong(Long::longValue).average().orElse(0) / 1000).append(" s\n");

        Path salida = Path.of("target", "ia-evaluacion-" + modelo.replace(':', '-') + ".md");
        Files.writeString(salida, reporte);
        System.out.println(reporte);
        System.out.println("Reporte: " + salida.toAbsolutePath());
    }

    private static String ponderaciones(PreguntaDTO borrador, OpcionRespuesta opcion) {
        Map<Long, String> items = opcion.getItems().stream()
                .collect(Collectors.toMap(ItemOpcion::getId, ItemOpcion::getDescripcion));
        return borrador.getPonderaciones().stream()
                .map(p -> items.get(p.getItemOpcionId()) + " " + p.getPonderacion().toPlainString())
                .collect(Collectors.joining(", "));
    }

    private static OpcionRespuesta opcion(Long id, String nombre, String descripcion, String... items) {
        OpcionRespuesta opcion = new OpcionRespuesta(id, nombre, descripcion, false, new ArrayList<>());
        for (int i = 0; i < items.length; i++) {
            opcion.getItems().add(new ItemOpcion(id * 10 + i + 1, opcion, i + 1, items[i]));
        }
        return opcion;
    }

    private static Pregunta pregunta(Long id, Factor factor, OpcionRespuesta opcion, String nombre, String enunciado,
                                     String descripcion, String... valores) {
        Pregunta pregunta = new Pregunta(id, factor, opcion, nombre, enunciado, descripcion, true, false);
        for (int i = 0; i < valores.length; i++) {
            ItemOpcion item = opcion.getItems().get(i);
            pregunta.getPonderaciones().add(new PreguntaItemOpcion(
                    new PreguntaItemOpcionId(id, item.getId()), pregunta, item, new BigDecimal(valores[i])));
        }
        return pregunta;
    }
}
