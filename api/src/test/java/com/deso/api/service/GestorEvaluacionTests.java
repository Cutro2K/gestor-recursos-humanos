package com.deso.api.service;

import com.deso.api.config.PropiedadesCuestionario;
import com.deso.api.dao.CandidatoDAO;
import com.deso.api.dao.ConsultorDAO;
import com.deso.api.dao.CuestionarioDAO;
import com.deso.api.dao.EvaluacionDAO;
import com.deso.api.dao.PreguntaDAO;
import com.deso.api.dao.PuestoDAO;
import com.deso.api.dao.PuestoDAO.CompetenciaPonderada;
import com.deso.api.dto.ArchivoDTO;
import com.deso.api.dto.ClaveIngresoDTO;
import com.deso.api.dto.CompetenciaPuestoDTO;
import com.deso.api.dto.CredencialCuestionarioDTO;
import com.deso.api.dto.EvaluacionDTO;
import com.deso.api.dto.EvaluacionResultadoDTO;
import com.deso.api.dto.PuestoDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.exception.EvaluacionNoPermitidaException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.exception.ReglaNegocioException;
import com.deso.api.model.entity.Candidato;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Consultor;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.Evaluacion;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ItemOpcion;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import com.deso.api.model.entity.PreguntaItemOpcionId;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.enums.EstadoCuestionario;
import com.deso.api.model.enums.TipoCompetencia;
import com.deso.api.model.enums.TipoDocumento;
import com.deso.api.service.planilla.ExportadorPlanilla;
import com.deso.api.service.planilla.Planilla;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestorEvaluacionTests {

    @Mock
    private EvaluacionDAO evaluacionDAO;
    @Mock
    private PuestoDAO puestoDAO;
    @Mock
    private CandidatoDAO candidatoDAO;
    @Mock
    private CuestionarioDAO cuestionarioDAO;
    @Mock
    private PreguntaDAO preguntaDAO;
    @Mock
    private ConsultorDAO consultorDAO;
    @Mock
    private ExportadorPlanilla exportadorPlanilla;

    private PropiedadesCuestionario propiedades;
    private GestorEvaluacion gestor;

    @BeforeEach
    void setUp() {
        propiedades = new PropiedadesCuestionario(
                "Lea atentamente cada pregunta antes de responder.",
                3,
                1440,
                60,
                5
        );
        gestor = new GestorEvaluacion(
                evaluacionDAO,
                puestoDAO,
                candidatoDAO,
                cuestionarioDAO,
                preguntaDAO,
                consultorDAO,
                propiedades,
                exportadorPlanilla
        );
    }

    // -------------------------------------------------------------------------
    // listarPuestosActivos
    // -------------------------------------------------------------------------

    @Test
    void listarPuestosActivos_devuelvePuestosMapeados() {
        Puesto p1 = crearPuesto(1L, "P-01", "Desarrollador Java", "Acme SA");
        Puesto p2 = crearPuesto(2L, "P-02", "Analista QA", "Beta SRL");
        when(puestoDAO.listarActivos()).thenReturn(List.of(p1, p2));

        List<PuestoDTO> resultado = gestor.listarPuestosActivos();

        assertEquals(2, resultado.size());
        assertEquals(new PuestoDTO(1L, "P-01", "Desarrollador Java", "Acme SA"), resultado.get(0));
        assertEquals(new PuestoDTO(2L, "P-02", "Analista QA", "Beta SRL"), resultado.get(1));
    }

    // -------------------------------------------------------------------------
    // consultarCompetenciasPuesto
    // -------------------------------------------------------------------------

    @Test
    void consultarCompetenciasPuesto_puestoInexistente_lanzaRecursoNoEncontrado() {
        when(puestoDAO.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> gestor.consultarCompetenciasPuesto(99L));
    }

    @Test
    void consultarCompetenciasPuesto_sinCompetencias_devuelveListaVacia() {
        Puesto puesto = crearPuesto(1L, "P-01", "Desarrollador", "Acme");
        when(puestoDAO.buscarPorId(1L)).thenReturn(Optional.of(puesto));
        when(puestoDAO.listarCompetenciasRequeridas(1L)).thenReturn(List.of());

        List<CompetenciaPuestoDTO> resultado = gestor.consultarCompetenciasPuesto(1L);

        assertTrue(resultado.isEmpty());
        verify(preguntaDAO, never()).buscarActivasPorCompetencias(anyCollection());
    }

    @Test
    void consultarCompetenciasPuesto_distingueEvaluablesYNoEvaluables() {
        Puesto puesto = crearPuesto(1L, "P-01", "Desarrollador", "Acme");
        Competencia compEvaluable = crearCompetencia(10L, "C-10", "Java", TipoCompetencia.TECNICA);
        Competencia compInsuficiente = crearCompetencia(20L, "C-20", "Liderazgo", TipoCompetencia.ACTITUDINAL);

        when(puestoDAO.buscarPorId(1L)).thenReturn(Optional.of(puesto));
        when(puestoDAO.listarCompetenciasRequeridas(1L)).thenReturn(List.of(
                new CompetenciaPonderada(compEvaluable, new BigDecimal("7.50")),
                new CompetenciaPonderada(compInsuficiente, new BigDecimal("6.00"))
        ));

        OpcionRespuesta opcion = crearOpcionConDosItems(100L);
        Factor factorOk = crearFactor(100L, compEvaluable, "F-1", "POO", 1);
        Pregunta preg1 = crearPregunta(1001L, factorOk, opcion, "P1");
        Pregunta preg2 = crearPregunta(1002L, factorOk, opcion, "P2");

        // Competencia no evaluable: 1 pregunta válida + 1 pregunta sin ponderación completa
        Factor factorIncompleto = crearFactor(200L, compInsuficiente, "F-2", "Comunicación", 1);
        Pregunta preg3 = crearPregunta(2001L, factorIncompleto, opcion, "P3");
        Pregunta preg4SinPonderar = crearPregunta(2002L, factorIncompleto, opcion, "P4");

        when(preguntaDAO.buscarActivasPorCompetencias(List.of(10L, 20L)))
                .thenReturn(List.of(preg1, preg2, preg3, preg4SinPonderar));

        List<PreguntaItemOpcion> ponderaciones = new ArrayList<>();
        ponderaciones.addAll(ponderarPregunta(preg1, opcion));
        ponderaciones.addAll(ponderarPregunta(preg2, opcion));
        ponderaciones.addAll(ponderarPregunta(preg3, opcion));
        // preg4SinPonderar no tiene ponderaciones asignadas -> debe descartarse
        when(preguntaDAO.buscarPonderaciones(List.of(1001L, 1002L, 2001L, 2002L)))
                .thenReturn(ponderaciones);

        List<CompetenciaPuestoDTO> resultado = gestor.consultarCompetenciasPuesto(1L);

        assertEquals(2, resultado.size());
        assertEquals(new CompetenciaPuestoDTO(10L, "C-10", "Java", new BigDecimal("7.50"), true), resultado.get(0));
        assertEquals(new CompetenciaPuestoDTO(20L, "C-20", "Liderazgo", new BigDecimal("6.00"), false), resultado.get(1));
    }

    // -------------------------------------------------------------------------
    // verificarCandidatos
    // -------------------------------------------------------------------------

    @Test
    void verificarCandidatos_sinCuestionariosAbiertos_noLanzaExcepcion() {
        when(cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(anyCollection())).thenReturn(List.of());

        gestor.verificarCandidatos(List.of(1L, 2L));

        verify(cuestionarioDAO).buscarActivosOEnProcesoPorCandidatos(anyCollection());
    }

    @Test
    void verificarCandidatos_unCandidatoConCuestionarioAbierto_lanzaEvaluacionNoPermitidaSingular() {
        Candidato c1 = crearCandidato(1L, 100L, "Pérez", "Juan", "30111222");
        Cuestionario q1 = new Cuestionario();
        q1.setCandidato(c1);
        q1.setEstado(EstadoCuestionario.ACTIVO);

        when(cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(anyCollection())).thenReturn(List.of(q1));

        EvaluacionNoPermitidaException ex = assertThrows(
                EvaluacionNoPermitidaException.class,
                () -> gestor.verificarCandidatos(List.of(1L, 2L))
        );
        assertTrue(ex.getMessage().contains("El candidato Pérez, Juan posee un cuestionario activo o en proceso"));
    }

    @Test
    void verificarCandidatos_variosCandidatosConCuestionarioAbierto_lanzaEvaluacionNoPermitidaPlural() {
        Candidato c1 = crearCandidato(1L, 100L, "Gómez", "Ana", "30111222");
        Candidato c2 = crearCandidato(2L, 101L, "López", "Luis", "31222333");
        Cuestionario q1 = new Cuestionario();
        q1.setCandidato(c1);
        q1.setEstado(EstadoCuestionario.ACTIVO);
        Cuestionario q2 = new Cuestionario();
        q2.setCandidato(c2);
        q2.setEstado(EstadoCuestionario.EN_PROCESO);

        when(cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(anyCollection())).thenReturn(List.of(q1, q2));

        EvaluacionNoPermitidaException ex = assertThrows(
                EvaluacionNoPermitidaException.class,
                () -> gestor.verificarCandidatos(List.of(1L, 2L))
        );
        assertTrue(ex.getMessage().contains("Gómez, Ana; López, Luis"));
    }

    // -------------------------------------------------------------------------
    // evaluarCandidatos
    // -------------------------------------------------------------------------

    @Test
    void evaluarCandidatos_consultorInexistenteOInactivo_lanzaCredencialesInvalidas() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.empty());
        EvaluacionDTO dto = evaluacion(10L, 1L);

        assertThrows(CredencialesInvalidasException.class, () -> gestor.evaluarCandidatos(dto, 1L));

        Consultor inactivo = new Consultor(2L, "JDOE", "John", "Doe", "jdoe@test.com", false, LocalDateTime.now());
        when(consultorDAO.buscarPorId(2L)).thenReturn(Optional.of(inactivo));

        assertThrows(CredencialesInvalidasException.class, () -> gestor.evaluarCandidatos(dto, 2L));
    }

    @Test
    void evaluarCandidatos_puestoNoEncontrado_lanzaRecursoNoEncontrado() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(crearConsultorActivo(1L)));
        when(puestoDAO.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(
                RecursoNoEncontradoException.class,
                () -> gestor.evaluarCandidatos(evaluacion(99L, 1L), 1L)
        );
    }

    @Test
    void evaluarCandidatos_candidatosFaltantesOEliminados_lanzaRecursoNoEncontrado() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(crearConsultorActivo(1L)));
        when(puestoDAO.buscarPorId(10L)).thenReturn(Optional.of(crearPuesto(10L, "P-10", "Dev", "Acme")));

        Candidato c1 = crearCandidato(1L, 100L, "Pérez", "Ana", "30111222");
        when(candidatoDAO.bloquearActivosPorIds(anyCollection())).thenReturn(List.of(c1));

        RecursoNoEncontradoException ex = assertThrows(
                RecursoNoEncontradoException.class,
                () -> gestor.evaluarCandidatos(evaluacion(10L, 1L, 2L), 1L)
        );
        assertTrue(ex.getMessage().contains("2"));
    }

    @Test
    void evaluarCandidatos_candidatoConCuestionarioActivo_lanzaEvaluacionNoPermitida() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(crearConsultorActivo(1L)));
        when(puestoDAO.buscarPorId(10L)).thenReturn(Optional.of(crearPuesto(10L, "P-10", "Dev", "Acme")));

        Candidato c1 = crearCandidato(1L, 100L, "Pérez", "Ana", "30111222");
        when(candidatoDAO.bloquearActivosPorIds(anyCollection())).thenReturn(List.of(c1));

        Cuestionario abierto = new Cuestionario();
        abierto.setCandidato(c1);
        abierto.setEstado(EstadoCuestionario.EN_PROCESO);
        when(cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(anyCollection())).thenReturn(List.of(abierto));

        assertThrows(
                EvaluacionNoPermitidaException.class,
                () -> gestor.evaluarCandidatos(evaluacion(10L, 1L), 1L)
        );
    }

    @Test
    void evaluarCandidatos_puestoSinCompetencias_lanzaEvaluacionNoPermitida() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(crearConsultorActivo(1L)));
        when(puestoDAO.buscarPorId(10L)).thenReturn(Optional.of(crearPuesto(10L, "P-10", "Dev", "Acme")));

        Candidato c1 = crearCandidato(1L, 100L, "Pérez", "Ana", "30111222");
        when(candidatoDAO.bloquearActivosPorIds(anyCollection())).thenReturn(List.of(c1));
        when(cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(anyCollection())).thenReturn(List.of());
        when(puestoDAO.listarCompetenciasRequeridas(10L)).thenReturn(List.of());

        EvaluacionNoPermitidaException ex = assertThrows(
                EvaluacionNoPermitidaException.class,
                () -> gestor.evaluarCandidatos(evaluacion(10L, 1L), 1L)
        );
        assertTrue(ex.getMessage().contains("no tiene competencias asociadas"));
    }

    @Test
    void evaluarCandidatos_competenciaNoEvaluable_lanzaEvaluacionNoPermitida() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(crearConsultorActivo(1L)));
        when(puestoDAO.buscarPorId(10L)).thenReturn(Optional.of(crearPuesto(10L, "P-10", "Dev", "Acme")));

        Candidato c1 = crearCandidato(1L, 100L, "Pérez", "Ana", "30111222");
        when(candidatoDAO.bloquearActivosPorIds(anyCollection())).thenReturn(List.of(c1));
        when(cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(anyCollection())).thenReturn(List.of());

        Competencia comp = crearCompetencia(5L, "C-05", "Arquitectura", TipoCompetencia.TECNICA);
        when(puestoDAO.listarCompetenciasRequeridas(10L))
                .thenReturn(List.of(new CompetenciaPonderada(comp, new BigDecimal("8.00"))));
        when(preguntaDAO.buscarActivasPorCompetencias(List.of(5L))).thenReturn(List.of());
        when(preguntaDAO.buscarPonderaciones(List.of())).thenReturn(List.of());

        EvaluacionNoPermitidaException ex = assertThrows(
                EvaluacionNoPermitidaException.class,
                () -> gestor.evaluarCandidatos(evaluacion(10L, 1L), 1L)
        );
        assertTrue(ex.getMessage().contains("Arquitectura"));
    }

    @Test
    void evaluarCandidatos_casoFeliz_congelaModeloGeneraClavesUnicasYDevuelveResultado() {
        Consultor consultor = crearConsultorActivo(1L);
        Puesto puesto = crearPuesto(10L, "P-10", "Analista Técnico Senior", "TechCorp");
        Candidato c2 = crearCandidato(2L, 200L, "Sosa", "Carlos", "31222333");
        Candidato c1 = crearCandidato(1L, 100L, "Álvarez", "Beatriz", "30111222");

        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(consultor));
        when(puestoDAO.buscarPorId(10L)).thenReturn(Optional.of(puesto));
        when(candidatoDAO.bloquearActivosPorIds(anyCollection())).thenReturn(List.of(c2, c1));
        when(cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(anyCollection())).thenReturn(List.of());

        Competencia comp = crearCompetencia(5L, "C-05", "Desarrollo Backend", TipoCompetencia.TECNICA);
        when(puestoDAO.listarCompetenciasRequeridas(10L))
                .thenReturn(List.of(new CompetenciaPonderada(comp, new BigDecimal("7.00"))));

        OpcionRespuesta opcion = crearOpcionConDosItems(50L);
        Factor factor = crearFactor(500L, comp, "F-01", "Spring Boot", 1);
        Pregunta p1 = crearPregunta(1001L, factor, opcion, "Preg 1");
        Pregunta p2 = crearPregunta(1002L, factor, opcion, "Preg 2");
        when(preguntaDAO.buscarActivasPorCompetencias(List.of(5L))).thenReturn(List.of(p1, p2));

        List<PreguntaItemOpcion> ponderaciones = new ArrayList<>();
        ponderaciones.addAll(ponderarPregunta(p1, opcion));
        ponderaciones.addAll(ponderarPregunta(p2, opcion));
        when(preguntaDAO.buscarPonderaciones(List.of(1001L, 1002L))).thenReturn(ponderaciones);

        when(cuestionarioDAO.buscarPorClave(anyString())).thenReturn(Optional.empty());

        when(evaluacionDAO.guardar(any(Evaluacion.class))).thenAnswer(inv -> {
            Evaluacion ev = inv.getArgument(0);
            ev.setId(77L);
            return ev;
        });

        EvaluacionResultadoDTO resultado = gestor.evaluarCandidatos(evaluacion(10L, 2L, 1L), 1L);

        assertEquals(77L, resultado.evaluacionId());
        assertEquals(10L, resultado.puestoId());
        assertEquals("Analista Técnico Senior", resultado.puestoNombre());
        assertEquals("TechCorp", resultado.empresa());
        assertTrue(resultado.nombreArchivoExcel().endsWith("-AnalistaTecnicoSenior.xls"));
        assertEquals(2, resultado.credenciales().size());

        // Ordenadas alfabéticamente por apellido: Álvarez antes que Sosa
        CredencialCuestionarioDTO cred1 = resultado.credenciales().get(0);
        CredencialCuestionarioDTO cred2 = resultado.credenciales().get(1);
        assertEquals("Álvarez", cred1.apellido());
        assertEquals("Sosa", cred2.apellido());
        // Se guardan las claves que el actor vio en el paso 11, sin generar otras.
        assertEquals(claveDe(1L), cred1.claveIngreso());
        assertEquals(claveDe(2L), cred2.claveIngreso());

        ArgumentCaptor<Evaluacion> evalCaptor = ArgumentCaptor.forClass(Evaluacion.class);
        verify(evaluacionDAO).guardar(evalCaptor.capture());
        Evaluacion guardada = evalCaptor.getValue();
        assertNotNull(guardada.getModelo());
        assertEquals(1, guardada.getModelo().getCompetencias().size());
        assertEquals(1, guardada.getModelo().getCompetencias().getFirst().getFactores().size());
        assertEquals(2, guardada.getModelo().getCompetencias().getFirst().getFactores().getFirst().getPreguntas().size());
        assertEquals(2, guardada.getCuestionarios().size());
        assertTrue(guardada.getCuestionarios().stream().allMatch(c -> c.getEstado() == EstadoCuestionario.ACTIVO));
    }

    // -------------------------------------------------------------------------
    // generarClaves (paso 11) y validación de las claves al finalizar
    // -------------------------------------------------------------------------

    @Test
    void generarClaves_unaClaveValidaYDistintaPorCandidatoSinRepetirCandidatos() {
        when(cuestionarioDAO.buscarPorClave(anyString())).thenReturn(Optional.empty());

        List<ClaveIngresoDTO> claves = gestor.generarClaves(List.of(3L, 1L, 3L));

        assertEquals(List.of(3L, 1L), claves.stream().map(ClaveIngresoDTO::candidatoId).toList());
        assertTrue(claves.stream().allMatch(c -> GestorEvaluacion.esClaveValida(c.claveIngreso())));
        assertNotEquals(claves.get(0).claveIngreso(), claves.get(1).claveIngreso());
        verify(evaluacionDAO, never()).guardar(any());
    }

    @Test
    void generarClaves_claveYaUsada_reintentaConOtra() {
        when(cuestionarioDAO.buscarPorClave(anyString()))
                .thenReturn(Optional.of(new Cuestionario()))
                .thenReturn(Optional.empty());

        List<ClaveIngresoDTO> claves = gestor.generarClaves(List.of(1L));

        assertEquals(1, claves.size());
        verify(cuestionarioDAO, org.mockito.Mockito.times(2)).buscarPorClave(anyString());
    }

    @Test
    void esClaveValida_exigeOchoCaracteresDelAlfabetoConLetrasYDigitos() {
        assertTrue(GestorEvaluacion.esClaveValida("AB23CD45"));
        assertFalse(GestorEvaluacion.esClaveValida("ABCDEFGH"));
        assertFalse(GestorEvaluacion.esClaveValida("23456789"));
        assertFalse(GestorEvaluacion.esClaveValida("AB23CD4"));
        assertFalse(GestorEvaluacion.esClaveValida("AB23CD4O"));
        assertFalse(GestorEvaluacion.esClaveValida(null));
    }

    @Test
    void evaluarCandidatos_clavesInvalidasRepetidasODuplicadas_lanzaReglaNegocio() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(crearConsultorActivo(1L)));
        when(puestoDAO.buscarPorId(10L)).thenReturn(Optional.of(crearPuesto(10L, "P-10", "Analista", "Acme")));

        EvaluacionDTO invalida = new EvaluacionDTO(10L, List.of(new ClaveIngresoDTO(1L, "ABCDEFGH")));
        EvaluacionDTO repetida = new EvaluacionDTO(10L, List.of(
                new ClaveIngresoDTO(1L, "AB23CD45"), new ClaveIngresoDTO(2L, "AB23CD45")));
        EvaluacionDTO candidatoDuplicado = new EvaluacionDTO(10L, List.of(
                new ClaveIngresoDTO(1L, "AB23CD45"), new ClaveIngresoDTO(1L, "XY67ZW89")));

        assertThrows(ReglaNegocioException.class, () -> gestor.evaluarCandidatos(invalida, 1L));
        assertThrows(ReglaNegocioException.class, () -> gestor.evaluarCandidatos(repetida, 1L));
        assertThrows(ReglaNegocioException.class, () -> gestor.evaluarCandidatos(candidatoDuplicado, 1L));
        verify(evaluacionDAO, never()).guardar(any());
    }

    @Test
    void evaluarCandidatos_claveYaEnUso_lanzaEvaluacionNoPermitida() {
        when(consultorDAO.buscarPorId(1L)).thenReturn(Optional.of(crearConsultorActivo(1L)));
        when(puestoDAO.buscarPorId(10L)).thenReturn(Optional.of(crearPuesto(10L, "P-10", "Analista", "Acme")));
        when(cuestionarioDAO.buscarPorClave(claveDe(1L))).thenReturn(Optional.of(new Cuestionario()));

        assertThrows(EvaluacionNoPermitidaException.class, () -> gestor.evaluarCandidatos(evaluacion(10L, 1L), 1L));
        verify(evaluacionDAO, never()).guardar(any());
    }

    /** Body del paso 12: cada candidato con una clave válida y distinta, como las del paso 11. */
    private static EvaluacionDTO evaluacion(Long puestoId, Long... candidatoIds) {
        return new EvaluacionDTO(puestoId, java.util.Arrays.stream(candidatoIds)
                .map(id -> new ClaveIngresoDTO(id, claveDe(id)))
                .toList());
    }

    private static String claveDe(Long candidatoId) {
        return String.format("CLAVE%03d", candidatoId).replace('0', '2').replace('1', '3');
    }

    // -------------------------------------------------------------------------
    // exportarClavesExcel & utilidades
    // -------------------------------------------------------------------------

    @Test
    void exportarClavesExcel_evaluacionInexistente_lanzaRecursoNoEncontrado() {
        when(evaluacionDAO.buscarConCuestionarios(404L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> gestor.exportarClavesExcel(404L));
    }

    @Test
    void exportarClavesExcel_casoFeliz_devuelveArchivoConContenido() {
        Puesto puesto = crearPuesto(10L, "P-10", "Desarrollador", "Acme");
        Candidato candidato = crearCandidato(1L, 100L, "Pérez", "Ana", "30111222");

        Evaluacion evaluacion = new Evaluacion();
        evaluacion.setId(55L);
        evaluacion.setPuesto(puesto);
        evaluacion.setFechaCreacion(LocalDateTime.of(2026, 12, 12, 10, 30));
        evaluacion.setNombreArchivoExcel("2026-12-12-10-30-Desarrollador.xls");

        Cuestionario cuestionario = new Cuestionario(evaluacion, candidato, "ABCD2345", propiedades);
        evaluacion.getCuestionarios().add(cuestionario);

        byte[] contenidoEsperado = new byte[]{10, 20, 30};
        when(evaluacionDAO.buscarConCuestionarios(55L)).thenReturn(Optional.of(evaluacion));
        when(exportadorPlanilla.tipoMime()).thenReturn("application/vnd.ms-excel");
        when(exportadorPlanilla.exportar(any(Planilla.class))).thenReturn(contenidoEsperado);

        ArchivoDTO archivo = gestor.exportarClavesExcel(55L);

        assertEquals("2026-12-12-10-30-Desarrollador.xls", archivo.nombre());
        assertEquals("application/vnd.ms-excel", archivo.tipoMime());
        assertArrayEquals(contenidoEsperado, archivo.contenido());
    }

    @Test
    void nombreArchivoExcel_sinCaracteresAlfanumericos_usaFallbackPuesto() {
        String nombre = GestorEvaluacion.nombreArchivoExcel(LocalDateTime.of(2026, 12, 12, 9, 15), "---");
        assertEquals("2026-12-12-09-15-Puesto.xls", nombre);
        assertFalse(GestorEvaluacion.nombreArchivoExcel(LocalDateTime.of(2026, 12, 12, 9, 15), "Diseño UI/UX")
                .contains("ñ"));
    }

    // -------------------------------------------------------------------------
    // Helpers de construcción de fixtures
    // -------------------------------------------------------------------------

    private static Consultor crearConsultorActivo(Long id) {
        return new Consultor(id, "ADMIN", "Admin", "Sistema", "admin@test.com", true, LocalDateTime.now());
    }

    private static Puesto crearPuesto(Long id, String codigo, String nombre, String empresa) {
        return new Puesto(id, codigo, nombre, "Descripción " + nombre, empresa, false);
    }

    private static Candidato crearCandidato(Long id, Long nro, String apellido, String nombre, String dni) {
        return new Candidato(
                id,
                nro,
                apellido,
                nombre,
                TipoDocumento.DNI,
                dni,
                LocalDate.of(1998, 5, 10),
                "M",
                "Argentina",
                nombre.toLowerCase() + "@test.com",
                "Universitario",
                false
        );
    }

    private static Competencia crearCompetencia(Long id, String codigo, String nombre, TipoCompetencia tipo) {
        return new Competencia(id, codigo, nombre, "Desc", tipo, false);
    }

    private static Factor crearFactor(Long id, Competencia comp, String codigo, String nombre, int orden) {
        return new Factor(id, comp, codigo, nombre, orden, "Desc", false);
    }

    private static OpcionRespuesta crearOpcionConDosItems(Long id) {
        OpcionRespuesta opcion = new OpcionRespuesta(id, "Escala", "Desc", false, new ArrayList<>());
        opcion.getItems().add(new ItemOpcion(id * 10 + 1, opcion, 1, "Siempre"));
        opcion.getItems().add(new ItemOpcion(id * 10 + 2, opcion, 2, "Nunca"));
        return opcion;
    }

    private static Pregunta crearPregunta(Long id, Factor factor, OpcionRespuesta opcion, String nombre) {
        return new Pregunta(id, factor, opcion, nombre, "Enunciado " + nombre, "Desc", true, false);
    }

    private static List<PreguntaItemOpcion> ponderarPregunta(Pregunta pregunta, OpcionRespuesta opcion) {
        ItemOpcion item1 = opcion.getItems().get(0);
        ItemOpcion item2 = opcion.getItems().get(1);
        return List.of(
                new PreguntaItemOpcion(new PreguntaItemOpcionId(pregunta.getId(), item1.getId()), pregunta, item1, BigDecimal.TEN),
                new PreguntaItemOpcion(new PreguntaItemOpcionId(pregunta.getId(), item2.getId()), pregunta, item2, BigDecimal.ZERO)
        );
    }
}