package com.deso.api.service;

import com.deso.api.dao.ConsultorDAO;
import com.deso.api.dao.EvaluacionDAO;
import com.deso.api.dao.ResultadoCompetenciaDAO;
import com.deso.api.dto.EvaluacionResumenDTO;
import com.deso.api.dto.LineaOrdenMeritoDTO;
import com.deso.api.dto.OrdenMeritoDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.model.entity.Candidato;
import com.deso.api.model.entity.Consultor;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.Evaluacion;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.entity.ResultadoCompetencia;
import com.deso.api.model.enums.EstadoCuestionario;
import com.deso.api.model.enums.TipoDocumento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestorReportesTests {

    private static final Long CONSULTOR_ID = 1L;

    @Mock
    private EvaluacionDAO evaluacionDAO;

    @Mock
    private ResultadoCompetenciaDAO resultadoCompetenciaDAO;

    @Mock
    private ConsultorDAO consultorDAO;

    @InjectMocks
    private GestorReportes gestorReportes;

    @BeforeEach
    void setUp() {
        Consultor consultor = new Consultor(
                CONSULTOR_ID, "ADMIN", "Carlos", "Gómez", "admin@test", true, LocalDateTime.now());
        lenient().when(consultorDAO.buscarPorId(CONSULTOR_ID)).thenReturn(Optional.of(consultor));
    }

    @Test
    void emitirOrdenMeritoClasificaYOrdenaCandidatosPorPuntajeYMinimos() {
        Puesto puesto = new Puesto();
        puesto.setId(1L);
        puesto.setCodigo("P-01");
        puesto.setNombre("Desarrollador Java");
        puesto.setEmpresa("Acme");

        Evaluacion evaluacion = new Evaluacion();
        evaluacion.setId(10L);
        evaluacion.setPuesto(puesto);
        evaluacion.setFechaCreacion(LocalDateTime.of(2026, 5, 1, 10, 0));

        ModeloCompetencia comp1 = new ModeloCompetencia();
        comp1.setId(101L);
        comp1.setCodigoSnapshot("COMP-01");
        comp1.setNombreSnapshot("Java");
        comp1.setPonderacionMinimaSnapshot(new BigDecimal("7.00"));

        ModeloCompetencia comp2 = new ModeloCompetencia();
        comp2.setId(102L);
        comp2.setCodigoSnapshot("COMP-02");
        comp2.setNombreSnapshot("Comunicación");
        comp2.setPonderacionMinimaSnapshot(new BigDecimal("6.00"));

        Candidato ana = candidato(1L, "Alvarez", "Ana", "30111111");
        Candidato bruno = candidato(2L, "Benítez", "Bruno", "30222222");
        Candidato carla = candidato(3L, "Castro", "Carla", "30333333");
        Candidato diego = candidato(4L, "Díaz", "Diego", "30444444");

        // Ana: COMPLETO, 7.00 (justo el mínimo) y 6.00 (justo el mínimo) -> cumple mínimos, puntaje 6.50
        Cuestionario qAna = cuestionario(201L, evaluacion, ana, EstadoCuestionario.COMPLETO, new BigDecimal("6.50"));
        // Bruno: COMPLETO, 9.00 y 8.00 -> cumple todos los mínimos, puntaje 8.60 (debe quedar 1ro)
        Cuestionario qBruno = cuestionario(202L, evaluacion, bruno, EstadoCuestionario.COMPLETO, new BigDecimal("8.60"));
        // Carla: COMPLETO, 9.50 y 5.00 -> NO cumple comp2 (min 6.00), aunque puntaje total es 8.90
        Cuestionario qCarla = cuestionario(203L, evaluacion, carla, EstadoCuestionario.COMPLETO, new BigDecimal("8.90"));
        // Diego: INCOMPLETO con puntajes altos -> NO cumple mínimos por estado
        Cuestionario qDiego = cuestionario(204L, evaluacion, diego, EstadoCuestionario.INCOMPLETO, new BigDecimal("9.90"));

        evaluacion.setCuestionarios(List.of(qAna, qBruno, qCarla, qDiego));

        when(evaluacionDAO.buscarConCuestionarios(10L)).thenReturn(Optional.of(evaluacion));
        when(evaluacionDAO.listarCompetenciasModelo(10L)).thenReturn(List.of(comp1, comp2));
        when(resultadoCompetenciaDAO.buscarPorEvaluacion(10L)).thenReturn(List.of(
                resultadoCompetencia(1L, qAna, comp1, new BigDecimal("7.00")),
                resultadoCompetencia(2L, qAna, comp2, new BigDecimal("6.00")),
                resultadoCompetencia(3L, qBruno, comp1, new BigDecimal("9.00")),
                resultadoCompetencia(4L, qBruno, comp2, new BigDecimal("8.00")),
                resultadoCompetencia(5L, qCarla, comp1, new BigDecimal("9.50")),
                resultadoCompetencia(6L, qCarla, comp2, new BigDecimal("5.00")),
                resultadoCompetencia(7L, qDiego, comp1, new BigDecimal("10.00")),
                resultadoCompetencia(8L, qDiego, comp2, new BigDecimal("9.80"))
        ));

        OrdenMeritoDTO resultado = gestorReportes.emitirOrdenMerito(10L, CONSULTOR_ID);

        assertThat(resultado.evaluacionId()).isEqualTo(10L);
        assertThat(resultado.puestoNombre()).isEqualTo("Desarrollador Java");
        assertThat(resultado.competenciasRequeridas()).hasSize(2);

        assertThat(resultado.cumplenMinimos()).hasSize(2);
        assertThat(resultado.cumplenMinimos())
                .extracting(LineaOrdenMeritoDTO::posicion, LineaOrdenMeritoDTO::apellido)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1, "Benítez"),
                        org.assertj.core.groups.Tuple.tuple(2, "Alvarez"));

        assertThat(resultado.noCumplenMinimos()).hasSize(2);
        assertThat(resultado.noCumplenMinimos())
                .extracting(LineaOrdenMeritoDTO::posicion, LineaOrdenMeritoDTO::apellido)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(null, "Díaz"),
                        org.assertj.core.groups.Tuple.tuple(null, "Castro"));

        assertThat(resultado.candidatos()).hasSize(4);
    }

    @Test
    void emitirOrdenMeritoDesempataAlfabeticamenteConReglasEspanolas() {
        Puesto puesto = new Puesto();
        puesto.setId(1L);
        puesto.setCodigo("P-01");
        puesto.setNombre("QA");
        puesto.setEmpresa("Acme");

        Evaluacion evaluacion = new Evaluacion();
        evaluacion.setId(20L);
        evaluacion.setPuesto(puesto);
        evaluacion.setFechaCreacion(LocalDateTime.now());

        ModeloCompetencia comp = new ModeloCompetencia();
        comp.setId(100L);
        comp.setCodigoSnapshot("C-01");
        comp.setNombreSnapshot("Testing");
        comp.setPonderacionMinimaSnapshot(new BigDecimal("6.00"));

        Candidato zoe = candidato(1L, "Zeta", "Zoe", "10000001");
        Candidato ana = candidato(2L, "Álvarez", "Ana", "10000002");
        Candidato abel = candidato(3L, "Abad", "Abel", "10000003");

        Cuestionario qZoe = cuestionario(301L, evaluacion, zoe, EstadoCuestionario.COMPLETO, new BigDecimal("8.00"));
        Cuestionario qAna = cuestionario(302L, evaluacion, ana, EstadoCuestionario.COMPLETO, new BigDecimal("8.00"));
        Cuestionario qAbel = cuestionario(303L, evaluacion, abel, EstadoCuestionario.COMPLETO, new BigDecimal("8.00"));
        evaluacion.setCuestionarios(List.of(qZoe, qAna, qAbel));

        when(evaluacionDAO.buscarConCuestionarios(20L)).thenReturn(Optional.of(evaluacion));
        when(evaluacionDAO.listarCompetenciasModelo(20L)).thenReturn(List.of(comp));
        when(resultadoCompetenciaDAO.buscarPorEvaluacion(20L)).thenReturn(List.of(
                resultadoCompetencia(1L, qZoe, comp, new BigDecimal("8.00")),
                resultadoCompetencia(2L, qAna, comp, new BigDecimal("8.00")),
                resultadoCompetencia(3L, qAbel, comp, new BigDecimal("8.00"))
        ));

        OrdenMeritoDTO resultado = gestorReportes.emitirOrdenMerito(20L, CONSULTOR_ID);

        assertThat(resultado.cumplenMinimos())
                .extracting(LineaOrdenMeritoDTO::apellido)
                .containsExactly("Abad", "Álvarez", "Zeta");
    }

    @Test
    void emitirOrdenMeritoNoApruebaSiModeloSinCompetenciasOFaltaResultadoParcial() {
        Puesto puesto = new Puesto();
        puesto.setId(1L);
        puesto.setCodigo("P-01");
        puesto.setNombre("Dev");
        puesto.setEmpresa("Acme");

        Evaluacion evalSinCompetencias = new Evaluacion();
        evalSinCompetencias.setId(30L);
        evalSinCompetencias.setPuesto(puesto);
        evalSinCompetencias.setFechaCreacion(LocalDateTime.now());
        Candidato juan = candidato(1L, "Pérez", "Juan", "11111111");
        Cuestionario qJuan = cuestionario(401L, evalSinCompetencias, juan, EstadoCuestionario.COMPLETO, new BigDecimal("9.00"));
        evalSinCompetencias.setCuestionarios(List.of(qJuan));

        when(evaluacionDAO.buscarConCuestionarios(30L)).thenReturn(Optional.of(evalSinCompetencias));
        when(evaluacionDAO.listarCompetenciasModelo(30L)).thenReturn(List.of());
        when(resultadoCompetenciaDAO.buscarPorEvaluacion(30L)).thenReturn(List.of());

        OrdenMeritoDTO sinComp = gestorReportes.emitirOrdenMerito(30L, CONSULTOR_ID);
        assertThat(sinComp.cumplenMinimos()).isEmpty();
        assertThat(sinComp.noCumplenMinimos()).hasSize(1);

        ModeloCompetencia comp1 = new ModeloCompetencia();
        comp1.setId(101L);
        comp1.setCodigoSnapshot("C-01");
        comp1.setNombreSnapshot("Java");
        comp1.setPonderacionMinimaSnapshot(new BigDecimal("6.00"));
        ModeloCompetencia comp2 = new ModeloCompetencia();
        comp2.setId(102L);
        comp2.setCodigoSnapshot("C-02");
        comp2.setNombreSnapshot("SQL");
        comp2.setPonderacionMinimaSnapshot(new BigDecimal("6.00"));

        when(evaluacionDAO.listarCompetenciasModelo(30L)).thenReturn(List.of(comp1, comp2));
        when(resultadoCompetenciaDAO.buscarPorEvaluacion(30L)).thenReturn(List.of(
                resultadoCompetencia(1L, qJuan, comp1, new BigDecimal("9.00"))));

        OrdenMeritoDTO parcial = gestorReportes.emitirOrdenMerito(30L, CONSULTOR_ID);
        assertThat(parcial.cumplenMinimos()).isEmpty();
        assertThat(parcial.noCumplenMinimos()).hasSize(1);
    }

    @Test
    void emitirOrdenMeritoInformaEstadoEfectivoDeCuestionariosVencidos() {
        Puesto puesto = new Puesto();
        puesto.setId(1L);
        puesto.setCodigo("P-01");
        puesto.setNombre("Dev");
        puesto.setEmpresa("Acme");

        Evaluacion evaluacion = new Evaluacion();
        evaluacion.setId(40L);
        evaluacion.setPuesto(puesto);
        evaluacion.setFechaCreacion(LocalDateTime.now());

        LocalDateTime ahora = LocalDateTime.now();

        // ACTIVO generado hace 2 días con 60 minutos máximos -> vencido, se informa SIN_CONTESTAR
        Cuestionario activoVencido = cuestionario(
                501L, evaluacion, candidato(1L, "Acosta", "Ana", "20000001"), EstadoCuestionario.ACTIVO, null);
        activoVencido.setFechaGeneracion(ahora.minusDays(2));
        activoVencido.setMinutosMaximosActivo(60);

        // ACTIVO recién generado -> sigue ACTIVO
        Cuestionario activoVigente = cuestionario(
                502L, evaluacion, candidato(2L, "Benítez", "Bruno", "20000002"), EstadoCuestionario.ACTIVO, null);
        activoVigente.setFechaGeneracion(ahora);
        activoVigente.setMinutosMaximosActivo(60);

        // EN_PROCESO iniciado hace 2 horas con 30 minutos de resolución -> vencido, se informa INCOMPLETO
        Cuestionario enProcesoVencido = cuestionario(
                503L, evaluacion, candidato(3L, "Castro", "Carla", "20000003"), EstadoCuestionario.EN_PROCESO, null);
        enProcesoVencido.setFechaInicio(ahora.minusHours(2));
        enProcesoVencido.setMinutosMaximosResolucion(30);

        // EN_PROCESO recién iniciado -> sigue EN_PROCESO
        Cuestionario enProcesoVigente = cuestionario(
                504L, evaluacion, candidato(4L, "Díaz", "Diego", "20000004"), EstadoCuestionario.EN_PROCESO, null);
        enProcesoVigente.setFechaInicio(ahora);
        enProcesoVigente.setMinutosMaximosResolucion(30);

        evaluacion.setCuestionarios(List.of(activoVencido, activoVigente, enProcesoVencido, enProcesoVigente));

        when(evaluacionDAO.buscarConCuestionarios(40L)).thenReturn(Optional.of(evaluacion));
        when(evaluacionDAO.listarCompetenciasModelo(40L)).thenReturn(List.of());
        when(resultadoCompetenciaDAO.buscarPorEvaluacion(40L)).thenReturn(List.of());

        OrdenMeritoDTO resultado = gestorReportes.emitirOrdenMerito(40L, CONSULTOR_ID);

        assertThat(resultado.candidatos())
                .extracting(LineaOrdenMeritoDTO::apellido, LineaOrdenMeritoDTO::estado)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Acosta", EstadoCuestionario.SIN_CONTESTAR),
                        org.assertj.core.groups.Tuple.tuple("Benítez", EstadoCuestionario.ACTIVO),
                        org.assertj.core.groups.Tuple.tuple("Castro", EstadoCuestionario.INCOMPLETO),
                        org.assertj.core.groups.Tuple.tuple("Díaz", EstadoCuestionario.EN_PROCESO));
        assertThat(resultado.cumplenMinimos()).isEmpty();
        // No se persiste: la entidad conserva su estado original.
        assertThat(activoVencido.getEstado()).isEqualTo(EstadoCuestionario.ACTIVO);
        assertThat(enProcesoVencido.getEstado()).isEqualTo(EstadoCuestionario.EN_PROCESO);
    }

    @Test
    void emitirOrdenMeritoLanzaNotFoundSiEvaluacionNoExisteOEsNula() {
        when(evaluacionDAO.buscarConCuestionarios(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gestorReportes.emitirOrdenMerito(999L, CONSULTOR_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> gestorReportes.emitirOrdenMerito(null, CONSULTOR_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void rechazaConsultorInexistenteOInactivo() {
        Consultor inactivo = new Consultor(2L, "INACT", "Laura", "M", "l@test", false, LocalDateTime.now());
        when(consultorDAO.buscarPorId(2L)).thenReturn(Optional.of(inactivo));
        when(consultorDAO.buscarPorId(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gestorReportes.listarEvaluaciones(2L))
                .isInstanceOf(CredencialesInvalidasException.class);
        assertThatThrownBy(() -> gestorReportes.emitirOrdenMerito(10L, 999L))
                .isInstanceOf(CredencialesInvalidasException.class);
    }

    @Test
    void listarEvaluacionesDevuelveResumenConConteoDeCompletos() {
        Puesto puesto = new Puesto();
        puesto.setId(1L);
        puesto.setCodigo("P-01");
        puesto.setNombre("Analista");
        puesto.setEmpresa("Acme");

        Evaluacion eval = new Evaluacion();
        eval.setId(5L);
        eval.setPuesto(puesto);
        eval.setFechaCreacion(LocalDateTime.of(2026, 5, 1, 9, 0));

        Cuestionario c1 = new Cuestionario();
        c1.setEstado(EstadoCuestionario.COMPLETO);
        Cuestionario c2 = new Cuestionario();
        c2.setEstado(EstadoCuestionario.ACTIVO);
        eval.setCuestionarios(List.of(c1, c2));

        when(evaluacionDAO.listarConPuestoYCuestionarios()).thenReturn(List.of(eval));

        List<EvaluacionResumenDTO> resumen = gestorReportes.listarEvaluaciones(CONSULTOR_ID);

        assertThat(resumen).hasSize(1);
        assertThat(resumen.getFirst().evaluacionId()).isEqualTo(5L);
        assertThat(resumen.getFirst().cantidadCandidatos()).isEqualTo(2);
        assertThat(resumen.getFirst().cantidadCompletos()).isEqualTo(1);
    }

    private static Candidato candidato(Long id, String apellido, String nombre, String dni) {
        Candidato c = new Candidato();
        c.setId(id);
        c.setApellido(apellido);
        c.setNombre(nombre);
        c.setTipoDocumento(TipoDocumento.DNI);
        c.setNroDocumento(dni);
        return c;
    }

    private static Cuestionario cuestionario(
            Long id, Evaluacion evaluacion, Candidato candidato, EstadoCuestionario estado, BigDecimal puntaje) {
        Cuestionario c = new Cuestionario();
        c.setId(id);
        c.setEvaluacion(evaluacion);
        c.setCandidato(candidato);
        c.setEstado(estado);
        c.setPuntajeTotal(puntaje);
        c.setCantidadAccesos(estado == EstadoCuestionario.ACTIVO ? 0 : 1);
        return c;
    }

    private static ResultadoCompetencia resultadoCompetencia(
            Long id, Cuestionario cuestionario, ModeloCompetencia competencia, BigDecimal puntaje) {
        ResultadoCompetencia rc = new ResultadoCompetencia();
        rc.setId(id);
        rc.setCuestionario(cuestionario);
        rc.setModeloCompetencia(competencia);
        rc.setPuntajeObtenido(puntaje);
        return rc;
    }
}
