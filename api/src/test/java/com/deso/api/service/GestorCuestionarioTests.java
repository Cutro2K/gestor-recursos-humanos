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
import com.deso.api.model.entity.Candidato;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.Evaluacion;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ItemOpcion;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.ModeloEvaluacion;
import com.deso.api.model.entity.ModeloFactor;
import com.deso.api.model.entity.ModeloPregunta;
import com.deso.api.model.entity.OpcionCuestionario;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaCuestionario;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.enums.EstadoCuestionario;
import com.deso.api.model.enums.TipoCompetencia;
import com.deso.api.model.enums.TipoDocumento;
import com.deso.api.service.puntaje.EstrategiaPuntaje;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestorCuestionarioTests {

    private static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 12, 12, 0, 0);

    @Mock
    private CuestionarioDAO cuestionarioDAO;
    @Mock
    private EstrategiaPuntaje estrategiaPuntaje;

    private PropiedadesCuestionario propiedades;
    private GestorCuestionario gestor;

    @BeforeEach
    void setUp() {
        propiedades = new PropiedadesCuestionario(
                "Instrucciones generales del cuestionario.",
                3,
                120, // minutosMaximosActivo
                60,  // minutosMaximosResolucion
                1    // preguntasPorBloque = 1 -> 2 preguntas generan 2 bloques
        );
        Clock relojFijo = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
        gestor = new GestorCuestionario(
                cuestionarioDAO,
                propiedades,
                estrategiaPuntaje,
                new Random(42L),
                relojFijo
        );
    }

    // -------------------------------------------------------------------------
    // obtenerActivo
    // -------------------------------------------------------------------------

    @Test
    void obtenerActivo_cuestionarioInexistente_lanzaRecursoNoEncontrado() {
        when(cuestionarioDAO.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> gestor.obtenerActivo(99L));
    }

    @Test
    void obtenerActivo_activoVigente_devuelveInstruccionesSinMensajeDeVencimiento() {
        Cuestionario cuestionario = crearCuestionarioConModelo(1L, EstadoCuestionario.ACTIVO, AHORA.minusMinutes(30), null);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        CuestionarioDTO dto = gestor.obtenerActivo(1L);

        assertEquals(1L, dto.id());
        assertEquals(EstadoCuestionario.ACTIVO, dto.estado());
        assertEquals("Desarrollador Java", dto.puesto());
        assertEquals("Instrucciones generales del cuestionario.", dto.instrucciones());
        assertNull(dto.bloqueActual());
        assertNull(dto.mensaje());
    }

    @Test
    void obtenerActivo_activoVencido_cambiaASinContestarYAvisa() {
        Cuestionario cuestionario = crearCuestionarioConModelo(1L, EstadoCuestionario.ACTIVO, AHORA.minusMinutes(121), null);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        CuestionarioDTO dto = gestor.obtenerActivo(1L);

        assertEquals(EstadoCuestionario.SIN_CONTESTAR, dto.estado());
        assertEquals(EstadoCuestionario.SIN_CONTESTAR, cuestionario.getEstado());
        assertNotNull(dto.mensaje());
        assertTrue(dto.mensaje().contains("Sin Contestar"));
    }

    @Test
    void obtenerActivo_enProcesoVencido_cambiaAIncompletoYAvisa() {
        Cuestionario cuestionario = crearCuestionarioConModelo(
                1L, EstadoCuestionario.EN_PROCESO, AHORA.minusMinutes(90), AHORA.minusMinutes(61));
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        CuestionarioDTO dto = gestor.obtenerActivo(1L);

        assertEquals(EstadoCuestionario.INCOMPLETO, dto.estado());
        assertEquals(EstadoCuestionario.INCOMPLETO, cuestionario.getEstado());
        assertNotNull(dto.mensaje());
        assertTrue(dto.mensaje().contains("Incompleto"));
    }

    @Test
    void obtenerActivo_yaCompleto_devuelveEstadoCompletoSinMensajeDeError() {
        Cuestionario cuestionario = crearCuestionarioConModelo(
                1L, EstadoCuestionario.COMPLETO, AHORA.minusMinutes(90), AHORA.minusMinutes(30));
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        CuestionarioDTO dto = gestor.obtenerActivo(1L);

        assertEquals(EstadoCuestionario.COMPLETO, dto.estado());
        assertNull(dto.mensaje());
    }

    @Test
    void obtenerActivo_yaIncompleto_informaQueNoPuedeCompletarse() {
        Cuestionario cuestionario = crearCuestionarioConModelo(
                1L, EstadoCuestionario.INCOMPLETO, AHORA.minusMinutes(90), AHORA.minusMinutes(70));
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        CuestionarioDTO dto = gestor.obtenerActivo(1L);

        assertEquals(EstadoCuestionario.INCOMPLETO, dto.estado());
        assertNotNull(dto.mensaje());
        assertTrue(dto.mensaje().contains("INCOMPLETO"));
    }

    // -------------------------------------------------------------------------
    // iniciarCuestionario
    // -------------------------------------------------------------------------

    @Test
    void iniciarCuestionario_activoVigente_armaBloquesYPasaAEnProceso() {
        Cuestionario cuestionario = crearCuestionarioConModelo(1L, EstadoCuestionario.ACTIVO, AHORA.minusMinutes(10), null);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));
        when(cuestionarioDAO.guardar(any(Cuestionario.class))).thenAnswer(inv -> inv.getArgument(0));

        CuestionarioDTO dto = gestor.iniciarCuestionario(1L);

        assertEquals(EstadoCuestionario.EN_PROCESO, dto.estado());
        assertEquals(AHORA, cuestionario.getFechaInicio());
        assertEquals(2, dto.totalBloques());
        assertEquals(1, dto.bloqueActual());
        assertNull(dto.mensaje());
        verify(cuestionarioDAO).guardar(cuestionario);
    }

    @Test
    void iniciarCuestionario_yaEnProceso_esIdempotenteYNoVuelveASortear() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        CuestionarioDTO dto = gestor.iniciarCuestionario(1L);

        assertEquals(EstadoCuestionario.EN_PROCESO, dto.estado());
        assertEquals(1, dto.bloqueActual());
        verify(cuestionarioDAO, never()).guardar(any());
    }

    @Test
    void iniciarCuestionario_vencidoOCerrado_lanzaReglaNegocio() {
        Cuestionario vencido = crearCuestionarioConModelo(1L, EstadoCuestionario.ACTIVO, AHORA.minusMinutes(130), null);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(vencido));

        assertThrows(ReglaNegocioException.class, () -> gestor.iniciarCuestionario(1L));
        assertEquals(EstadoCuestionario.SIN_CONTESTAR, vencido.getEstado());

        Cuestionario completo = crearCuestionarioConModelo(
                2L, EstadoCuestionario.COMPLETO, AHORA.minusMinutes(30), AHORA.minusMinutes(10));
        when(cuestionarioDAO.buscarPorId(2L)).thenReturn(Optional.of(completo));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () -> gestor.iniciarCuestionario(2L));
        assertTrue(ex.getMessage().contains("ya fue completado"));
    }

    // -------------------------------------------------------------------------
    // obtenerBloqueActual
    // -------------------------------------------------------------------------

    @Test
    void obtenerBloqueActual_sinHaberAceptadoInstrucciones_lanzaReglaNegocio() {
        Cuestionario activo = crearCuestionarioConModelo(1L, EstadoCuestionario.ACTIVO, AHORA.minusMinutes(5), null);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(activo));

        assertThrows(ReglaNegocioException.class, () -> gestor.obtenerBloqueActual(1L));
    }

    @Test
    void obtenerBloqueActual_enProceso_devuelveBloquePendienteConPreguntasYOpciones() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        BloqueCuestionarioDTO bloque = gestor.obtenerBloqueActual(1L);

        assertEquals(10L, bloque.id());
        assertEquals(1, bloque.numero());
        assertEquals(2, bloque.totalBloques());
        assertFalse(bloque.ultimo());
        assertEquals(1, bloque.preguntas().size());
        assertEquals(2, bloque.preguntas().getFirst().opciones().size());
    }

    // -------------------------------------------------------------------------
    // guardarBloque
    // -------------------------------------------------------------------------

    @Test
    void guardarBloque_bloqueNoEsElPendiente_lanzaReglaNegocio() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        BloqueRespondidoDTO intentoBloque2 = new BloqueRespondidoDTO(20L, List.of(new RespuestaDTO(200L, 2001L)));

        assertThrows(ReglaNegocioException.class, () -> gestor.guardarBloque(1L, intentoBloque2));
        verify(cuestionarioDAO, never()).guardar(any());
    }

    @Test
    void guardarBloque_faltanRespuestasOOpcionInvalida_lanzaReglaNegocioConDetalle() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        // Opción 9999L no pertenece a la pregunta 100L
        BloqueRespondidoDTO incompleto = new BloqueRespondidoDTO(10L, List.of(new RespuestaDTO(100L, 9999L)));

        ReglaNegocioException ex = assertThrows(
                ReglaNegocioException.class,
                () -> gestor.guardarBloque(1L, incompleto)
        );
        assertNotNull(ex.getErrores());
        assertTrue(ex.getErrores().containsKey("100"));
        verify(cuestionarioDAO, never()).guardar(any());
    }

    @Test
    void guardarBloque_primerBloque_guardaRespuestasYAvanzaAlSiguienteSinFinalizar() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));
        when(cuestionarioDAO.guardar(any(Cuestionario.class))).thenAnswer(inv -> inv.getArgument(0));

        BloqueRespondidoDTO respBloque1 = new BloqueRespondidoDTO(10L, List.of(new RespuestaDTO(100L, 1001L)));
        CuestionarioDTO dto = gestor.guardarBloque(1L, respBloque1);

        assertEquals(EstadoCuestionario.EN_PROCESO, dto.estado());
        assertEquals(2, dto.bloqueActual());
        assertNull(dto.mensaje());
        assertTrue(cuestionario.getBloques().get(0).estaCompleto());
        assertTrue(cuestionario.getBloques().get(0).getPreguntas().getFirst().getRespondida());
        verify(estrategiaPuntaje, never()).calcular(any());
        verify(cuestionarioDAO).guardar(cuestionario);
    }

    @Test
    void guardarBloque_ultimoBloque_calculaPuntajeYFinalizaCuestionario() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        // Marcamos el bloque 1 como ya completado para responder el bloque 2 (último)
        BloqueCuestionario bloque1 = cuestionario.getBloques().get(0);
        bloque1.setCompletado(true);
        bloque1.setFechaCompletado(AHORA.minusMinutes(2));

        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));
        when(cuestionarioDAO.guardar(any(Cuestionario.class))).thenAnswer(inv -> inv.getArgument(0));

        BloqueRespondidoDTO respBloque2 = new BloqueRespondidoDTO(20L, List.of(new RespuestaDTO(200L, 2001L)));
        CuestionarioDTO dto = gestor.guardarBloque(1L, respBloque2);

        assertEquals(EstadoCuestionario.COMPLETO, dto.estado());
        assertNull(dto.bloqueActual());
        assertEquals(GestorCuestionario.MENSAJE_COMPLETADO, dto.mensaje());
        assertEquals(AHORA, cuestionario.getFechaFin());
        verify(estrategiaPuntaje).calcular(cuestionario);
        verify(cuestionarioDAO).guardar(cuestionario);
    }

    // -------------------------------------------------------------------------
    // finalizarCuestionario
    // -------------------------------------------------------------------------

    @Test
    void finalizarCuestionario_yaCompleto_esIdempotente() {
        Cuestionario cuestionario = crearCuestionarioConModelo(
                1L, EstadoCuestionario.COMPLETO, AHORA.minusMinutes(40), AHORA.minusMinutes(20));
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        CuestionarioDTO dto = gestor.finalizarCuestionario(1L);

        assertEquals(EstadoCuestionario.COMPLETO, dto.estado());
        assertEquals(GestorCuestionario.MENSAJE_COMPLETADO, dto.mensaje());
        verify(estrategiaPuntaje, never()).calcular(any());
        verify(cuestionarioDAO, never()).guardar(any());
    }

    @Test
    void finalizarCuestionario_conBloquesPendientes_lanzaReglaNegocio() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));

        assertThrows(ReglaNegocioException.class, () -> gestor.finalizarCuestionario(1L));
        verify(estrategiaPuntaje, never()).calcular(any());
    }

    @Test
    void finalizarCuestionario_todosLosBloquesCompletos_calculaPuntajeYCompleta() {
        Cuestionario cuestionario = crearCuestionarioConBloquesListos(1L);
        cuestionario.getBloques().forEach(b -> {
            b.setCompletado(true);
            b.setFechaCompletado(AHORA.minusMinutes(1));
        });
        when(cuestionarioDAO.buscarPorId(1L)).thenReturn(Optional.of(cuestionario));
        when(cuestionarioDAO.guardar(any(Cuestionario.class))).thenAnswer(inv -> inv.getArgument(0));

        CuestionarioDTO dto = gestor.finalizarCuestionario(1L);

        assertEquals(EstadoCuestionario.COMPLETO, dto.estado());
        assertEquals(GestorCuestionario.MENSAJE_COMPLETADO, dto.mensaje());
        assertEquals(AHORA, cuestionario.getFechaFin());
        verify(estrategiaPuntaje).calcular(cuestionario);
        verify(cuestionarioDAO).guardar(cuestionario);
    }

    // -------------------------------------------------------------------------
    // Helpers de construcción de fixtures
    // -------------------------------------------------------------------------

    private Cuestionario crearCuestionarioConModelo(
            Long id, EstadoCuestionario estado, LocalDateTime fechaGeneracion, LocalDateTime fechaInicio) {
        Puesto puesto = new Puesto(1L, "P-01", "Desarrollador Java", "Desc", "Acme", false);
        Candidato candidato = new Candidato(
                1L, 100L, "Pérez", "Juan", TipoDocumento.DNI, "30111222",
                LocalDate.of(1995, 1, 1), "M", "Argentina", "juan@test.com", "Universitario", false
        );

        Evaluacion evaluacion = new Evaluacion();
        evaluacion.setId(50L);
        evaluacion.setPuesto(puesto);
        evaluacion.setFechaCreacion(fechaGeneracion);
        evaluacion.setVersionModelo("v1");

        Competencia comp = new Competencia(1L, "C-01", "Java", "Desc", TipoCompetencia.TECNICA, false);
        Factor factor = new Factor(1L, comp, "F-01", "POO", 1, "Desc", false);
        OpcionRespuesta opcion = new OpcionRespuesta(1L, "Escala", "Desc", false, new ArrayList<>());
        ItemOpcion item1 = new ItemOpcion(1L, opcion, 1, "Siempre");
        ItemOpcion item2 = new ItemOpcion(2L, opcion, 2, "Nunca");
        opcion.getItems().addAll(List.of(item1, item2));

        Pregunta p1 = new Pregunta(1L, factor, opcion, "P1", "¿Aplica SOLID?", "Desc", true, false);
        Pregunta p2 = new Pregunta(2L, factor, opcion, "P2", "¿Usa tests unitarios?", "Desc", true, false);

        ModeloEvaluacion modelo = new ModeloEvaluacion(evaluacion, fechaGeneracion, "v1");
        ModeloCompetencia mc = modelo.agregarCompetencia(comp, new BigDecimal("7.00"));
        ModeloFactor mf = mc.agregarFactor(factor);
        ModeloPregunta mp1 = mf.agregarPregunta(p1);
        mp1.agregarOpcion(item1, BigDecimal.TEN);
        mp1.agregarOpcion(item2, BigDecimal.ZERO);
        ModeloPregunta mp2 = mf.agregarPregunta(p2);
        mp2.agregarOpcion(item1, BigDecimal.TEN);
        mp2.agregarOpcion(item2, BigDecimal.ZERO);
        evaluacion.setModelo(modelo);

        Cuestionario cuestionario = new Cuestionario(evaluacion, candidato, "ABCD2345", propiedades);
        cuestionario.setId(id);
        cuestionario.setEstado(estado);
        cuestionario.setFechaGeneracion(fechaGeneracion);
        cuestionario.setFechaCambioEstado(fechaGeneracion);
        cuestionario.setFechaInicio(fechaInicio);
        cuestionario.setCantidadAccesos(1);
        return cuestionario;
    }

    private Cuestionario crearCuestionarioConBloquesListos(Long id) {
        Cuestionario cuestionario = crearCuestionarioConModelo(
                id, EstadoCuestionario.EN_PROCESO, AHORA.minusMinutes(20), AHORA.minusMinutes(10));

        ModeloPregunta mp1 = cuestionario.getEvaluacion().getModelo()
                .getCompetencias().getFirst().getFactores().getFirst().getPreguntas().get(0);
        ModeloPregunta mp2 = cuestionario.getEvaluacion().getModelo()
                .getCompetencias().getFirst().getFactores().getFirst().getPreguntas().get(1);

        BloqueCuestionario bloque1 = new BloqueCuestionario();
        bloque1.setId(10L);
        bloque1.setCuestionario(cuestionario);
        bloque1.setNumero(1);
        bloque1.setCompletado(false);

        PreguntaCuestionario pc1 = crearPreguntaCuestionario(100L, bloque1, mp1, 1, 1001L, 1002L);
        bloque1.getPreguntas().add(pc1);

        BloqueCuestionario bloque2 = new BloqueCuestionario();
        bloque2.setId(20L);
        bloque2.setCuestionario(cuestionario);
        bloque2.setNumero(2);
        bloque2.setCompletado(false);

        PreguntaCuestionario pc2 = crearPreguntaCuestionario(200L, bloque2, mp2, 2, 2001L, 2002L);
        bloque2.getPreguntas().add(pc2);

        cuestionario.getBloques().addAll(List.of(bloque1, bloque2));
        return cuestionario;
    }

    private static PreguntaCuestionario crearPreguntaCuestionario(
            Long id, BloqueCuestionario bloque, ModeloPregunta mp, int orden, Long op1Id, Long op2Id) {
        PreguntaCuestionario pc = new PreguntaCuestionario();
        pc.setId(id);
        pc.setBloqueCuestionario(bloque);
        pc.setModeloPregunta(mp);
        pc.setOrden(orden);
        pc.setEnunciadoSnapshot(mp.getEnunciadoSnapshot());
        pc.setRespondida(false);

        OpcionCuestionario oc1 = new OpcionCuestionario(
                op1Id, pc, mp.getOpciones().get(0), 1, "Siempre", BigDecimal.TEN);
        OpcionCuestionario oc2 = new OpcionCuestionario(
                op2Id, pc, mp.getOpciones().get(1), 2, "Nunca", BigDecimal.ZERO);
        pc.getOpciones().addAll(List.of(oc1, oc2));
        return pc;
    }
}