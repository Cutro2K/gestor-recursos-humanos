package com.deso.api.service.puntaje;

import com.deso.api.config.PropiedadesCuestionario;
import com.deso.api.model.entity.BloqueCuestionario;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.ModeloFactor;
import com.deso.api.model.entity.ModeloPregunta;
import com.deso.api.model.entity.OpcionCuestionario;
import com.deso.api.model.entity.PreguntaCuestionario;
import com.deso.api.model.entity.RespuestaCandidato;
import com.deso.api.model.entity.ResultadoCompetencia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Estrategia de puntaje de la especificación (CU 26, observación 3). */
class PuntajePromedioTests {

    private final EstrategiaPuntaje estrategia = new PuntajePromedio();

    private Cuestionario cuestionario;
    private BloqueCuestionario bloque;

    @BeforeEach
    void setUp() {
        cuestionario = new Cuestionario(null, null, "A1B2C3D4",
                new PropiedadesCuestionario("Instrucciones", 3, 1440, 60, 2));
        bloque = new BloqueCuestionario();
        bloque.setCuestionario(cuestionario);
        bloque.setNumero(1);
        cuestionario.getBloques().add(bloque);
    }

    @Test
    void promediaFactoresPorCompetenciaYCompetenciasEnElTotal() {
        ModeloCompetencia liderazgo = competencia("Liderazgo");
        ModeloFactor f1 = factor(liderazgo, "F1");
        ModeloFactor f2 = factor(liderazgo, "F2");
        ModeloCompetencia comunicacion = competencia("Comunicación");
        ModeloFactor f3 = factor(comunicacion, "F3");
        responder(f1, "10.00");
        responder(f1, "10.00");
        responder(f2, "10.00");
        responder(f2, "2.00");
        responder(f3, "2.00");
        responder(f3, "2.00");

        estrategia.calcular(cuestionario);

        // F1 = 20/2 = 10, F2 = 12/2 = 6 -> Liderazgo = 8; F3 = 4/2 = 2 -> Comunicación = 2; total = 5
        assertThat(puntajesPorCompetencia()).containsExactlyInAnyOrderEntriesOf(
                Map.of("Liderazgo", "8.00", "Comunicación", "2.00"));
        ResultadoCompetencia resultadoLiderazgo = resultado("Liderazgo");
        assertThat(resultadoLiderazgo.getFactores())
                .extracting(f -> f.getModeloFactor().getNombreSnapshot() + "=" + f.getPuntajeObtenido())
                .containsExactlyInAnyOrder("F1=10.00", "F2=6.00");
        assertThat(resultadoLiderazgo.getCuestionario()).isSameAs(cuestionario);
        assertThat(cuestionario.getPuntajeTotal()).isEqualByComparingTo("5.00");
    }

    @Test
    void ignoraLasPreguntasSinResponder() {
        ModeloFactor f1 = factor(competencia("Liderazgo"), "F1");
        responder(f1, "10.00");
        sinResponder(f1);

        estrategia.calcular(cuestionario);

        // El divisor sigue siendo la cantidad de preguntas por factor: 10 / 2 = 5
        assertThat(puntajesPorCompetencia()).containsExactlyEntriesOf(Map.of("Liderazgo", "5.00"));
        assertThat(cuestionario.getPuntajeTotal()).isEqualByComparingTo("5.00");
    }

    @Test
    void redondeaADosDecimales() {
        ModeloCompetencia liderazgo = competencia("Liderazgo");
        ModeloFactor f1 = factor(liderazgo, "F1");
        ModeloFactor f2 = factor(liderazgo, "F2");
        ModeloFactor f3 = factor(liderazgo, "F3");
        responder(f1, "10.00");
        responder(f1, "10.00");
        responder(f2, "5.00");
        responder(f2, "5.00");
        responder(f3, "5.00");
        responder(f3, "5.00");

        estrategia.calcular(cuestionario);

        // (10 + 5 + 5) / 3 = 6.666... -> 6.67
        assertThat(puntajesPorCompetencia()).containsExactlyEntriesOf(Map.of("Liderazgo", "6.67"));
        assertThat(cuestionario.getPuntajeTotal()).isEqualByComparingTo("6.67");
    }

    @Test
    void sinRespuestasElTotalEsCeroYNoHayResultados() {
        sinResponder(factor(competencia("Liderazgo"), "F1"));

        estrategia.calcular(cuestionario);

        assertThat(cuestionario.getResultados()).isEmpty();
        assertThat(cuestionario.getPuntajeTotal()).isEqualByComparingTo("0");
    }

    @Test
    void recalcularReemplazaLosResultadosAnteriores() {
        ModeloFactor f1 = factor(competencia("Liderazgo"), "F1");
        responder(f1, "10.00");
        responder(f1, "6.00");

        estrategia.calcular(cuestionario);
        estrategia.calcular(cuestionario);

        assertThat(cuestionario.getResultados()).hasSize(1);
        assertThat(cuestionario.getPuntajeTotal()).isEqualByComparingTo("8.00");
    }

    // ---------------------------------------------------------------------------------------

    private static ModeloCompetencia competencia(String nombre) {
        ModeloCompetencia competencia = new ModeloCompetencia();
        competencia.setNombreSnapshot(nombre);
        return competencia;
    }

    private static ModeloFactor factor(ModeloCompetencia competencia, String nombre) {
        ModeloFactor factor = new ModeloFactor();
        factor.setModeloCompetencia(competencia);
        factor.setNombreSnapshot(nombre);
        competencia.getFactores().add(factor);
        return factor;
    }

    /** Agrega al bloque una pregunta del factor respondida con una opción de esa ponderación. */
    private void responder(ModeloFactor factor, String ponderacion) {
        PreguntaCuestionario pregunta = pregunta(factor);
        OpcionCuestionario opcion = new OpcionCuestionario();
        opcion.setPreguntaCuestionario(pregunta);
        opcion.setPonderacionSnapshot(new BigDecimal(ponderacion));
        pregunta.getOpciones().add(opcion);

        RespuestaCandidato respuesta = new RespuestaCandidato();
        respuesta.setPreguntaCuestionario(pregunta);
        respuesta.setOpcionCuestionario(opcion);
        pregunta.setRespuesta(respuesta);
        pregunta.setRespondida(true);
    }

    private void sinResponder(ModeloFactor factor) {
        pregunta(factor);
    }

    private PreguntaCuestionario pregunta(ModeloFactor factor) {
        ModeloPregunta modelo = new ModeloPregunta();
        modelo.setModeloFactor(factor);
        PreguntaCuestionario pregunta = new PreguntaCuestionario();
        pregunta.setBloqueCuestionario(bloque);
        pregunta.setModeloPregunta(modelo);
        pregunta.setOrden(bloque.getPreguntas().size() + 1);
        bloque.getPreguntas().add(pregunta);
        return pregunta;
    }

    private Map<String, String> puntajesPorCompetencia() {
        return cuestionario.getResultados().stream().collect(Collectors.toMap(
                r -> r.getModeloCompetencia().getNombreSnapshot(),
                r -> r.getPuntajeObtenido().toPlainString()));
    }

    private ResultadoCompetencia resultado(String competencia) {
        return cuestionario.getResultados().stream()
                .filter(r -> r.getModeloCompetencia().getNombreSnapshot().equals(competencia))
                .findFirst()
                .orElseThrow();
    }
}
