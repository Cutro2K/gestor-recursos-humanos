package com.deso.api.service.cuestionario;

import com.deso.api.config.PropiedadesCuestionario;
import com.deso.api.exception.ReglaNegocioException;
import com.deso.api.model.entity.BloqueCuestionario;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.ModeloEvaluacion;
import com.deso.api.model.entity.ModeloFactor;
import com.deso.api.model.entity.ModeloOpcion;
import com.deso.api.model.entity.ModeloPregunta;
import com.deso.api.model.entity.OpcionCuestionario;
import com.deso.api.model.entity.PreguntaCuestionario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Patrón Builder: armado de los bloques del cuestionario (CU 26, pasos 2 y 3). */
class CuestionarioBuilderTests {

    private Cuestionario cuestionario;
    private ModeloEvaluacion modelo;

    @BeforeEach
    void setUp() {
        // 2 preguntas por bloque según la configuración del cuestionario.
        cuestionario = new Cuestionario(null, null, "A1B2C3D4",
                new PropiedadesCuestionario("Instrucciones", 3, 1440, 60, 2));
        modelo = new ModeloEvaluacion();
        ModeloCompetencia liderazgo = competencia("Liderazgo");
        factor(liderazgo, "F1", 3);
        factor(liderazgo, "F2", 2);
        factor(competencia("Comunicación"), "F3", 4);
    }

    @Test
    void sorteaLasPreguntasPorFactorYLasAgrupaEnBloquesNumerados() {
        Cuestionario armado = CuestionarioBuilder.para(cuestionario)
                .conModelo(modelo)
                .preguntasPorFactor(2)
                .preguntasPorBloque(4)
                .sorteandoCon(new Random(7))
                .construir();

        assertThat(armado).isSameAs(cuestionario);
        // 3 factores x 2 preguntas = 6 -> bloques de 4 y 2
        assertThat(cuestionario.getBloques()).extracting(BloqueCuestionario::getNumero).containsExactly(1, 2);
        assertThat(cuestionario.getBloques()).extracting(b -> b.getPreguntas().size()).containsExactly(4, 2);
        assertThat(cuestionario.getBloques()).allMatch(b -> b.getCuestionario() == cuestionario);
        assertThat(preguntasPorFactor()).containsExactlyInAnyOrderEntriesOf(Map.of("F1", 2L, "F2", 2L, "F3", 2L));
        assertThat(todas()).extracting(p -> p.getModeloPregunta()).doesNotHaveDuplicates();
    }

    @Test
    void numeraLasPreguntasDentroDeCadaBloqueYCopiaLosSnapshots() {
        CuestionarioBuilder.para(cuestionario).conModelo(modelo).sorteandoCon(new Random(1)).construir();

        for (BloqueCuestionario bloque : cuestionario.getBloques()) {
            assertThat(bloque.getPreguntas()).extracting(PreguntaCuestionario::getOrden)
                    .containsExactly(IntStream.rangeClosed(1, bloque.getPreguntas().size())
                            .boxed().toArray(Integer[]::new));
        }
        PreguntaCuestionario pregunta = todas().get(0);
        assertThat(pregunta.getBloqueCuestionario()).isNotNull();
        assertThat(pregunta.getEnunciadoSnapshot()).isEqualTo(pregunta.getModeloPregunta().getEnunciadoSnapshot());
        assertThat(pregunta.getOpciones()).extracting(OpcionCuestionario::getDescripcionSnapshot)
                .containsExactly("Sí", "No");
        assertThat(pregunta.getOpciones()).extracting(o -> o.getPonderacionSnapshot().toPlainString())
                .containsExactly("10.00", "0.00");
        assertThat(pregunta.getOpciones()).allMatch(o -> o.getPreguntaCuestionario() == pregunta
                && o.getModeloOpcion() != null);
    }

    @Test
    void usaPorDefectoDosPreguntasPorFactorYElTamanoDeBloqueDelCuestionario() {
        CuestionarioBuilder.para(cuestionario).conModelo(modelo).construir();

        assertThat(todas()).hasSize(6);
        assertThat(cuestionario.getBloques()).hasSize(3).allMatch(b -> b.getPreguntas().size() == 2);
    }

