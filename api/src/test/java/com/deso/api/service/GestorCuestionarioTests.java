package com.deso.api.service;

import com.deso.api.config.PropiedadesCuestionario;
import com.deso.api.dao.CuestionarioDAO;
import com.deso.api.dto.BloqueCuestionarioDTO;
import com.deso.api.dto.BloqueRespondidoDTO;
import com.deso.api.dto.CuestionarioDTO;
import com.deso.api.dto.RespuestaDTO;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.exception.ReglaNegocioException;
import com.deso.api.model.entity.BloqueCuestionario;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.Evaluacion;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.ModeloEvaluacion;
import com.deso.api.model.entity.ModeloFactor;
import com.deso.api.model.entity.ModeloOpcion;
import com.deso.api.model.entity.ModeloPregunta;
import com.deso.api.model.entity.OpcionCuestionario;
import com.deso.api.model.entity.PreguntaCuestionario;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.entity.ResultadoCompetencia;
import com.deso.api.model.enums.EstadoCuestionario;
import com.deso.api.service.puntaje.PuntajePromedio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * CU 26: plazos, sorteo y armado de bloques, guardado por bloque con la validación 6.A y
 * cálculo de puntajes de la observación (3).
 */
@ExtendWith(MockitoExtension.class)
class GestorCuestionarioTests {

