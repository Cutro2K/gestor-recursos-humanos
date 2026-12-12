package com.deso.api.service;

import com.deso.api.dao.AuditoriaDAO;
import com.deso.api.dao.ConsultorDAO;
import com.deso.api.dao.FactorDAO;
import com.deso.api.dao.OpcionRespuestaDAO;
import com.deso.api.dao.PreguntaDAO;
import com.deso.api.dto.ListadoPreguntaDTO;
import com.deso.api.dto.PonderacionDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.exception.RecursoActualmenteEliminadoException;
import com.deso.api.exception.RecursoDuplicadoException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Consultor;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ItemOpcion;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import com.deso.api.model.entity.PreguntaItemOpcionId;
import com.deso.api.model.entity.RegistroAuditoria;
import com.deso.api.model.enums.TipoCompetencia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestorPreguntasTests {

    @Mock
    private PreguntaDAO preguntaDAO;

    @Mock
    private FactorDAO factorDAO;

    @Mock
    private OpcionRespuestaDAO opcionRespuestaDAO;

    @Mock
    private ConsultorDAO consultorDAO;

    @Mock
    private AuditoriaDAO auditoriaDAO;

    @InjectMocks
    private GestorPreguntas gestorPreguntas;

    private Competencia competencia;
    private Factor factor;
    private OpcionRespuesta opcionRespuesta;
    private ItemOpcion item1;
    private ItemOpcion item2;
    private ItemOpcion item3;

    @BeforeEach
    void setUp() {
        competencia = new Competencia(
                1L, "COMP-01", "Trabajo en equipo", "Competencia actitudinal", TipoCompetencia.ACTITUDINAL, false);
        factor = new Factor(
                10L, competencia, "FAC-01", "Colaboración", 1, "Factor de colaboración", false);

        opcionRespuesta = new OpcionRespuesta(
                100L, "Escala Frecuencia", "Tres niveles de frecuencia", false, new ArrayList<>());
        item1 = new ItemOpcion(1001L, opcionRespuesta, 1, "Nunca");
        item2 = new ItemOpcion(1002L, opcionRespuesta, 2, "A veces");
        item3 = new ItemOpcion(1003L, opcionRespuesta, 3, "Siempre");
        opcionRespuesta.getItems().addAll(List.of(item1, item2, item3));
    }

    private PreguntaDTO dtoValidoParaAlta() {
        return new PreguntaDTO(
                null,
                null,
                factor.getId(),
                opcionRespuesta.getId(),
                "  Pregunta Colaboración 1  ",
                "  ¿Comparte información con sus compañeros?  ",
                "  Evalúa apertura comunicacional  ",
                null,
                List.of(
                        new PonderacionDTO(1001L, new BigDecimal("0.00")),
                        new PonderacionDTO(1002L, new BigDecimal("4.50")),
                        new PonderacionDTO(1003L, new BigDecimal("5.50"))
                )
        );
    }

    private Pregunta preguntaPersistida(Long id, boolean activa, boolean eliminada) {
        Pregunta pregunta = new Pregunta(
                id,
                factor,
                opcionRespuesta,
                "Pregunta Existente",
                "¿Participa activamente en reuniones?",
                "Descripción original",
                activa,
                eliminada
        );
        pregunta.getPonderaciones().addAll(List.of(
                new PreguntaItemOpcion(new PreguntaItemOpcionId(id, 1003L), pregunta, item3, new BigDecimal("7.00")),
                new PreguntaItemOpcion(new PreguntaItemOpcionId(id, 1001L), pregunta, item1, new BigDecimal("0.00")),
                new PreguntaItemOpcion(new PreguntaItemOpcionId(id, 1002L), pregunta, item2, new BigDecimal("3.00"))
        ));
        return pregunta;
    }

    @Nested
    @DisplayName("CU 21 - darDeAlta")
    class DarDeAltaTests {

        @Test
        @DisplayName("Da de alta una pregunta válida normalizando textos, asignando activa=true por defecto y ordenando ponderaciones")
        void darDeAlta_exitosoConValoresPorDefecto() {
            PreguntaDTO request = dtoValidoParaAlta();

            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(factor.getId(), "Pregunta Colaboración 1")).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(factor.getId(), "¿Comparte información con sus compañeros?")).thenReturn(false);
            when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> {
                Pregunta p = inv.getArgument(0);
                p.setId(55L);
                return p;
            });

            PreguntaDTO resultado = gestorPreguntas.darDeAlta(request);

            assertThat(resultado.getId()).isEqualTo(55L);
            assertThat(resultado.getCompetenciaId()).isEqualTo(competencia.getId());
            assertThat(resultado.getFactorId()).isEqualTo(factor.getId());
            assertThat(resultado.getOpcionRespuestaId()).isEqualTo(opcionRespuesta.getId());
            assertThat(resultado.getNombre()).isEqualTo("Pregunta Colaboración 1");
            assertThat(resultado.getEnunciado()).isEqualTo("¿Comparte información con sus compañeros?");
            assertThat(resultado.getDescripcion()).isEqualTo("Evalúa apertura comunicacional");
            assertThat(resultado.getActiva()).isTrue();
            assertThat(resultado.getPonderaciones())
                    .extracting(PonderacionDTO::getItemOpcionId, PonderacionDTO::getPonderacion)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(1001L, new BigDecimal("0.00")),
                            org.assertj.core.groups.Tuple.tuple(1002L, new BigDecimal("4.50")),
                            org.assertj.core.groups.Tuple.tuple(1003L, new BigDecimal("5.50"))
                    );
        }

        @Test
        @DisplayName("Da de alta una pregunta inactiva cuando activa=false y convierte descripción en blanco a null")
        void darDeAlta_inactivaYDescripcionEnBlanco() {
            PreguntaDTO request = dtoValidoParaAlta();
            request.setActiva(false);
            request.setDescripcion("    ");

            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> {
                Pregunta p = inv.getArgument(0);
                p.setId(56L);
                return p;
            });

            PreguntaDTO resultado = gestorPreguntas.darDeAlta(request);

            assertThat(resultado.getActiva()).isFalse();
            assertThat(resultado.getDescripcion()).isNull();
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException si factorId es nulo")
        void darDeAlta_factorIdNulo() {
            PreguntaDTO request = dtoValidoParaAlta();
            request.setFactorId(null);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("El factor es obligatorio.");

            verifyNoInteractions(factorDAO, opcionRespuestaDAO, preguntaDAO);
        }

        @Test
        @DisplayName("Lanza RecursoNoEncontradoException si el factor no existe")
        void darDeAlta_factorNoEncontrado() {
            PreguntaDTO request = dtoValidoParaAlta();
            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(RecursoNoEncontradoException.class)
                    .hasMessage("El factor especificado no existe.");

            verify(preguntaDAO, never()).guardar(any());
        }

        @Test
        @DisplayName("Lanza RecursoActualmenteEliminadoException si el factor está eliminado")
        void darDeAlta_factorEliminado() {
            factor.setEliminado(true);
            PreguntaDTO request = dtoValidoParaAlta();
            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(RecursoActualmenteEliminadoException.class)
                    .hasMessage("No se pueden agregar preguntas a un factor eliminado.");

            verify(preguntaDAO, never()).guardar(any());
        }

        @Test
        @DisplayName("Lanza RecursoNoEncontradoException si la opción de respuesta no existe")
        void darDeAlta_opcionRespuestaNoEncontrada() {
            PreguntaDTO request = dtoValidoParaAlta();
            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(RecursoNoEncontradoException.class)
                    .hasMessage("La opción de respuesta especificada no existe.");
        }

        @Test
        @DisplayName("Lanza RecursoActualmenteEliminadoException si la opción de respuesta está eliminada")
        void darDeAlta_opcionRespuestaEliminada() {
            opcionRespuesta.setEliminada(true);
            PreguntaDTO request = dtoValidoParaAlta();
            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(RecursoActualmenteEliminadoException.class)
                    .hasMessage("No se puede asignar una opción de respuesta eliminada.");
        }

        @Test
        @DisplayName("Lanza RecursoDuplicadoException en campo 'nombre' si ya existe una pregunta con ese nombre en el factor")
        void darDeAlta_nombreDuplicado() {
            PreguntaDTO request = dtoValidoParaAlta();
            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(factor.getId(), "Pregunta Colaboración 1")).thenReturn(true);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(RecursoDuplicadoException.class)
                    .hasMessage("Ya existe una pregunta con ese nombre para este factor.")
                    .extracting("campo")
                    .isEqualTo("nombre");
        }

        @Test
        @DisplayName("Lanza RecursoDuplicadoException en campo 'enunciado' si ya existe una pregunta con ese enunciado en el factor")
        void darDeAlta_enunciadoDuplicado() {
            PreguntaDTO request = dtoValidoParaAlta();
            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(factor.getId(), "¿Comparte información con sus compañeros?")).thenReturn(true);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(RecursoDuplicadoException.class)
                    .hasMessage("Ya existe una pregunta con ese enunciado para este factor.")
                    .extracting("campo")
                    .isEqualTo("enunciado");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException si la lista de ponderaciones es nula o vacía")
        void darDeAlta_ponderacionesVacias() {
            PreguntaDTO request = dtoValidoParaAlta();
            request.setPonderaciones(List.of());

            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(eq(factor.getId()), anyString())).thenReturn(false);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Debe informar las ponderaciones para los ítems de la opción de respuesta.");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException si alguna ponderación es negativa o nula")
        void darDeAlta_ponderacionNegativa() {
            PreguntaDTO request = dtoValidoParaAlta();
            request.setPonderaciones(List.of(
                    new PonderacionDTO(1001L, new BigDecimal("-1.00")),
                    new PonderacionDTO(1002L, new BigDecimal("5.00")),
                    new PonderacionDTO(1003L, new BigDecimal("6.00"))
            ));

            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(eq(factor.getId()), anyString())).thenReturn(false);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Las ponderaciones deben ser mayores o iguales a 0.");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException si hay ítems repetidos en las ponderaciones")
        void darDeAlta_itemsRepetidosEnPonderaciones() {
            PreguntaDTO request = dtoValidoParaAlta();
            request.setPonderaciones(List.of(
                    new PonderacionDTO(1001L, new BigDecimal("5.00")),
                    new PonderacionDTO(1001L, new BigDecimal("5.00")),
                    new PonderacionDTO(1003L, new BigDecimal("0.00"))
            ));

            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(eq(factor.getId()), anyString())).thenReturn(false);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Hay ítems de opción repetidos en las ponderaciones.");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException si los ítems enviados no coinciden con los de la opción de respuesta")
        void darDeAlta_itemsNoCoincidenConOpcionRespuesta() {
            PreguntaDTO request = dtoValidoParaAlta();
            request.setPonderaciones(List.of(
                    new PonderacionDTO(1001L, new BigDecimal("5.00")),
                    new PonderacionDTO(9999L, new BigDecimal("5.00"))
            ));

            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(eq(factor.getId()), anyString())).thenReturn(false);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Debe informar exactamente una ponderación por cada ítem de la opción de respuesta.");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException si la sumatoria de ponderaciones no es exactamente 10")
        void darDeAlta_sumaPonderacionesDistintaDeDiez() {
            PreguntaDTO request = dtoValidoParaAlta();
            request.setPonderaciones(List.of(
                    new PonderacionDTO(1001L, new BigDecimal("1.00")),
                    new PonderacionDTO(1002L, new BigDecimal("3.00")),
                    new PonderacionDTO(1003L, new BigDecimal("5.50"))
            ));

            when(factorDAO.buscarPorId(factor.getId())).thenReturn(Optional.of(factor));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.existePorFactorYNombre(eq(factor.getId()), anyString())).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(eq(factor.getId()), anyString())).thenReturn(false);

            assertThatThrownBy(() -> gestorPreguntas.darDeAlta(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("La sumatoria de puntajes no es exactamente 10.");
        }
    }

    @Nested
    @DisplayName("CU 20 - buscarConFiltros y buscarPorId")
    class ConsultaTests {

        @Test
        @DisplayName("buscarConFiltros mapea correctamente el listado con datos de factor, competencia y opción")
        void buscarConFiltros_exitoso() {
            Pregunta pregunta = preguntaPersistida(50L, true, false);
            when(preguntaDAO.buscarConFiltros(1L, 10L, "Existente", "reuniones", true, 0, 25))
                    .thenReturn(List.of(pregunta));

            List<ListadoPreguntaDTO> resultado = gestorPreguntas.buscarConFiltros(
                    1L, 10L, "Existente", "reuniones", true, 0, 25);

            assertThat(resultado).hasSize(1);
            ListadoPreguntaDTO item = resultado.getFirst();
            assertThat(item.getId()).isEqualTo(50L);
            assertThat(item.getNombre()).isEqualTo("Pregunta Existente");
            assertThat(item.getEnunciado()).isEqualTo("¿Participa activamente en reuniones?");
            assertThat(item.getFactorId()).isEqualTo(10L);
            assertThat(item.getNombreFactor()).isEqualTo("Colaboración");
            assertThat(item.getCompetenciaId()).isEqualTo(1L);
            assertThat(item.getNombreCompetencia()).isEqualTo("Trabajo en equipo");
            assertThat(item.getOpcionRespuestaId()).isEqualTo(100L);
            assertThat(item.getNombreOpcionRespuesta()).isEqualTo("Escala Frecuencia");
            assertThat(item.getActiva()).isTrue();
        }

        @Test
        @DisplayName("buscarPorId devuelve el detalle con ponderaciones ordenadas según el orden de cada ítem")
        void buscarPorId_exitoso() {
            Pregunta pregunta = preguntaPersistida(50L, true, false);
            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(pregunta));

            PreguntaDTO resultado = gestorPreguntas.buscarPorId(50L);

            assertThat(resultado.getId()).isEqualTo(50L);
            assertThat(resultado.getCompetenciaId()).isEqualTo(1L);
            assertThat(resultado.getFactorId()).isEqualTo(10L);
            assertThat(resultado.getPonderaciones())
                    .extracting(PonderacionDTO::getItemOpcionId)
                    .containsExactly(1001L, 1002L, 1003L);
        }

        @Test
        @DisplayName("buscarPorId lanza IllegalArgumentException si el ID es nulo")
        void buscarPorId_idNulo() {
            assertThatThrownBy(() -> gestorPreguntas.buscarPorId(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("El ID de la pregunta no puede ser nulo.");
        }

        @Test
        @DisplayName("buscarPorId lanza RecursoNoEncontradoException si la pregunta no existe")
        void buscarPorId_noEncontrada() {
            when(preguntaDAO.buscarPorId(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> gestorPreguntas.buscarPorId(999L))
                    .isInstanceOf(RecursoNoEncontradoException.class)
                    .hasMessage("No se encontró la pregunta con ID 999.");
        }

        @Test
        @DisplayName("buscarPorId lanza RecursoActualmenteEliminadoException si la pregunta tiene baja lógica")
        void buscarPorId_eliminada() {
            Pregunta eliminada = preguntaPersistida(50L, false, true);
            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(eliminada));

            assertThatThrownBy(() -> gestorPreguntas.buscarPorId(50L))
                    .isInstanceOf(RecursoActualmenteEliminadoException.class)
                    .hasMessage("La pregunta con ID 50 se encuentra eliminada.");
        }
    }

    @Nested
    @DisplayName("CU 22 - actualizar")
    class ActualizarTests {

        @Test
        @DisplayName("Actualiza textos, estado y ponderaciones ignorando cambios en factorId")
        void actualizar_exitosoCambiandoCamposYReemplazandoPonderaciones() {
            Pregunta existente = preguntaPersistida(50L, true, false);
            PreguntaDTO modificacion = new PreguntaDTO(
                    50L,
                    999L,
                    888L, // Debe ignorarse: el factor no cambia en CU 22
                    opcionRespuesta.getId(),
                    "  Nombre Actualizado  ",
                    "  ¿Enunciado actualizado?  ",
                    "  Nueva descripción  ",
                    false,
                    List.of(
                            new PonderacionDTO(1001L, new BigDecimal("1.00")),
                            new PonderacionDTO(1002L, new BigDecimal("4.00")),
                            new PonderacionDTO(1003L, new BigDecimal("5.00"))
                    )
            );

            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(existente));
            when(preguntaDAO.existePorFactorYNombre(factor.getId(), "Nombre Actualizado")).thenReturn(false);
            when(preguntaDAO.existePorFactorYEnunciado(factor.getId(), "¿Enunciado actualizado?")).thenReturn(false);
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

            PreguntaDTO resultado = gestorPreguntas.actualizar(modificacion);

            assertThat(resultado.getFactorId()).isEqualTo(factor.getId());
            assertThat(resultado.getNombre()).isEqualTo("Nombre Actualizado");
            assertThat(resultado.getEnunciado()).isEqualTo("¿Enunciado actualizado?");
            assertThat(resultado.getDescripcion()).isEqualTo("Nueva descripción");
            assertThat(resultado.getActiva()).isFalse();
            assertThat(resultado.getPonderaciones())
                    .extracting(PonderacionDTO::getPonderacion)
                    .containsExactly(new BigDecimal("1.00"), new BigDecimal("4.00"), new BigDecimal("5.00"));
            verify(preguntaDAO, times(2)).guardar(existente);
        }

        @Test
        @DisplayName("Conserva el mismo nombre/enunciado sin fallar por duplicado y mantiene activa si llega null")
        void actualizar_mismoNombreYEnunciadoYActivaNull() {
            Pregunta existente = preguntaPersistida(50L, false, false);
            PreguntaDTO modificacion = new PreguntaDTO(
                    50L,
                    null,
                    null,
                    opcionRespuesta.getId(),
                    "  PREGUNTA EXISTENTE  ", // Mismo nombre ignorando mayúsculas
                    "¿participa activamente en reuniones?", // Mismo enunciado ignorando mayúsculas
                    null,
                    null, // Conserva false
                    List.of(
                            new PonderacionDTO(1001L, new BigDecimal("2.00")),
                            new PonderacionDTO(1002L, new BigDecimal("3.00")),
                            new PonderacionDTO(1003L, new BigDecimal("5.00"))
                    )
            );

            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(existente));
            when(opcionRespuestaDAO.buscarPorId(opcionRespuesta.getId())).thenReturn(Optional.of(opcionRespuesta));
            when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

            PreguntaDTO resultado = gestorPreguntas.actualizar(modificacion);

            assertThat(resultado.getActiva()).isFalse();
            assertThat(resultado.getDescripcion()).isNull();
            verify(preguntaDAO, never()).existePorFactorYNombre(any(), any());
            verify(preguntaDAO, never()).existePorFactorYEnunciado(any(), any());
        }

        @Test
        @DisplayName("Lanza RecursoDuplicadoException si el nuevo nombre ya existe en otra pregunta del mismo factor")
        void actualizar_nombreDuplicadoEnOtraPregunta() {
            Pregunta existente = preguntaPersistida(50L, true, false);
            PreguntaDTO modificacion = new PreguntaDTO(
                    50L,
                    null,
                    null,
                    opcionRespuesta.getId(),
                    "Otro Nombre Existente",
                    existente.getEnunciado(),
                    null,
                    true,
                    List.of(
                            new PonderacionDTO(1001L, new BigDecimal("2.00")),
                            new PonderacionDTO(1002L, new BigDecimal("3.00")),
                            new PonderacionDTO(1003L, new BigDecimal("5.00"))
                    )
            );

            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(existente));
            when(preguntaDAO.existePorFactorYNombre(factor.getId(), "Otro Nombre Existente")).thenReturn(true);

            assertThatThrownBy(() -> gestorPreguntas.actualizar(modificacion))
                    .isInstanceOf(RecursoDuplicadoException.class)
                    .extracting("campo")
                    .isEqualTo("nombre");
        }

        @Test
        @DisplayName("Lanza RecursoDuplicadoException si el nuevo enunciado ya existe en otra pregunta del mismo factor")
        void actualizar_enunciadoDuplicadoEnOtraPregunta() {
            Pregunta existente = preguntaPersistida(50L, true, false);
            PreguntaDTO modificacion = new PreguntaDTO(
                    50L,
                    null,
                    null,
                    opcionRespuesta.getId(),
                    existente.getNombre(),
                    "¿Otro enunciado duplicado?",
                    null,
                    true,
                    List.of(
                            new PonderacionDTO(1001L, new BigDecimal("2.00")),
                            new PonderacionDTO(1002L, new BigDecimal("3.00")),
                            new PonderacionDTO(1003L, new BigDecimal("5.00"))
                    )
            );

            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(existente));
            when(preguntaDAO.existePorFactorYEnunciado(factor.getId(), "¿Otro enunciado duplicado?")).thenReturn(true);

            assertThatThrownBy(() -> gestorPreguntas.actualizar(modificacion))
                    .isInstanceOf(RecursoDuplicadoException.class)
                    .extracting("campo")
                    .isEqualTo("enunciado");
        }

        @Test
        @DisplayName("Lanza RecursoNoEncontradoException si la pregunta a modificar no existe")
        void actualizar_preguntaNoEncontrada() {
            PreguntaDTO modificacion = dtoValidoParaAlta();
            modificacion.setId(404L);
            when(preguntaDAO.buscarPorId(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> gestorPreguntas.actualizar(modificacion))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }

        @Test
        @DisplayName("Lanza RecursoActualmenteEliminadoException si la pregunta a modificar está eliminada")
        void actualizar_preguntaEliminada() {
            Pregunta eliminada = preguntaPersistida(50L, false, true);
            PreguntaDTO modificacion = dtoValidoParaAlta();
            modificacion.setId(50L);
            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(eliminada));

            assertThatThrownBy(() -> gestorPreguntas.actualizar(modificacion))
                    .isInstanceOf(RecursoActualmenteEliminadoException.class);
        }
    }

    @Nested
    @DisplayName("CU 23 - eliminarLogicamente")
    class EliminarLogicamenteTests {

        @Test
        @DisplayName("Realiza la baja lógica de la pregunta y guarda el registro de auditoría del consultor")
        void eliminarLogicamente_exitoso() {
            Consultor consultor = new Consultor(
                    7L, "JPIGHIN", "Jose", "Pighin", "jose@deso.com", true, LocalDateTime.now());
            Pregunta pregunta = preguntaPersistida(50L, true, false);

            when(consultorDAO.buscarPorId(7L)).thenReturn(Optional.of(consultor));
            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(pregunta));

            gestorPreguntas.eliminarLogicamente(50L, 7L);

            verify(preguntaDAO).eliminarLogicamente(50L);

            ArgumentCaptor<RegistroAuditoria> captor = ArgumentCaptor.forClass(RegistroAuditoria.class);
            verify(auditoriaDAO).guardar(captor.capture());

            RegistroAuditoria registro = captor.getValue();
            assertThat(registro.getConsultor()).isSameAs(consultor);
            assertThat(registro.getAccion()).isEqualTo("BAJA");
            assertThat(registro.getEntidad()).isEqualTo("PREGUNTA");
            assertThat(registro.getEntidadId()).isEqualTo(50L);
            assertThat(registro.getDetalle()).isEqualTo("Baja lógica de la pregunta Pregunta Existente");
            assertThat(registro.getFechaHora()).isNotNull();
        }

        @Test
        @DisplayName("Lanza CredencialesInvalidasException si el consultor no existe")
        void eliminarLogicamente_consultorNoEncontrado() {
            when(consultorDAO.buscarPorId(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> gestorPreguntas.eliminarLogicamente(50L, 99L))
                    .isInstanceOf(CredencialesInvalidasException.class)
                    .hasMessage("La sesión no es válida o venció");

            verifyNoInteractions(preguntaDAO, auditoriaDAO);
        }

        @Test
        @DisplayName("Lanza CredencialesInvalidasException si el consultor está inactivo")
        void eliminarLogicamente_consultorInactivo() {
            Consultor inactivo = new Consultor(
                    7L, "JPIGHIN", "Jose", "Pighin", "jose@deso.com", false, LocalDateTime.now());
            when(consultorDAO.buscarPorId(7L)).thenReturn(Optional.of(inactivo));

            assertThatThrownBy(() -> gestorPreguntas.eliminarLogicamente(50L, 7L))
                    .isInstanceOf(CredencialesInvalidasException.class)
                    .hasMessage("La sesión no es válida o venció");

            verifyNoInteractions(preguntaDAO, auditoriaDAO);
        }

        @Test
        @DisplayName("Lanza RecursoNoEncontradoException si la pregunta no existe")
        void eliminarLogicamente_preguntaNoEncontrada() {
            Consultor consultor = new Consultor(
                    7L, "JPIGHIN", "Jose", "Pighin", "jose@deso.com", true, LocalDateTime.now());
            when(consultorDAO.buscarPorId(7L)).thenReturn(Optional.of(consultor));
            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> gestorPreguntas.eliminarLogicamente(50L, 7L))
                    .isInstanceOf(RecursoNoEncontradoException.class);

            verify(preguntaDAO, never()).eliminarLogicamente(any());
            verifyNoInteractions(auditoriaDAO);
        }

        @Test
        @DisplayName("Lanza RecursoActualmenteEliminadoException si la pregunta ya fue eliminada")
        void eliminarLogicamente_preguntaYaEliminada() {
            Consultor consultor = new Consultor(
                    7L, "JPIGHIN", "Jose", "Pighin", "jose@deso.com", true, LocalDateTime.now());
            Pregunta eliminada = preguntaPersistida(50L, false, true);

            when(consultorDAO.buscarPorId(7L)).thenReturn(Optional.of(consultor));
            when(preguntaDAO.buscarPorId(50L)).thenReturn(Optional.of(eliminada));

            assertThatThrownBy(() -> gestorPreguntas.eliminarLogicamente(50L, 7L))
                    .isInstanceOf(RecursoActualmenteEliminadoException.class);

            verify(preguntaDAO, never()).eliminarLogicamente(any());
            verifyNoInteractions(auditoriaDAO);
        }
    }
}