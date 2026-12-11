package com.deso.api.service;

import com.deso.api.dao.AuditoriaDAO;
import com.deso.api.dao.ConsultorDAO;
import com.deso.api.dao.FactorDAO;
import com.deso.api.dao.OpcionRespuestaDAO;
import com.deso.api.dao.PreguntaDAO;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

    private Pregunta preguntaBase;
    private OpcionRespuesta opcionBase;
    private ItemOpcion item1;
    private ItemOpcion item2;

    @BeforeEach
    void setUp() {
        Competencia competencia = new Competencia();
        competencia.setId(1L);
        competencia.setNombre("LIDERAZGO");

        Factor factor = new Factor();
        factor.setId(2L);
        factor.setCompetencia(competencia);
        factor.setNombre("COMUNICACION");

        opcionBase = new OpcionRespuesta();
        opcionBase.setId(3L);
        opcionBase.setNombre("ESCALA BINARIA");
        opcionBase.setEliminada(false);

        item1 = new ItemOpcion();
        item1.setId(10L);
        item1.setOrden(1);
        item1.setDescripcion("SI");
        item1.setOpcionRespuesta(opcionBase);

        item2 = new ItemOpcion();
        item2.setId(11L);
        item2.setOrden(2);
        item2.setDescripcion("NO");
        item2.setOpcionRespuesta(opcionBase);

        opcionBase.setItems(List.of(item1, item2));

        preguntaBase = new Pregunta();
        preguntaBase.setId(100L);
        preguntaBase.setFactor(factor);
        preguntaBase.setOpcionRespuesta(opcionBase);
        preguntaBase.setNombre("PREG 1");
        preguntaBase.setEnunciado("ENUNCIADO ORIGINAL");
        preguntaBase.setDescripcion("DESC ORIGINAL");
        preguntaBase.setActiva(true);
        preguntaBase.setEliminada(false);
    }

    @Test
    void buscarPorId_existenteActiva_devuelveDTOConPonderaciones() {
        PreguntaItemOpcion pio1 = new PreguntaItemOpcion(
                new PreguntaItemOpcionId(100L, 10L), preguntaBase, item1, new BigDecimal("7.00"));
        PreguntaItemOpcion pio2 = new PreguntaItemOpcion(
                new PreguntaItemOpcionId(100L, 11L), preguntaBase, item2, new BigDecimal("3.00"));
        // Desordenadas a propósito: el DTO las devuelve según el orden del ítem.
        preguntaBase.getPonderaciones().addAll(List.of(pio2, pio1));

        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));

        PreguntaDTO resultado = gestorPreguntas.buscarPorId(100L);

        assertEquals(100L, resultado.getId());
        assertEquals(1L, resultado.getCompetenciaId());
        assertEquals(2L, resultado.getFactorId());
        assertEquals("PREG 1", resultado.getNombre());
        assertEquals(2, resultado.getPonderaciones().size());
        assertEquals(10L, resultado.getPonderaciones().get(0).getItemOpcionId());
        assertEquals(0, new BigDecimal("7.00").compareTo(resultado.getPonderaciones().get(0).getPonderacion()));
        assertEquals(11L, resultado.getPonderaciones().get(1).getItemOpcionId());
    }

    @Test
    void buscarPorId_inexistente_lanzaRecursoNoEncontrado() {
        when(preguntaDAO.buscarPorId(999L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> gestorPreguntas.buscarPorId(999L));
    }

    @Test
    void buscarPorId_eliminada_lanzaRecursoActualmenteEliminado() {
        preguntaBase.setEliminada(true);
        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));

        assertThrows(RecursoActualmenteEliminadoException.class, () -> gestorPreguntas.buscarPorId(100L));
    }

    @Test
    void actualizar_datosValidos_recortaTextosSinPasarAMayusculasYReemplazaPonderaciones() {
        PreguntaDTO dto = crearDtoValido();

        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Preg actualizada")).thenReturn(false);
        when(preguntaDAO.existePorFactorYEnunciado(2L, "Nuevo enunciado")).thenReturn(false);
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

        PreguntaDTO resultado = gestorPreguntas.actualizar(dto);

        assertEquals("Preg actualizada", resultado.getNombre());
        assertEquals("Nuevo enunciado", resultado.getEnunciado());
        assertEquals("Nueva desc", resultado.getDescripcion());
        assertEquals(2, resultado.getPonderaciones().size());

        // Las ponderaciones se reemplazan en la colección de la entidad (cascade + orphanRemoval).
        assertEquals(2, preguntaBase.getPonderaciones().size());
        assertEquals(new PreguntaItemOpcionId(100L, 10L), preguntaBase.getPonderaciones().get(0).getId());
        assertEquals(0, new BigDecimal("6.00").compareTo(preguntaBase.getPonderaciones().get(0).getPonderacion()));
        assertEquals(new PreguntaItemOpcionId(100L, 11L), preguntaBase.getPonderaciones().get(1).getId());
        verify(preguntaDAO, times(2)).guardar(preguntaBase);
    }

    @Test
    void actualizar_conservaLaPreguntaComoDuenaDeLasNuevasPonderacionesYDescartaLasAnteriores() {
        PreguntaItemOpcion anterior = new PreguntaItemOpcion(
                new PreguntaItemOpcionId(100L, 10L), preguntaBase, item1, new BigDecimal("10.00"));
        preguntaBase.getPonderaciones().add(anterior);

        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Preg actualizada")).thenReturn(false);
        when(preguntaDAO.existePorFactorYEnunciado(2L, "Nuevo enunciado")).thenReturn(false);
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

        gestorPreguntas.actualizar(crearDtoValido());

        assertFalse(preguntaBase.getPonderaciones().contains(anterior));
        assertTrue(preguntaBase.getPonderaciones().stream().allMatch(p -> p.getPregunta() == preguntaBase));
    }

    @Test
    void actualizar_nombreDuplicadoEnFactor_lanzaRecursoDuplicado() {
        PreguntaDTO dto = crearDtoValido();

        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Preg actualizada")).thenReturn(true);

        assertThrows(RecursoDuplicadoException.class, () -> gestorPreguntas.actualizar(dto));
        verify(preguntaDAO, never()).guardar(any());
    }

    @Test
    void actualizar_ponderacionesNoSumanDiez_lanzaIllegalArgument() {
        PreguntaDTO dto = crearDtoValido();
        dto.setPonderaciones(List.of(
                new PonderacionDTO(10L, new BigDecimal("5.00")),
                new PonderacionDTO(11L, new BigDecimal("3.00"))
        ));

        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Preg actualizada")).thenReturn(false);
        when(preguntaDAO.existePorFactorYEnunciado(2L, "Nuevo enunciado")).thenReturn(false);
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> gestorPreguntas.actualizar(dto));
        assertEquals("La sumatoria de puntajes no es exactamente 10.", error.getMessage());
        verify(preguntaDAO, never()).guardar(any());
    }

    @Test
    void actualizar_ignoraElFactorRecibidoYValidaUnicidadEnElFactorOriginal() {
        PreguntaDTO dto = crearDtoValido();
        dto.setFactorId(999L);

        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Preg actualizada")).thenReturn(false);
        when(preguntaDAO.existePorFactorYEnunciado(2L, "Nuevo enunciado")).thenReturn(false);
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

        PreguntaDTO resultado = gestorPreguntas.actualizar(dto);

        assertEquals(2L, resultado.getFactorId());
        assertEquals(2L, preguntaBase.getFactor().getId());
        verify(factorDAO, never()).buscarPorId(any());
    }

    @Test
    void actualizar_conservarSuPropioNombreConOtrasMayusculas_noEsDuplicado() {
        PreguntaDTO dto = crearDtoValido();
        dto.setNombre("preg 1");

        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));
        when(preguntaDAO.existePorFactorYEnunciado(2L, "Nuevo enunciado")).thenReturn(false);
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals("preg 1", gestorPreguntas.actualizar(dto).getNombre());
        verify(preguntaDAO, never()).existePorFactorYNombre(any(), any());
    }

    @Test
    void actualizar_conActivaFalse_inactivaLaPregunta() {
        PreguntaDTO dto = crearDtoValido();
        dto.setActiva(false);
        prepararActualizacionValida();

        PreguntaDTO resultado = gestorPreguntas.actualizar(dto);

        assertFalse(preguntaBase.getActiva());
        assertFalse(resultado.getActiva());
    }

    @Test
    void actualizar_sinActiva_conservaElEstadoActual() {
        preguntaBase.setActiva(false);
        PreguntaDTO dto = crearDtoValido();
        dto.setActiva(null);
        prepararActualizacionValida();

        gestorPreguntas.actualizar(dto);

        assertFalse(preguntaBase.getActiva());
    }

    @Test
    void darDeAlta_conActivaFalse_creaLaPreguntaInactiva() {
        PreguntaDTO dto = crearDtoAlta();
        dto.setActiva(false);

        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(preguntaBase.getFactor()));
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Nueva pregunta")).thenReturn(false);
        when(preguntaDAO.existePorFactorYEnunciado(2L, "¿Enunciado nuevo?")).thenReturn(false);
        when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

        PreguntaDTO resultado = gestorPreguntas.darDeAlta(dto);

        assertFalse(resultado.getActiva());
    }

    @Test
    void darDeAlta_datosValidos_recortaTextosYPersisteLasPonderacionesPorLaColeccion() {
        PreguntaDTO dto = crearDtoAlta();

        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(preguntaBase.getFactor()));
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Nueva pregunta")).thenReturn(false);
        when(preguntaDAO.existePorFactorYEnunciado(2L, "¿Enunciado nuevo?")).thenReturn(false);
        when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));

        PreguntaDTO resultado = gestorPreguntas.darDeAlta(dto);

        ArgumentCaptor<Pregunta> captor = ArgumentCaptor.forClass(Pregunta.class);
        verify(preguntaDAO).guardar(captor.capture());
        Pregunta guardada = captor.getValue();
        assertEquals("Nueva pregunta", guardada.getNombre());
        assertEquals("¿Enunciado nuevo?", guardada.getEnunciado());
        assertEquals(null, guardada.getDescripcion());
        assertTrue(guardada.getActiva());
        assertEquals(2, guardada.getPonderaciones().size());
        assertTrue(guardada.getPonderaciones().stream().allMatch(p -> p.getPregunta() == guardada));
        assertEquals(1L, resultado.getCompetenciaId());
        assertEquals(10L, resultado.getPonderaciones().get(0).getItemOpcionId());
    }

    @Test
    void darDeAlta_ponderacionesNoSumanDiez_lanzaIllegalArgumentYNoGuarda() {
        PreguntaDTO dto = crearDtoAlta();
        dto.setPonderaciones(List.of(
                new PonderacionDTO(10L, new BigDecimal("4.00")),
                new PonderacionDTO(11L, new BigDecimal("4.00"))
        ));

        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(preguntaBase.getFactor()));
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> gestorPreguntas.darDeAlta(dto));
        assertEquals("La sumatoria de puntajes no es exactamente 10.", error.getMessage());
        verify(preguntaDAO, never()).guardar(any());
    }

    @Test
    void darDeAlta_ponderacionNegativaOItemRepetidoOFaltante_lanzaIllegalArgument() {
        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(preguntaBase.getFactor()));
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));

        PreguntaDTO negativa = crearDtoAlta();
        negativa.setPonderaciones(List.of(
                new PonderacionDTO(10L, new BigDecimal("11.00")),
                new PonderacionDTO(11L, new BigDecimal("-1.00"))));
        assertThrows(IllegalArgumentException.class, () -> gestorPreguntas.darDeAlta(negativa));

        PreguntaDTO repetida = crearDtoAlta();
        repetida.setPonderaciones(List.of(
                new PonderacionDTO(10L, new BigDecimal("5.00")),
                new PonderacionDTO(10L, new BigDecimal("5.00"))));
        assertThrows(IllegalArgumentException.class, () -> gestorPreguntas.darDeAlta(repetida));

        PreguntaDTO faltante = crearDtoAlta();
        faltante.setPonderaciones(List.of(new PonderacionDTO(10L, new BigDecimal("10.00"))));
        assertThrows(IllegalArgumentException.class, () -> gestorPreguntas.darDeAlta(faltante));

        verify(preguntaDAO, never()).guardar(any());
    }

    @Test
    void darDeAlta_nombreDuplicadoEnFactor_lanzaRecursoDuplicado() {
        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(preguntaBase.getFactor()));
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Nueva pregunta")).thenReturn(true);

        assertThrows(RecursoDuplicadoException.class, () -> gestorPreguntas.darDeAlta(crearDtoAlta()));
        verify(preguntaDAO, never()).guardar(any());
    }

    @Test
    void darDeAlta_factorEliminadoUOpcionEliminada_lanzaRecursoActualmenteEliminado() {
        Factor eliminado = new Factor();
        eliminado.setId(2L);
        eliminado.setEliminado(true);
        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(eliminado));

        assertThrows(RecursoActualmenteEliminadoException.class, () -> gestorPreguntas.darDeAlta(crearDtoAlta()));

        when(factorDAO.buscarPorId(2L)).thenReturn(Optional.of(preguntaBase.getFactor()));
        opcionBase.setEliminada(true);
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));

        assertThrows(RecursoActualmenteEliminadoException.class, () -> gestorPreguntas.darDeAlta(crearDtoAlta()));
        verify(preguntaDAO, never()).guardar(any());
    }

    @Test
    void darDeAlta_sinFactor_lanzaIllegalArgument() {
        PreguntaDTO dto = crearDtoAlta();
        dto.setFactorId(null);

        assertThrows(IllegalArgumentException.class, () -> gestorPreguntas.darDeAlta(dto));
        verify(factorDAO, never()).buscarPorId(any());
    }

    @Test
    void eliminarLogicamente_consultorActivo_marcaBajaYRegistraAuditoria() {
        Consultor consultor = new Consultor();
        consultor.setId(5L);
        consultor.setActivo(true);

        when(consultorDAO.buscarPorId(5L)).thenReturn(Optional.of(consultor));
        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));

        gestorPreguntas.eliminarLogicamente(100L, 5L);

        verify(preguntaDAO).eliminarLogicamente(100L);

        ArgumentCaptor<RegistroAuditoria> captor = ArgumentCaptor.forClass(RegistroAuditoria.class);
        verify(auditoriaDAO).guardar(captor.capture());
        assertEquals("BAJA", captor.getValue().getAccion());
        assertEquals("PREGUNTA", captor.getValue().getEntidad());
        assertEquals(100L, captor.getValue().getEntidadId());
        assertEquals(consultor, captor.getValue().getConsultor());
    }

    @Test
    void eliminarLogicamente_consultorInvalido_lanzaCredencialesInvalidas() {
        when(consultorDAO.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(CredencialesInvalidasException.class, () -> gestorPreguntas.eliminarLogicamente(100L, 99L));
        verify(preguntaDAO, never()).eliminarLogicamente(any());
        verify(auditoriaDAO, never()).guardar(any());
    }

    private void prepararActualizacionValida() {
        when(preguntaDAO.buscarPorId(100L)).thenReturn(Optional.of(preguntaBase));
        when(preguntaDAO.existePorFactorYNombre(2L, "Preg actualizada")).thenReturn(false);
        when(preguntaDAO.existePorFactorYEnunciado(2L, "Nuevo enunciado")).thenReturn(false);
        when(opcionRespuestaDAO.buscarPorId(3L)).thenReturn(Optional.of(opcionBase));
        when(preguntaDAO.guardar(any(Pregunta.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private PreguntaDTO crearDtoValido() {
        return new PreguntaDTO(
                100L,
                1L,
                2L,
                3L,
                "  Preg actualizada ",
                "Nuevo enunciado",
                "Nueva desc",
                true,
                List.of(
                        new PonderacionDTO(10L, new BigDecimal("6.00")),
                        new PonderacionDTO(11L, new BigDecimal("4.00"))
                )
        );
    }

    private PreguntaDTO crearDtoAlta() {
        return new PreguntaDTO(
                null,
                null,
                2L,
                3L,
                "  Nueva pregunta  ",
                " ¿Enunciado nuevo? ",
                "   ",
                null,
                List.of(
                        new PonderacionDTO(10L, new BigDecimal("10.00")),
                        new PonderacionDTO(11L, new BigDecimal("0.00"))
                )
        );
    }
}