    private static final PropiedadesCuestionario PROPIEDADES =
            new PropiedadesCuestionario("Lea cada pregunta con atención.", 3, 1440, 60, 2);
    private static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 5, 10, 0);

    @Mock private CuestionarioDAO cuestionarioDAO;

    private Cuestionario cuestionario;
    private long proximoId = 100;

    @BeforeEach
    void setUp() {
        // Competencia A: F1 con 3 preguntas (se sortean 2) y F2 con 2. Competencia B: F3 con 2.
        ModeloEvaluacion modelo = new ModeloEvaluacion();
        ModeloCompetencia a = competencia(modelo, "Liderazgo", "6.00");
        factor(a, "F1", 3);
        factor(a, "F2", 2);
        ModeloCompetencia b = competencia(modelo, "Comunicación", "5.00");
        factor(b, "F3", 2);

        Evaluacion evaluacion = new Evaluacion();
        evaluacion.setPuesto(new Puesto(1L, "PUESTO-01", "Analista", null, "Acme", false));
        evaluacion.setModelo(modelo);

        cuestionario = new Cuestionario(evaluacion, null, "A1B2C3D4", PROPIEDADES);
        cuestionario.setId(1L);
        cuestionario.setFechaGeneracion(AHORA.minusMinutes(10));
        cuestionario.setCantidadAccesos(1);

        lenient().when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));
        lenient().when(cuestionarioDAO.guardar(any())).thenAnswer(inv -> asignarIds(inv.getArgument(0)));
    }

    @Test
    void obtenerActivoDevuelveLasInstruccionesSinCambiarElEstado() {
        CuestionarioDTO dto = gestor(AHORA).obtenerActivo(1L);

        assertThat(dto.estado()).isEqualTo(EstadoCuestionario.ACTIVO);
        assertThat(dto.puesto()).isEqualTo("Analista");
        assertThat(dto.instrucciones()).isEqualTo("Lea cada pregunta con atención.");
        assertThat(dto.cantidadAccesos()).isEqualTo(1);
        assertThat(dto.cantidadMaximaAccesos()).isEqualTo(3);
        assertThat(dto.tiempoMaximoMinutos()).isEqualTo(60);
        assertThat(dto.totalBloques()).isZero();
        assertThat(dto.mensaje()).isNull();
    }

    @Test
    void flujo1B_superadoElTiempoEnEstadoActivoQuedaSinContestar() {
        CuestionarioDTO dto = gestor(AHORA.plusMinutes(1440)).obtenerActivo(1L);

        assertThat(dto.estado()).isEqualTo(EstadoCuestionario.SIN_CONTESTAR);
        assertThat(dto.mensaje()).contains("Sin Contestar");
        assertThat(cuestionario.getFechaCambioEstado()).isEqualTo(AHORA.plusMinutes(1440));
        assertThatThrownBy(() -> gestor(AHORA.plusMinutes(1440)).iniciarCuestionario(1L))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void iniciarSorteaDosPreguntasPorFactorYLasAgrupaEnBloques() {
        CuestionarioDTO dto = gestor(AHORA).iniciarCuestionario(1L);

        assertThat(dto.estado()).isEqualTo(EstadoCuestionario.EN_PROCESO);
        assertThat(dto.totalBloques()).isEqualTo(3);
        assertThat(dto.bloqueActual()).isEqualTo(1);
        assertThat(cuestionario.getFechaInicio()).isEqualTo(AHORA);

        List<PreguntaCuestionario> preguntas = todasLasPreguntas();
        assertThat(preguntas).hasSize(6);
        assertThat(cuestionario.getBloques()).allSatisfy(b -> assertThat(b.getPreguntas()).hasSize(2));
        assertThat(preguntas).extracting(PreguntaCuestionario::getModeloPregunta).doesNotHaveDuplicates();
        Map<String, Long> porFactor = preguntas.stream().collect(Collectors.groupingBy(
                p -> p.getModeloPregunta().getModeloFactor().getNombreSnapshot(), Collectors.counting()));
        assertThat(porFactor).containsEntry("F1", 2L).containsEntry("F2", 2L).containsEntry("F3", 2L);

        // Las opciones congelan descripción y ponderación del modelo.
        PreguntaCuestionario primera = preguntas.get(0);
        assertThat(primera.getEnunciadoSnapshot()).isEqualTo(primera.getModeloPregunta().getEnunciadoSnapshot());
        assertThat(primera.getOpciones()).extracting(OpcionCuestionario::getDescripcionSnapshot).containsExactly("Sí", "No");
        assertThat(primera.getOpciones()).extracting(o -> o.getPonderacionSnapshot().toPlainString())
                .containsExactly("10.00", "2.00");
    }

    @Test
    void flujo1C_siYaEstabaEnProcesoNoVuelveASortear() {
        GestorCuestionario gestor = gestor(AHORA);
        gestor.iniciarCuestionario(1L);
        List<PreguntaCuestionario> sorteadas = todasLasPreguntas();

        CuestionarioDTO dto = gestor.iniciarCuestionario(1L);

        assertThat(dto.estado()).isEqualTo(EstadoCuestionario.EN_PROCESO);
        assertThat(todasLasPreguntas()).containsExactlyElementsOf(sorteadas);
    }

    @Test
    void bloqueActualExigeHaberAceptadoLasInstrucciones() {
        GestorCuestionario gestor = gestor(AHORA);
        assertThatThrownBy(() -> gestor.obtenerBloqueActual(1L))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("aceptar las instrucciones");

        gestor.iniciarCuestionario(1L);
        BloqueCuestionarioDTO bloque = gestor.obtenerBloqueActual(1L);

        assertThat(bloque.numero()).isEqualTo(1);
        assertThat(bloque.totalBloques()).isEqualTo(3);
        assertThat(bloque.ultimo()).isFalse();
        assertThat(bloque.preguntas()).hasSize(2);
        assertThat(bloque.preguntas().get(0).opciones()).extracting(o -> o.descripcion()).containsExactly("Sí", "No");
    }

    @Test
    void flujo6A_conUnaPreguntaSinResponderLaInformaYNoGuardaNada() {
        GestorCuestionario gestor = gestor(AHORA);
        gestor.iniciarCuestionario(1L);
        BloqueCuestionario bloque = cuestionario.getBloques().get(0);
        PreguntaCuestionario respondida = bloque.getPreguntas().get(0);
        PreguntaCuestionario faltante = bloque.getPreguntas().get(1);

        BloqueRespondidoDTO datos = new BloqueRespondidoDTO(bloque.getId(), List.of(
                new RespuestaDTO(respondida.getId(), respondida.getOpciones().get(0).getId()),
                // Una opción de otra pregunta no cuenta como respuesta.
                new RespuestaDTO(faltante.getId(), respondida.getOpciones().get(1).getId())));

        assertThatThrownBy(() -> gestor.guardarBloque(1L, datos))
                .isInstanceOfSatisfying(ReglaNegocioException.class, e -> assertThat(e.getErrores())
                        .containsExactly(Map.entry(String.valueOf(faltante.getId()), "La pregunta 2 no ha sido respondida.")));
        assertThat(bloque.estaCompleto()).isFalse();
        assertThat(respondida.getRespuesta()).isNull();
    }

    @Test
    void soloSePuedeResponderElBloquePendiente() {
        GestorCuestionario gestor = gestor(AHORA);
        gestor.iniciarCuestionario(1L);
        BloqueCuestionario segundo = cuestionario.getBloques().get(1);

        assertThatThrownBy(() -> gestor.guardarBloque(1L, responderTodo(segundo)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("bloque pendiente");
        assertThat(segundo.estaCompleto()).isFalse();
    }

    @Test
    void alGuardarElUltimoBloqueCalculaLosPuntajesYQuedaCompleto() {
        GestorCuestionario gestor = gestor(AHORA);
        gestor.iniciarCuestionario(1L);

        CuestionarioDTO dto = null;
        for (int i = 0; i < 3; i++) {
            BloqueCuestionario pendiente = cuestionario.bloquePendiente();
            dto = gestor.guardarBloque(1L, responderTodo(pendiente));
            assertThat(pendiente.estaCompleto()).isTrue();
            assertThat(pendiente.getFechaCompletado()).isEqualTo(AHORA);
        }

        assertThat(dto.estado()).isEqualTo(EstadoCuestionario.COMPLETO);
        assertThat(dto.mensaje()).isEqualTo("El Cuestionario ha sido completado con éxito.");
        assertThat(cuestionario.getFechaFin()).isEqualTo(AHORA);
        assertThat(todasLasPreguntas()).allSatisfy(p -> {
            assertThat(p.getRespondida()).isTrue();
            assertThat(p.getRespuesta().getFechaRespuesta()).isEqualTo(AHORA);
        });

        // F1: Sí + Sí = 10; F2: Sí + No = 6; F3: No + No = 2 (cada suma dividida 2).
        // Liderazgo = (10 + 6) / 2 = 8; Comunicación = 2; total = (8 + 2) / 2 = 5.
        Map<String, String> porCompetencia = cuestionario.getResultados().stream().collect(Collectors.toMap(
                r -> r.getModeloCompetencia().getNombreSnapshot(), r -> r.getPuntajeObtenido().toPlainString()));
        assertThat(porCompetencia).containsEntry("Liderazgo", "8.00").containsEntry("Comunicación", "2.00");
        ResultadoCompetencia liderazgo = cuestionario.getResultados().stream()
                .filter(r -> r.getModeloCompetencia().getNombreSnapshot().equals("Liderazgo")).findFirst().orElseThrow();
        assertThat(liderazgo.getFactores()).extracting(f -> f.getModeloFactor().getNombreSnapshot() + "=" + f.getPuntajeObtenido())
                .containsExactlyInAnyOrder("F1=10.00", "F2=6.00");
        assertThat(cuestionario.getPuntajeTotal()).isEqualByComparingTo("5.00");

        // Finalizar de nuevo es idempotente y ya no se aceptan bloques.
        assertThat(gestor.finalizarCuestionario(1L).estado()).isEqualTo(EstadoCuestionario.COMPLETO);
        assertThatThrownBy(() -> gestor.obtenerBloqueActual(1L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void flujo1A_fueraDelTiempoDeResolucionQuedaIncompletoAunqueSeRechaceElBloque() {
        gestor(AHORA).iniciarCuestionario(1L);
        BloqueCuestionario pendiente = cuestionario.bloquePendiente();

        GestorCuestionario tarde = gestor(AHORA.plusMinutes(61));
        assertThatThrownBy(() -> tarde.guardarBloque(1L, responderTodo(pendiente)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Incompleto");
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.INCOMPLETO);
        assertThat(pendiente.estaCompleto()).isFalse();
        assertThat(tarde.obtenerActivo(1L).mensaje()).contains("INCOMPLETO");
    }

    @Test
    void finalizarConBloquesPendientesSeRechaza() {
        GestorCuestionario gestor = gestor(AHORA);
        assertThatThrownBy(() -> gestor.finalizarCuestionario(1L)).isInstanceOf(ReglaNegocioException.class);
        gestor.iniciarCuestionario(1L);

        assertThatThrownBy(() -> gestor.finalizarCuestionario(1L))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("todos los bloques");
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.EN_PROCESO);
    }

    @Test
    void unModeloSinPreguntasNoSePuedeIniciar() {
        cuestionario.getEvaluacion().getModelo().getCompetencias()
                .forEach(c -> c.getFactores().forEach(f -> f.getPreguntas().clear()));

        assertThatThrownBy(() -> gestor(AHORA).iniciarCuestionario(1L)).isInstanceOf(ReglaNegocioException.class);
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.ACTIVO);
        verify(cuestionarioDAO, never()).guardar(any());
    }

    @Test
    void unaEvaluacionSinModeloCongeladoNoSePuedeIniciar() {
        cuestionario.getEvaluacion().setModelo(null);

        assertThatThrownBy(() -> gestor(AHORA).iniciarCuestionario(1L)).isInstanceOf(ReglaNegocioException.class);
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.ACTIVO);
    }

    @Test
    void unCuestionarioInexistenteResponde404() {
        assertThatThrownBy(() -> gestor(AHORA).obtenerActivo(99L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------------------------------------------------------------------------------------

    private GestorCuestionario gestor(LocalDateTime ahora) {
        Clock reloj = Clock.fixed(ahora.atZone(ZONA).toInstant(), ZONA);
        return new GestorCuestionario(cuestionarioDAO, PROPIEDADES, new PuntajePromedio(), new Random(42), reloj);
    }

    private static ModeloCompetencia competencia(ModeloEvaluacion modelo, String nombre, String minimo) {
        ModeloCompetencia competencia = new ModeloCompetencia();
        competencia.setModeloEvaluacion(modelo);
        competencia.setNombreSnapshot(nombre);
        competencia.setPonderacionMinimaSnapshot(new BigDecimal(minimo));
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
            pregunta.getOpciones().add(opcion(pregunta, 2, "No", "2.00"));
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

    /** Simula los ids que asigna la base al guardar. */
    private Cuestionario asignarIds(Cuestionario guardado) {
        for (BloqueCuestionario bloque : guardado.getBloques()) {
            if (bloque.getId() == null) bloque.setId(proximoId++);
            for (PreguntaCuestionario pregunta : bloque.getPreguntas()) {
                if (pregunta.getId() == null) pregunta.setId(proximoId++);
                for (OpcionCuestionario opcion : pregunta.getOpciones()) {
                    if (opcion.getId() == null) opcion.setId(proximoId++);
                }
            }
        }
        return guardado;
    }

    private List<PreguntaCuestionario> todasLasPreguntas() {
        List<PreguntaCuestionario> preguntas = new ArrayList<>();
        cuestionario.getBloques().forEach(b -> preguntas.addAll(b.getPreguntas()));
        return preguntas;
    }

    /**
     * Responde el bloque con un patrón fijo por factor: F1 siempre "Sí", F3 siempre "No" y F2
     * "Sí" en la primera pregunta que aparezca y "No" en la segunda.
     */
    private BloqueRespondidoDTO responderTodo(BloqueCuestionario bloque) {
        List<RespuestaDTO> respuestas = bloque.getPreguntas().stream().map(p -> {
            String factor = p.getModeloPregunta().getModeloFactor().getNombreSnapshot();
            boolean si = switch (factor) {
                case "F1" -> true;
                case "F3" -> false;
                default -> todasLasPreguntas().stream()
                        .filter(q -> q.getModeloPregunta().getModeloFactor().getNombreSnapshot().equals("F2"))
                        .findFirst().orElseThrow() == p;
            };
            return new RespuestaDTO(p.getId(), p.getOpciones().get(si ? 0 : 1).getId());
        }).toList();
        return new BloqueRespondidoDTO(bloque.getId(), respuestas);
    }
}
