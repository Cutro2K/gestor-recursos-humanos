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
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.ModeloEvaluacion;
import com.deso.api.model.entity.ModeloFactor;
import com.deso.api.model.entity.ModeloPregunta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.enums.EstadoCuestionario;
import com.deso.api.service.planilla.ExportadorPlanilla;
import com.deso.api.service.planilla.Planilla;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.text.Collator;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Gestor del CU 25: Evaluar a Candidatos.
 *
 * Al generar la evaluación congela el modelo del puesto (competencias, factores con al menos
 * 2 preguntas, preguntas y opciones con su ponderación) y crea un cuestionario en estado ACTIVO
 * con una clave de ingreso por candidato. Las preguntas de cada cuestionario se sortean de ese
 * modelo recién cuando el candidato lo empieza (CU 26, paso 3).
 */
@Service
public class GestorEvaluacion implements ServicioEvaluacion {

    private static final Predicate<Consultor> CONSULTOR_ACTIVO = c -> Boolean.TRUE.equals(c.getActivo());

    /** Preguntas que el CU 26 sortea por factor: un factor con menos no puede evaluarse. */
    static final int PREGUNTAS_POR_FACTOR = Factor.PREGUNTAS_POR_FACTOR;

    private static final String LETRAS_CLAVE = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String DIGITOS_CLAVE = "23456789";
    private static final String CARACTERES_CLAVE = LETRAS_CLAVE + DIGITOS_CLAVE;
    private static final int LONGITUD_CLAVE = 8;
    private static final int INTENTOS_CLAVE = 20;
    private static final DateTimeFormatter FORMATO_ARCHIVO = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm");
    private static final DateTimeFormatter FORMATO_VERSION = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter FORMATO_FECHA_EXCEL = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SecureRandom random = new SecureRandom();

    private final EvaluacionDAO evaluacionDAO;
    private final PuestoDAO puestoDAO;
    private final CandidatoDAO candidatoDAO;
    private final CuestionarioDAO cuestionarioDAO;
    private final PreguntaDAO preguntaDAO;
    private final ConsultorDAO consultorDAO;
    private final PropiedadesCuestionario propiedadesCuestionario;
    /** Patrón Adapter: genera el archivo de claves sin que el gestor dependa de Apache POI. */
    private final ExportadorPlanilla exportadorPlanilla;

    public GestorEvaluacion(
            EvaluacionDAO evaluacionDAO,
            PuestoDAO puestoDAO,
            CandidatoDAO candidatoDAO,
            CuestionarioDAO cuestionarioDAO,
            PreguntaDAO preguntaDAO,
            ConsultorDAO consultorDAO,
            PropiedadesCuestionario propiedadesCuestionario,
            ExportadorPlanilla exportadorPlanilla) {
        this.evaluacionDAO = evaluacionDAO;
        this.puestoDAO = puestoDAO;
        this.candidatoDAO = candidatoDAO;
        this.cuestionarioDAO = cuestionarioDAO;
        this.preguntaDAO = preguntaDAO;
        this.consultorDAO = consultorDAO;
        this.propiedadesCuestionario = propiedadesCuestionario;
        this.exportadorPlanilla = exportadorPlanilla;
    }

    /** Puestos que se pueden elegir para evaluar (paso 8). */
    @Override
    @Transactional(readOnly = true)
    public List<PuestoDTO> listarPuestosActivos() {
        return puestoDAO.listarActivos().stream()
                .map(p -> new PuestoDTO(p.getId(), p.getCodigo(), p.getNombre(), p.getEmpresa()))
                .toList();
    }

    /** Competencias del puesto con su ponderación y si pueden evaluarse (paso 9 y flujo 9.A). */
    @Override
    @Transactional(readOnly = true)
    public List<CompetenciaPuestoDTO> consultarCompetenciasPuesto(Long puestoId) {
        Puesto puesto = buscarPuesto(puestoId);
        return armarModelo(puesto).stream()
                .map(c -> new CompetenciaPuestoDTO(
                        c.competencia().getId(),
                        c.competencia().getCodigo(),
                        c.competencia().getNombre(),
                        c.ponderacionMinima(),
                        c.esEvaluable()))
                .toList();
    }