    @Test
    void unFactorConMenosPreguntasQueLasPedidasAportaTodasLasQueTiene() {
        CuestionarioBuilder.para(cuestionario).conModelo(modelo).preguntasPorFactor(3).preguntasPorBloque(10).construir();

        assertThat(preguntasPorFactor()).containsExactlyInAnyOrderEntriesOf(Map.of("F1", 3L, "F2", 2L, "F3", 3L));
    }

    @Test
    void conLaMismaSemillaElArmadoEsReproducible() {
        Cuestionario otro = new Cuestionario(null, null, "Z9Y8X7W6",
                new PropiedadesCuestionario("Instrucciones", 3, 1440, 60, 2));

        CuestionarioBuilder.para(cuestionario).conModelo(modelo).sorteandoCon(new Random(42)).construir();
        CuestionarioBuilder.para(otro).conModelo(modelo).sorteandoCon(new Random(42)).construir();

        assertThat(enunciados(otro)).isEqualTo(enunciados(cuestionario));
    }

    @Test
    void sinModeloOSinPreguntasRechazaElArmadoSinModificarElCuestionario() {
        assertThatThrownBy(() -> CuestionarioBuilder.para(cuestionario).conModelo(null).construir())
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("El modelo de la evaluación no tiene preguntas para armar el cuestionario.");

        assertThatThrownBy(() -> CuestionarioBuilder.para(cuestionario).conModelo(new ModeloEvaluacion()).construir())
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(cuestionario.getBloques()).isEmpty();
    }

    @Test
    void noVuelveAArmarUnCuestionarioQueYaTieneBloques() {
        CuestionarioBuilder.para(cuestionario).conModelo(modelo).construir();

        assertThatThrownBy(() -> CuestionarioBuilder.para(cuestionario).conModelo(modelo).construir())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rechazaCantidadesNoPositivas() {
        CuestionarioBuilder builder = CuestionarioBuilder.para(cuestionario);

        assertThatThrownBy(() -> builder.preguntasPorFactor(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.preguntasPorBloque(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---------------------------------------------------------------------------------------

    private ModeloCompetencia competencia(String nombre) {
        ModeloCompetencia competencia = new ModeloCompetencia();
        competencia.setModeloEvaluacion(modelo);
        competencia.setNombreSnapshot(nombre);
        modelo.getCompetencias().add(competencia);
        return competencia;
    }

    private static void factor(ModeloCompetencia competencia, String nombre, int preguntas) {
        ModeloFactor factor = new ModeloFactor();
        factor.setModeloCompetencia(competencia);
        factor.setNombreSnapshot(nombre);
        competencia.getFactores().add(factor);
        for (int i = 1; i <= preguntas; i++) {
            ModeloPregunta pregunta = new ModeloPregunta();
            pregunta.setModeloFactor(factor);
            pregunta.setEnunciadoSnapshot(nombre + " - pregunta " + i);
            pregunta.getOpciones().add(opcion(pregunta, 1, "Sí", "10.00"));
            pregunta.getOpciones().add(opcion(pregunta, 2, "No", "0.00"));
            factor.getPreguntas().add(pregunta);
        }
    }

    private static ModeloOpcion opcion(ModeloPregunta pregunta, int orden, String descripcion, String ponderacion) {
        ModeloOpcion opcion = new ModeloOpcion();
        opcion.setModeloPregunta(pregunta);
        opcion.setOrdenSnapshot(orden);
        opcion.setDescripcionSnapshot(descripcion);
        opcion.setPonderacionSnapshot(new BigDecimal(ponderacion));
        return opcion;
    }

    private List<PreguntaCuestionario> todas() {
        return cuestionario.getBloques().stream().flatMap(b -> b.getPreguntas().stream()).toList();
    }

    private Map<String, Long> preguntasPorFactor() {
        return todas().stream().collect(Collectors.groupingBy(
                p -> p.getModeloPregunta().getModeloFactor().getNombreSnapshot(), Collectors.counting()));
    }

    private static List<String> enunciados(Cuestionario cuestionario) {
        return cuestionario.getBloques().stream()
                .flatMap(b -> b.getPreguntas().stream())
                .map(PreguntaCuestionario::getEnunciadoSnapshot)
                .toList();
    }
}
