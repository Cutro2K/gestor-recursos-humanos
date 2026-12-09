package com.deso.api.service;

import com.deso.api.dao.ConsultorDAO;
import com.deso.api.dao.EvaluacionDAO;
import com.deso.api.dao.ResultadoCompetenciaDAO;
import com.deso.api.dto.CompetenciaMinimaDTO;
import com.deso.api.dto.EvaluacionResumenDTO;
import com.deso.api.dto.LineaOrdenMeritoDTO;
import com.deso.api.dto.OrdenMeritoDTO;
import com.deso.api.dto.PuntajeCompetenciaDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.model.entity.Candidato;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.Evaluacion;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.entity.ResultadoCompetencia;
import com.deso.api.model.enums.EstadoCuestionario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Collator;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Gestor de reportes y emisión de Orden de Mérito (CU 28).
 *
 * Clasifica a los candidatos evaluados entre quienes alcanzaron todas las ponderaciones mínimas
 * exigidas por el puesto y quienes no, ordenándolos por puntaje ponderado descendente.
 */
@Service
public class GestorReportes {

    private static final ThreadLocal<Collator> COLLATOR_ES = ThreadLocal.withInitial(() -> {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("es-AR"));
        collator.setStrength(Collator.SECONDARY);
        return collator;
    });

    private static final Comparator<LineaOrdenMeritoDTO> ORDEN_MERITO = Comparator
            .comparing(LineaOrdenMeritoDTO::cumpleMinimos).reversed()
            .thenComparing(LineaOrdenMeritoDTO::puntajeObtenido, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(LineaOrdenMeritoDTO::apellido, GestorReportes::compararTextoEs)
            .thenComparing(LineaOrdenMeritoDTO::nombre, GestorReportes::compararTextoEs)
            .thenComparing(LineaOrdenMeritoDTO::candidatoId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final EvaluacionDAO evaluacionDAO;
    private final ResultadoCompetenciaDAO resultadoCompetenciaDAO;
    private final ConsultorDAO consultorDAO;

    public GestorReportes(
            EvaluacionDAO evaluacionDAO,
            ResultadoCompetenciaDAO resultadoCompetenciaDAO,
            ConsultorDAO consultorDAO) {
        this.evaluacionDAO = evaluacionDAO;
        this.resultadoCompetenciaDAO = resultadoCompetenciaDAO;
        this.consultorDAO = consultorDAO;
    }

    /**
     * Lista las evaluaciones registradas para que el consultor elija sobre cuál emitir el orden de mérito.
     */
    @Transactional(readOnly = true)
    public List<EvaluacionResumenDTO> listarEvaluaciones(Long consultorId) {
        verificarConsultorActivo(consultorId);
        return evaluacionDAO.listarConPuestoYCuestionarios().stream()
                .map(evaluacion -> {
                    Puesto puesto = evaluacion.getPuesto();
                    List<Cuestionario> cuestionarios = evaluacion.getCuestionarios();
                    int completos = (int) cuestionarios.stream()
                            .filter(c -> c.getEstado() == EstadoCuestionario.COMPLETO)
                            .count();
                    return new EvaluacionResumenDTO(
                            evaluacion.getId(),
                            puesto.getId(),
                            puesto.getCodigo(),
                            puesto.getNombre(),
                            puesto.getEmpresa(),
                            evaluacion.getFechaCreacion(),
                            cuestionarios.size(),
                            completos);
                })
                .toList();
    }

    /**
     * Calcula y emite el Orden de Mérito para una evaluación (CU 28).
     */
    @Transactional(readOnly = true)
    public OrdenMeritoDTO emitirOrdenMerito(Long evaluacionId, Long consultorId) {
        verificarConsultorActivo(consultorId);
        if (evaluacionId == null) {
            throw new RecursoNoEncontradoException("No se encontró la evaluación solicitada.");
        }
        Evaluacion evaluacion = evaluacionDAO.buscarConCuestionarios(evaluacionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la evaluación solicitada."));
        LocalDateTime ahora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

        List<ModeloCompetencia> competenciasModelo = evaluacionDAO.listarCompetenciasModelo(evaluacionId);
        Map<Long, Map<Long, BigDecimal>> puntajesPorCuestionario = resultadoCompetenciaDAO
                .buscarPorEvaluacion(evaluacionId)
                .stream()
                .collect(Collectors.groupingBy(
                        rc -> rc.getCuestionario().getId(),
                        Collectors.toMap(
                                rc -> rc.getModeloCompetencia().getId(),
                                ResultadoCompetencia::getPuntajeObtenido,
                                (a, b) -> b)));

        List<CompetenciaMinimaDTO> competenciasRequeridas = competenciasModelo.stream()
                .map(mc -> new CompetenciaMinimaDTO(
                        mc.getId(),
                        mc.getCodigoSnapshot(),
                        mc.getNombreSnapshot(),
                        mc.getPonderacionMinimaSnapshot()))
                .toList();

        List<LineaOrdenMeritoDTO> ordenadosSinPosicion = evaluacion.getCuestionarios().stream()
                .map(cuestionario -> aLineaSinPosicion(
                        cuestionario,
                        estadoEfectivo(cuestionario, ahora),
                        competenciasModelo,
                        puntajesPorCuestionario.getOrDefault(cuestionario.getId(), Map.of())))
                .sorted(ORDEN_MERITO)
                .toList();

        AtomicInteger contadorPosicion = new AtomicInteger(1);
        List<LineaOrdenMeritoDTO> candidatos = ordenadosSinPosicion.stream()
                .map(linea -> linea.cumpleMinimos()
                        ? conPosicion(linea, contadorPosicion.getAndIncrement())
                        : linea)
                .toList();

        List<LineaOrdenMeritoDTO> cumplenMinimos = candidatos.stream()
                .filter(LineaOrdenMeritoDTO::cumpleMinimos)
                .toList();
        List<LineaOrdenMeritoDTO> noCumplenMinimos = candidatos.stream()
                .filter(linea -> !linea.cumpleMinimos())
                .toList();

        Puesto puesto = evaluacion.getPuesto();
        return new OrdenMeritoDTO(
                evaluacion.getId(),
                puesto.getId(),
                puesto.getCodigo(),
                puesto.getNombre(),
                puesto.getEmpresa(),
                evaluacion.getFechaCreacion(),
                ahora,
                competenciasRequeridas,
                cumplenMinimos,
                noCumplenMinimos,
                candidatos);
    }

    /**
     * Estado con el que se informa el cuestionario: aplica los plazos vencidos (CU 26, flujos 1.A y 1.B)
     * con la misma regla que {@link GestorCuestionario}, sin persistir el cambio.
     */
    private static EstadoCuestionario estadoEfectivo(Cuestionario cuestionario, LocalDateTime ahora) {
        if (cuestionario.vencioTiempoActivo(ahora)) {
            return EstadoCuestionario.SIN_CONTESTAR;
        }
        if (cuestionario.vencioTiempoResolucion(ahora)) {
            return EstadoCuestionario.INCOMPLETO;
        }
        return cuestionario.getEstado();
    }

    private static LineaOrdenMeritoDTO aLineaSinPosicion(
            Cuestionario cuestionario,
            EstadoCuestionario estado,
            List<ModeloCompetencia> competenciasModelo,
            Map<Long, BigDecimal> puntajesCuestionario) {

        List<PuntajeCompetenciaDTO> competencias = competenciasModelo.stream()
                .map(mc -> {
                    BigDecimal obtenido = puntajesCuestionario.get(mc.getId());
                    BigDecimal minimo = mc.getPonderacionMinimaSnapshot();
                    boolean aprobada = obtenido != null && obtenido.compareTo(minimo) >= 0;
                    return new PuntajeCompetenciaDTO(
                            mc.getId(),
                            mc.getCodigoSnapshot(),
                            mc.getNombreSnapshot(),
                            minimo,
                            obtenido,
                            aprobada);
                })
                .toList();

        boolean completo = estado == EstadoCuestionario.COMPLETO;
        boolean apruebaTodas = !competencias.isEmpty()
                && competencias.stream().allMatch(PuntajeCompetenciaDTO::aprobada);
        boolean cumpleMinimos = completo && apruebaTodas;

        Candidato candidato = cuestionario.getCandidato();
        return new LineaOrdenMeritoDTO(
                null,
                candidato.getId(),
                candidato.getTipoDocumento(),
                candidato.getNroDocumento(),
                candidato.getApellido(),
                candidato.getNombre(),
                cuestionario.getPuntajeTotal(),
                estado,
                cumpleMinimos,
                cuestionario.getFechaInicio(),
                cuestionario.getFechaFin(),
                cuestionario.getUltimoIngreso(),
                cuestionario.getCantidadAccesos(),
                competencias);
    }

    private static LineaOrdenMeritoDTO conPosicion(LineaOrdenMeritoDTO linea, int posicion) {
        return new LineaOrdenMeritoDTO(
                posicion,
                linea.candidatoId(),
                linea.tipoDocumento(),
                linea.nroDocumento(),
                linea.apellido(),
                linea.nombre(),
                linea.puntajeObtenido(),
                linea.estado(),
                linea.cumpleMinimos(),
                linea.fechaInicio(),
                linea.fechaFin(),
                linea.ultimoIngreso(),
                linea.cantidadAccesos(),
                linea.competencias());
    }

    private void verificarConsultorActivo(Long consultorId) {
        consultorDAO.buscarPorId(consultorId)
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
    }

    private static int compararTextoEs(String a, String b) {
        return COLLATOR_ES.get().compare(Objects.toString(a, ""), Objects.toString(b, ""));
    }
}