    /**
     * Paso 6: verifica que ningún candidato tenga un cuestionario activo o en proceso.
     * Si alguno lo tiene, informa quiénes no pueden ser evaluados nuevamente (flujo 6.A).
     */
    @Override
    @Transactional(readOnly = true)
    public void verificarCandidatos(Collection<Long> candidatoIds) {
        verificarSinCuestionariosAbiertos(new LinkedHashSet<>(candidatoIds));
    }

    /**
     * Paso 11: genera una clave de ingreso para cada candidato a evaluar, para que el actor la vea
     * antes de Finalizar. No guarda nada: si el actor cancela (12.A), las claves se descartan.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ClaveIngresoDTO> generarClaves(Collection<Long> candidatoIds) {
        Set<String> clavesGeneradas = new HashSet<>();
        return new LinkedHashSet<>(candidatoIds).stream()
                .map(id -> new ClaveIngresoDTO(id, generarClaveUnica(clavesGeneradas, this::generarClave)))
                .toList();
    }

    /**
     * Pasos 12 y 13: genera la evaluación con el modelo congelado y un cuestionario ACTIVO por
     * candidato. Vuelve a validar los flujos 6.A y 9.A por si algo cambió desde que se mostraron.
     */
    @Override
    @Transactional
    public EvaluacionResultadoDTO evaluarCandidatos(EvaluacionDTO datos, Long consultorId) {
        Consultor consultor = consultorDAO.buscarPorId(consultorId)
                .filter(CONSULTOR_ACTIVO)
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));
        Puesto puesto = buscarPuesto(datos.puestoId());

        // Bloquea a los candidatos antes de verificar: otra evaluación simultánea espera acá.
        Map<Long, String> claves = validarClaves(datos.claves());
        Set<Long> ids = claves.keySet();
        List<Candidato> candidatos = candidatoDAO.bloquearActivosPorIds(ids);
        if (candidatos.size() < ids.size()) {
            Set<Long> encontrados = candidatos.stream().map(Candidato::getId).collect(Collectors.toSet());
            String faltantes = ids.stream().filter(id -> !encontrados.contains(id))
                    .map(String::valueOf).collect(Collectors.joining(", "));
            throw new RecursoNoEncontradoException(
                    "No se encontraron los candidatos con ID " + faltantes + " (no existen o fueron dados de baja).");
        }
        verificarSinCuestionariosAbiertos(ids);

        List<CompetenciaModelo> modelo = armarModelo(puesto);
        if (modelo.isEmpty()) {
            throw new EvaluacionNoPermitidaException(
                    "La función o puesto " + puesto.getNombre() + " no tiene competencias asociadas para evaluar.");
        }
        List<String> noEvaluables = modelo.stream()
                .filter(c -> !c.esEvaluable())
                .map(c -> c.competencia().getNombre())
                .toList();
        if (!noEvaluables.isEmpty()) {
            throw new EvaluacionNoPermitidaException(
                    "Las siguientes competencias no pueden ser evaluadas: " + String.join(", ", noEvaluables)
                            + ". Cada competencia necesita al menos un factor con " + PREGUNTAS_POR_FACTOR
                            + " preguntas activas.");
        }

        LocalDateTime ahora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        String version = "v" + ahora.format(FORMATO_VERSION);

        Evaluacion evaluacion = new Evaluacion();
        evaluacion.setConsultor(consultor);
        evaluacion.setPuesto(puesto);
        evaluacion.setFechaCreacion(ahora);
        evaluacion.setVersionModelo(version);
        evaluacion.setNombreArchivoExcel(nombreArchivoExcel(ahora, puesto.getNombre()));
        evaluacion.setModelo(congelarModelo(evaluacion, modelo, ahora, version));

        for (Candidato candidato : candidatos) {
            Cuestionario cuestionario = new Cuestionario(
                    evaluacion, candidato, claves.get(candidato.getId()), propiedadesCuestionario);
            cuestionario.setEstado(EstadoCuestionario.ACTIVO);
            cuestionario.setFechaGeneracion(ahora);
            cuestionario.setFechaCambioEstado(ahora);
            cuestionario.setCantidadAccesos(0);
            evaluacion.getCuestionarios().add(cuestionario);
        }

        return aResultado(evaluacionDAO.guardar(evaluacion));
    }

    /**
     * Pasos 15 a 17: arma la planilla con los candidatos evaluados y sus claves y la exporta con
     * el {@link ExportadorPlanilla} inyectado (archivo .xls).
     */
    @Override
    @Transactional(readOnly = true)
    public ArchivoDTO exportarClavesExcel(Long evaluacionId) {
        Evaluacion evaluacion = evaluacionDAO.buscarConCuestionarios(evaluacionId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró la evaluación con ID " + evaluacionId + "."));

        Puesto puesto = evaluacion.getPuesto();
        Planilla planilla = new Planilla(
                "Claves de ingreso",
                List.of(
                        new Planilla.Dato("Función o puesto", puesto.getNombre() + " (" + puesto.getEmpresa() + ")"),
                        new Planilla.Dato("Fecha de generación", evaluacion.getFechaCreacion().format(FORMATO_FECHA_EXCEL))),
                List.of("Apellido", "Nombre", "Tipo de documento", "Nro. de documento", "Clave de ingreso"),
                credenciales(evaluacion).stream()
                        .map(credencial -> Arrays.asList(
                                credencial.apellido(),
                                credencial.nombre(),
                                credencial.tipoDocumento().name(),
                                credencial.nroDocumento(),
                                credencial.claveIngreso()))
                        .toList());
        return new ArchivoDTO(
                evaluacion.getNombreArchivoExcel(), exportadorPlanilla.tipoMime(), exportadorPlanilla.exportar(planilla));
    }

    // ---------------------------------------------------------------------------------------

    private Puesto buscarPuesto(Long puestoId) {
        return puestoDAO.buscarPorId(puestoId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró la función o puesto con ID " + puestoId + "."));
    }

    private void verificarSinCuestionariosAbiertos(Set<Long> candidatoIds) {
        List<String> conCuestionario = cuestionarioDAO.buscarActivosOEnProcesoPorCandidatos(candidatoIds).stream()
                .map(Cuestionario::getCandidato)
                .map(c -> c.getApellido() + ", " + c.getNombre())
                .distinct()
                .toList();
        if (conCuestionario.size() == 1) {
            throw new EvaluacionNoPermitidaException("El candidato " + conCuestionario.getFirst()
                    + " posee un cuestionario activo o en proceso y no puede ser evaluado nuevamente.");
        }
        if (!conCuestionario.isEmpty()) {
            throw new EvaluacionNoPermitidaException("Los siguientes candidatos poseen cuestionarios activos o en"
                    + " proceso y no pueden ser evaluados nuevamente: " + String.join("; ", conCuestionario) + ".");
        }
    }

    /**
     * Lee del catálogo el modelo del puesto: por competencia, sus factores con al menos 2
     * preguntas válidas. Una pregunta es válida si su opción de respuesta tiene ítems y todos
     * tienen una ponderación asignada para esa pregunta.
     */
    private List<CompetenciaModelo> armarModelo(Puesto puesto) {
        List<CompetenciaPonderada> requeridas = puestoDAO.listarCompetenciasRequeridas(puesto.getId());
        if (requeridas.isEmpty()) {
            return List.of();
        }

        List<Pregunta> preguntas = preguntaDAO.buscarActivasPorCompetencias(
                requeridas.stream().map(r -> r.competencia().getId()).toList());
        Map<Long, Map<Long, BigDecimal>> ponderaciones = new HashMap<>();
        for (PreguntaItemOpcion pio : preguntaDAO.buscarPonderaciones(preguntas.stream().map(Pregunta::getId).toList())) {
            ponderaciones.computeIfAbsent(pio.getId().getPreguntaId(), k -> new HashMap<>())
                    .put(pio.getId().getItemOpcionId(), pio.getPonderacion());
        }

        // Preguntas válidas agrupadas por competencia y por factor (claves: IDs).
        Map<Long, Factor> factores = new HashMap<>();
        Map<Long, Map<Long, List<PreguntaModelo>>> porCompetencia = new HashMap<>();
        for (Pregunta pregunta : preguntas) {
            List<OpcionModelo> opciones = opcionesPonderadas(pregunta, ponderaciones.getOrDefault(pregunta.getId(), Map.of()));
            if (opciones.isEmpty()) {
                continue;
            }
            Factor factor = pregunta.getFactor();
            factores.put(factor.getId(), factor);
            porCompetencia
                    .computeIfAbsent(factor.getCompetencia().getId(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(factor.getId(), k -> new ArrayList<>())
                    .add(new PreguntaModelo(pregunta, opciones));
        }

        return requeridas.stream()
                .map(r -> new CompetenciaModelo(
                        r.competencia(),
                        r.ponderacionMinima(),
                        porCompetencia.getOrDefault(r.competencia().getId(), Map.of()).entrySet().stream()
                                .filter(e -> e.getValue().size() >= PREGUNTAS_POR_FACTOR)
                                .map(e -> new FactorModelo(factores.get(e.getKey()), e.getValue()))
                                .sorted(Comparator.comparing((FactorModelo f) -> f.factor().getOrden()))
                                .toList()))
                .toList();
    }

    /** Opciones de la pregunta con su ponderación; vacía si falta alguna ponderación. */
    private static List<OpcionModelo> opcionesPonderadas(Pregunta pregunta, Map<Long, BigDecimal> ponderaciones) {
        List<ItemOpcion> items = pregunta.getOpcionRespuesta().getItems();
        if (items.isEmpty() || !items.stream().allMatch(i -> ponderaciones.containsKey(i.getId()))) {
            return List.of();
        }
        return items.stream()
                .sorted(Comparator.comparing(ItemOpcion::getOrden))
                .map(i -> new OpcionModelo(i, ponderaciones.get(i.getId())))
                .toList();
    }

    private static ModeloEvaluacion congelarModelo(
            Evaluacion evaluacion, List<CompetenciaModelo> modelo, LocalDateTime ahora, String version) {
        ModeloEvaluacion snapshot = new ModeloEvaluacion(evaluacion, ahora, version);
        for (CompetenciaModelo competencia : modelo) {
            ModeloCompetencia modeloCompetencia =
                    snapshot.agregarCompetencia(competencia.competencia(), competencia.ponderacionMinima());
            for (FactorModelo factor : competencia.factores()) {
                ModeloFactor modeloFactor = modeloCompetencia.agregarFactor(factor.factor());
                for (PreguntaModelo pregunta : factor.preguntas()) {
                    ModeloPregunta modeloPregunta = modeloFactor.agregarPregunta(pregunta.pregunta());
                    pregunta.opciones().forEach(o -> modeloPregunta.agregarOpcion(o.item(), o.ponderacion()));
                }
            }
        }
        return snapshot;
    }

    /**
     * Las claves llegan del paso 11, donde el actor ya las vio: se guardan tal cual, pero antes se
     * verifica que cumplan el requerimiento especial del CU 25 y que sigan sin usarse.
     */
    private Map<Long, String> validarClaves(List<ClaveIngresoDTO> claves) {
        Map<Long, String> porCandidato = new LinkedHashMap<>();
        Set<String> usadas = new HashSet<>();
        for (ClaveIngresoDTO clave : claves) {
            if (porCandidato.putIfAbsent(clave.candidatoId(), clave.claveIngreso()) != null) {
                throw new ReglaNegocioException(
                        "El candidato con ID " + clave.candidatoId() + " tiene más de una clave de ingreso.");
            }
            if (!esClaveValida(clave.claveIngreso())) {
                throw new ReglaNegocioException("La clave de ingreso " + clave.claveIngreso()
                        + " no es válida: debe tener " + LONGITUD_CLAVE + " caracteres, con letras y dígitos.");
            }
            if (!usadas.add(clave.claveIngreso())) {
                throw new ReglaNegocioException(
                        "La clave de ingreso " + clave.claveIngreso() + " está repetida entre los candidatos.");
            }
            if (cuestionarioDAO.buscarPorClave(clave.claveIngreso()).isPresent()) {
                throw new EvaluacionNoPermitidaException("La clave de ingreso " + clave.claveIngreso()
                        + " ya está en uso. Vuelva a la pantalla anterior para generar claves nuevas.");
            }
        }
        return porCandidato;
    }

    static boolean esClaveValida(String clave) {
        return clave != null
                && clave.length() == LONGITUD_CLAVE
                && clave.chars().allMatch(c -> CARACTERES_CLAVE.indexOf(c) >= 0)
                && clave.chars().anyMatch(c -> LETRAS_CLAVE.indexOf(c) >= 0)
                && clave.chars().anyMatch(c -> DIGITOS_CLAVE.indexOf(c) >= 0);
    }

    /** Clave aleatoria única en el sistema y en el lote que se está generando. */
    private String generarClaveUnica(Set<String> clavesGeneradas, Supplier<String> generadorClave) {
        for (int intento = 0; intento < INTENTOS_CLAVE; intento++) {
            String clave = generadorClave.get();
            if (!clavesGeneradas.contains(clave) && cuestionarioDAO.buscarPorClave(clave).isEmpty()) {
                clavesGeneradas.add(clave);
                return clave;
            }
        }
        throw new IllegalStateException("No se pudo generar una clave de ingreso única.");
    }

    /**
     * 8 caracteres aleatorios con al menos una letra y un dígito (requerimiento especial del CU 25).
     * Se omiten I, O, 0 y 1 para que la clave no se confunda al leerla o dictarla.
     */
    String generarClave() {
        while (true) {
            StringBuilder clave = new StringBuilder(LONGITUD_CLAVE);
            for (int i = 0; i < LONGITUD_CLAVE; i++) {
                clave.append(CARACTERES_CLAVE.charAt(random.nextInt(CARACTERES_CLAVE.length())));
            }
            boolean tieneLetra = clave.chars().anyMatch(c -> LETRAS_CLAVE.indexOf(c) >= 0);
            boolean tieneDigito = clave.chars().anyMatch(c -> DIGITOS_CLAVE.indexOf(c) >= 0);
            if (tieneLetra && tieneDigito) {
                return clave.toString();
            }
        }
    }

    /** aaaa-mm-dd-hh-mm-NombreFunción.xls, con el nombre del puesto sin espacios, acentos ni símbolos. */
    static String nombreArchivoExcel(LocalDateTime fecha, String nombrePuesto) {
        String sinAcentos = Normalizer.normalize(nombrePuesto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String nombreFuncion = Arrays.stream(sinAcentos.split("[^A-Za-z0-9]+"))
                .filter(parte -> !parte.isEmpty())
                .map(parte -> parte.substring(0, 1).toUpperCase(Locale.ROOT) + parte.substring(1))
                .collect(Collectors.joining());
        return fecha.format(FORMATO_ARCHIVO) + "-" + (nombreFuncion.isEmpty() ? "Puesto" : nombreFuncion) + ".xls";
    }

    private static EvaluacionResultadoDTO aResultado(Evaluacion evaluacion) {
        Puesto puesto = evaluacion.getPuesto();
        return new EvaluacionResultadoDTO(
                evaluacion.getId(),
                puesto.getId(),
                puesto.getNombre(),
                puesto.getEmpresa(),
                evaluacion.getFechaCreacion(),
                evaluacion.getNombreArchivoExcel(),
                credenciales(evaluacion));
    }

    /** Candidatos evaluados con su clave, ordenados por apellido y nombre (paso 11). */
    private static List<CredencialCuestionarioDTO> credenciales(Evaluacion evaluacion) {
        Collator collator = Collator.getInstance(Locale.of("es", "AR"));
        collator.setStrength(Collator.SECONDARY);

        return evaluacion.getCuestionarios().stream()
                .map(c -> new CredencialCuestionarioDTO(
                        c.getCandidato().getId(),
                        c.getCandidato().getApellido(),
                        c.getCandidato().getNombre(),
                        c.getCandidato().getTipoDocumento(),
                        c.getCandidato().getNroDocumento(),
                        c.getClaveIngreso()))
                .sorted(Comparator.comparing(CredencialCuestionarioDTO::apellido, collator)
                        .thenComparing(CredencialCuestionarioDTO::nombre, collator)
                        .thenComparing(CredencialCuestionarioDTO::candidatoId))
                .toList();
    }

    private record OpcionModelo(ItemOpcion item, BigDecimal ponderacion) {}

    private record PreguntaModelo(Pregunta pregunta, List<OpcionModelo> opciones) {}

    private record FactorModelo(Factor factor, List<PreguntaModelo> preguntas) {}

    private record CompetenciaModelo(Competencia competencia, BigDecimal ponderacionMinima, List<FactorModelo> factores) {
        boolean esEvaluable() {
            return !factores.isEmpty();
        }
    }
}