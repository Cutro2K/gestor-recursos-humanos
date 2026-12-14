package com.deso.api.service.ia;

import com.deso.api.dao.FactorDAO;
import com.deso.api.dao.OpcionRespuestaDAO;
import com.deso.api.dao.PreguntaDAO;
import com.deso.api.dto.PonderacionDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.RecursoActualmenteEliminadoException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.exception.ReglaNegocioException;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ItemOpcion;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import com.deso.api.model.entity.PreguntaItemOpcionId;
import com.deso.api.model.enums.TipoCompetencia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GestorGeneracionPreguntasTests {

    @Mock
    private FactorDAO factorDAO;
    @Mock
    private OpcionRespuestaDAO opcionRespuestaDAO;
    @Mock
    private PreguntaDAO preguntaDAO;

    private final GeneradorFalso generador = new GeneradorFalso();
    private GestorGeneracionPreguntas gestor;

    private Factor alcance;
    private Factor tiempo;
    private OpcionRespuesta verdaderoFalso;
    private OpcionRespuesta escala;

    @BeforeEach
    void setUp() {
        gestor = new GestorGeneracionPreguntas(generador, factorDAO, opcionRespuestaDAO, preguntaDAO, 3);

        Competencia proyectos = new Competencia(1L, "COMP-01", "Gestión de Proyectos",
                "Capacidad para planificar proyectos.", TipoCompetencia.TECNICA, false);
        alcance = new Factor(1L, proyectos, "FAC-01", "Gestión del alcance", 1, "Requerimientos y WBS.", false);
        tiempo = new Factor(2L, proyectos, "FAC-02", "Gestión del tiempo", 2, "Camino crítico.", false);
        verdaderoFalso = opcion(1L, "VERDADERO_FALSO", "Verdadero", "Falso");
        escala = opcion(2L, "ESCALA_DESEMPENO", "Malo", "Regular", "Bueno", "Muy Bueno", "Excelente");

        when(factorDAO.buscarPorId(1L)).thenReturn(Optional.of(alcance));
        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(tiempo));
        when(opcionRespuestaDAO.buscarPorId(1L)).thenReturn(Optional.of(verdaderoFalso));
        when(opcionRespuestaDAO.buscarPorId(2L)).thenReturn(Optional.of(escala));
        when(preguntaDAO.buscarConFiltros(any(), any(), any(), any(), any(), any(), any())).thenReturn(List.of());
    }

    @Test
    void devuelveUnBorradorSinGuardarConLasPonderacionesPorItem() {
        generador.responder(generada("Alcance y WBS", " ¿La WBS descompone el alcance? ", "Evalúa la WBS.",
                "Verdadero", "10", "Falso", "0"));

        PreguntaDTO borrador = gestor.generarBorrador(1L, 1L);

        assertThat(borrador.getId()).isNull();
        assertThat(borrador.getFactorId()).isEqualTo(1L);
        assertThat(borrador.getCompetenciaId()).isEqualTo(1L);
        assertThat(borrador.getOpcionRespuestaId()).isEqualTo(1L);
        assertThat(borrador.getNombre()).isEqualTo("Alcance y WBS");
        assertThat(borrador.getEnunciado()).isEqualTo("¿La WBS descompone el alcance?");
        assertThat(borrador.getActiva()).isTrue();
        assertThat(ponderaciones(borrador)).containsExactly(entrada(11L, "10.00"), entrada(12L, "0.00"));
        assertThat(generador.pedidos).hasSize(1);
    }

    @Test
    void pasaAlModeloElContextoDelFactorYLaOpcion() {
        when(preguntaDAO.buscarConFiltros(isNull(), eq(1L), isNull(), isNull(), isNull(), eq(0), any()))
                .thenReturn(List.of(pregunta(5L, alcance, verdaderoFalso, "WBS", "¿Qué es la WBS?", "10", "0")));
        generador.responder(generada("Línea base", "¿Hay línea base?", null, "Verdadero", "10", "Falso", "0"));

        gestor.generarBorrador(1L, 1L);

        SolicitudPregunta pedido = generador.pedidos.getFirst();
        assertThat(pedido.competencia()).isEqualTo("Gestión de Proyectos");
        assertThat(pedido.tipoCompetencia()).isEqualTo("TECNICA");
        assertThat(pedido.factor()).isEqualTo("Gestión del alcance");
        assertThat(pedido.descripcionFactor()).isEqualTo("Requerimientos y WBS.");
        assertThat(pedido.opcionRespuesta()).isEqualTo("VERDADERO_FALSO");
        assertThat(pedido.items()).containsExactly("Verdadero", "Falso");
        assertThat(pedido.existentes()).containsExactly("¿Qué es la WBS?");
        assertThat(pedido.erroresPrevios()).isEmpty();
    }

    @Test
    void usaComoEjemplosPreguntasConLaMismaOpcionQueSumanDiezPrimeroDelMismoFactor() {
        List<Pregunta> banco = List.of(
                pregunta(1L, tiempo, verdaderoFalso, "Camino crítico", "¿El camino crítico es el más largo?", "10", "0"),
                pregunta(2L, alcance, escala, "Escala vieja", "¿Cómo calificás?", "0", "3", "6", "8.5", "10"),
                pregunta(3L, alcance, verdaderoFalso, "Línea base", "¿Hay línea base?", "10", "0"),
                pregunta(4L, alcance, verdaderoFalso, "Suma mal", "¿Suma mal?", "5", "0"));
        when(preguntaDAO.buscarConFiltros(isNull(), isNull(), isNull(), isNull(), eq(true), eq(0), any()))
                .thenReturn(banco);
        generador.responder(generada("Nueva", "¿Nueva?", null, "Verdadero", "10", "Falso", "0"));

        gestor.generarBorrador(1L, 1L);

        List<SolicitudPregunta.Ejemplo> ejemplos = generador.pedidos.getFirst().ejemplos();
        assertThat(ejemplos).extracting(SolicitudPregunta.Ejemplo::nombre).containsExactly("Línea base", "Camino crítico");
        assertThat(ejemplos.getFirst().ponderaciones()).containsExactly(
                Map.entry("Verdadero", new BigDecimal("10")), Map.entry("Falso", new BigDecimal("0")));
    }

    @Test
    void escalaLasPonderacionesParaQueSumenExactamenteDiez() {
        generador.responder(generada("Valor ganado", "¿Cómo aplicás el valor ganado?", null,
                "Malo", "0", "Regular", "3", "Bueno", "6", "Muy Bueno", "8.5", "Excelente", "10"));

        PreguntaDTO borrador = gestor.generarBorrador(2L, 2L);

        // 27.5 puntos -> x 10/27.5; el redondeo que sobra va al ítem de mayor puntaje
        assertThat(ponderaciones(borrador)).containsExactly(
                entrada(21L, "0.00"), entrada(22L, "1.09"), entrada(23L, "2.18"), entrada(24L, "3.09"),
                entrada(25L, "3.64"));
        assertThat(suma(borrador)).isEqualByComparingTo("10");
    }

    @Test
    void escalarADiezCorrigeElRedondeoEnElItemMayor() {
        Map<Long, BigDecimal> tercios = new LinkedHashMap<>();
        tercios.put(1L, BigDecimal.ONE);
        tercios.put(2L, BigDecimal.ONE);
        tercios.put(3L, new BigDecimal("1.0001"));

        List<PonderacionDTO> escaladas = GestorGeneracionPreguntas.escalarADiez(tercios);

        assertThat(escaladas).extracting(p -> p.getPonderacion().toPlainString()).containsExactly("3.33", "3.33", "3.34");
    }

    @Test
    void reconoceLosItemsSinDistinguirMayusculasNiEspacios() {
        generador.responder(generada("WBS", "¿WBS?", null, " verdadero ", "10", "FALSO", "0"));

        PreguntaDTO borrador = gestor.generarBorrador(1L, 1L);

        assertThat(ponderaciones(borrador)).containsExactly(entrada(11L, "10.00"), entrada(12L, "0.00"));
    }

    @Test
    void siLaPropuestaNoCumpleLasReglasPideOtraConLosMotivos() {
        generador.responder(generada("x".repeat(60), "¿WBS?", null, "Verdadero", "10", "Falso", "0"));
        generador.responder(generada("WBS", "¿WBS?", null, "Verdadero", "10", "Falso", "0"));

        PreguntaDTO borrador = gestor.generarBorrador(1L, 1L);

        assertThat(borrador.getNombre()).isEqualTo("WBS");
        assertThat(generador.pedidos).hasSize(2);
        assertThat(generador.pedidos.get(1).erroresPrevios())
                .containsExactly("El nombre tiene 60 caracteres y el máximo es 50.");
    }

    @Test
    void rechazaNombreOEnunciadoRepetidosEnElFactor() {
        when(preguntaDAO.existePorFactorYNombre(1L, "WBS")).thenReturn(true);
        when(preguntaDAO.existePorFactorYEnunciado(1L, "¿Qué es la WBS?")).thenReturn(true);
        generador.responder(generada("WBS", "¿Qué es la WBS?", null, "Verdadero", "10", "Falso", "0"));
        generador.responder(generada("WBS 2", "¿Para qué sirve la WBS?", null, "Verdadero", "10", "Falso", "0"));

        gestor.generarBorrador(1L, 1L);

        assertThat(generador.pedidos.get(1).erroresPrevios()).containsExactly(
                "Ya existe una pregunta llamada \"WBS\" en el factor: usá otro nombre.",
                "El enunciado repite una pregunta que ya existe en el factor.");
    }

    @Test
    void rechazaPonderacionesFaltantesNegativasOTodasEnCero() {
        generador.responder(generada("A", "¿A?", null, "Verdadero", "10"));
        generador.responder(generada("B", "¿B?", null, "Verdadero", "-1", "Falso", "11"));
        generador.responder(generada("C", "¿C?", null, "Verdadero", "0", "Falso", "0"));

        assertThatThrownBy(() -> gestor.generarBorrador(1L, 1L))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("El modelo no generó una pregunta válida en 3 intentos.")
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getErrores()).containsExactly(Map.entry("error1",
                        "Todas las ponderaciones son 0: el ítem correcto o el mejor nivel debe recibir puntos.")));
        assertThat(generador.pedidos.get(1).erroresPrevios()).containsExactly("Falta la ponderación del ítem \"Falso\".");
        assertThat(generador.pedidos.get(2).erroresPrevios())
                .containsExactly("La ponderación del ítem \"Verdadero\" no puede ser negativa.");
    }

    @Test
    void unaRespuestaQueNoEsJsonCuentaComoIntentoFallido() {
        generador.fallar();
        generador.responder(generada("WBS", "¿WBS?", "  ", "Verdadero", "10", "Falso", "0"));

        PreguntaDTO borrador = gestor.generarBorrador(1L, 1L);

        assertThat(borrador.getDescripcion()).isNull();
        assertThat(generador.pedidos.get(1).erroresPrevios()).containsExactly("La respuesta no tenía el formato JSON pedido.");
    }

    @Test
    void rechazaFactorUOpcionInexistentesOEliminados() {
        when(factorDAO.buscarPorId(9L)).thenReturn(Optional.empty());
        when(opcionRespuestaDAO.buscarPorId(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gestor.generarBorrador(9L, 1L)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> gestor.generarBorrador(1L, 9L)).isInstanceOf(RecursoNoEncontradoException.class);

        alcance.setEliminado(true);
        assertThatThrownBy(() -> gestor.generarBorrador(1L, 1L)).isInstanceOf(RecursoActualmenteEliminadoException.class);
        alcance.setEliminado(false);
        verdaderoFalso.setEliminada(true);
        assertThatThrownBy(() -> gestor.generarBorrador(1L, 1L)).isInstanceOf(RecursoActualmenteEliminadoException.class);
        assertThat(generador.pedidos).isEmpty();
    }

    @Test
    void rechazaUnaOpcionSinItems() {
        OpcionRespuesta vacia = opcion(3L, "VACIA");
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(vacia));

        assertThatThrownBy(() -> gestor.generarBorrador(1L, 3L))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("La opción de respuesta no tiene ítems para ponderar.");
    }

    @Test
    void elMinimoEsUnIntento() {
        gestor = new GestorGeneracionPreguntas(generador, factorDAO, opcionRespuestaDAO, preguntaDAO, 0);
        generador.responder(generada("", "¿A?", null, "Verdadero", "10", "Falso", "0"));

        assertThatThrownBy(() -> gestor.generarBorrador(1L, 1L))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("El modelo no generó una pregunta válida en 1 intentos.");
    }

    // ---------------------------------------------------------------------------------------

    /** Generador que devuelve las respuestas encoladas y registra cada pedido. */
    private static final class GeneradorFalso implements GeneradorPreguntas {
        private final Deque<Object> respuestas = new ArrayDeque<>();
        private final List<SolicitudPregunta> pedidos = new ArrayList<>();

        void responder(PreguntaGenerada generada) {
            respuestas.add(generada);
        }

        void fallar() {
            respuestas.add(new RespuestaModeloInvalidaException("no es JSON", null));
        }

        @Override
        public PreguntaGenerada generar(SolicitudPregunta solicitud) {
            pedidos.add(solicitud);
            Object siguiente = respuestas.poll();
            if (siguiente instanceof RespuestaModeloInvalidaException e) {
                throw e;
            }
            return siguiente == null ? generada("", "", null) : (PreguntaGenerada) siguiente;
        }
    }

    private static PreguntaGenerada generada(String nombre, String enunciado, String descripcion, String... itemYValor) {
        Map<String, BigDecimal> ponderaciones = new LinkedHashMap<>();
        for (int i = 0; i < itemYValor.length; i += 2) {
            ponderaciones.put(itemYValor[i], new BigDecimal(itemYValor[i + 1]));
        }
        return new PreguntaGenerada(nombre, enunciado, descripcion, ponderaciones);
    }

    /** Opción con ítems de id = id de la opción x 10 + orden (11, 12... o 21, 22...). */
    private static OpcionRespuesta opcion(Long id, String nombre, String... items) {
        OpcionRespuesta opcion = new OpcionRespuesta(id, nombre, "Descripción de " + nombre, false, new ArrayList<>());
        for (int i = 0; i < items.length; i++) {
            opcion.getItems().add(new ItemOpcion(id * 10 + i + 1, opcion, i + 1, items[i]));
        }
        return opcion;
    }

    private static Pregunta pregunta(Long id, Factor factor, OpcionRespuesta opcion, String nombre, String enunciado,
                                     String... valores) {
        Pregunta pregunta = new Pregunta(id, factor, opcion, nombre, enunciado, null, true, false);
        for (int i = 0; i < valores.length; i++) {
            ItemOpcion item = opcion.getItems().get(i);
            pregunta.getPonderaciones().add(new PreguntaItemOpcion(
                    new PreguntaItemOpcionId(id, item.getId()), pregunta, item, new BigDecimal(valores[i])));
        }
        return pregunta;
    }

    private static List<Map.Entry<Long, String>> ponderaciones(PreguntaDTO borrador) {
        return borrador.getPonderaciones().stream()
                .map(p -> Map.entry(p.getItemOpcionId(), p.getPonderacion().toPlainString()))
                .toList();
    }

    private static Map.Entry<Long, String> entrada(Long item, String valor) {
        return Map.entry(item, valor);
    }

    private static BigDecimal suma(PreguntaDTO borrador) {
        return borrador.getPonderaciones().stream().map(PonderacionDTO::getPonderacion).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
