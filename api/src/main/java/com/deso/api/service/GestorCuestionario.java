package com.deso.api.service;

import com.deso.api.config.PropiedadesCuestionario;
import com.deso.api.dao.CuestionarioDAO;
import com.deso.api.dto.BloqueCuestionarioDTO;
import com.deso.api.dto.BloqueRespondidoDTO;
import com.deso.api.dto.CuestionarioDTO;
import com.deso.api.dto.OpcionCuestionarioDTO;
import com.deso.api.dto.PreguntaCuestionarioDTO;
import com.deso.api.dto.RespuestaDTO;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.exception.ReglaNegocioException;
import com.deso.api.model.entity.BloqueCuestionario;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.ModeloEvaluacion;
import com.deso.api.model.entity.ModeloFactor;
import com.deso.api.model.entity.ModeloOpcion;
import com.deso.api.model.entity.ModeloPregunta;
import com.deso.api.model.entity.OpcionCuestionario;
import com.deso.api.model.entity.PreguntaCuestionario;
import com.deso.api.model.entity.RespuestaCandidato;
import com.deso.api.model.enums.EstadoCuestionario;
import com.deso.api.service.puntaje.EstrategiaPuntaje;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * CU 26 - Completar cuestionario. Controla los plazos (flujos 1.A y 1.B), sortea las preguntas
 * de cada factor del modelo congelado por el CU 25, arma los bloques, guarda cada bloque
 * respondido y, al terminar, calcula los puntajes y pasa el cuestionario a COMPLETO.
 *
 * <p>Los métodos que pueden cambiar el estado por un plazo vencido no hacen rollback ante
 * {@link ReglaNegocioException}: el cuestionario queda SIN_CONTESTAR o INCOMPLETO aunque la
 * operación pedida se rechace.
 */
@Service
@Transactional(readOnly = true)
public class GestorCuestionario {

    static final String MENSAJE_COMPLETADO = "El Cuestionario ha sido completado con éxito.";

    /** Aviso de los flujos 1.A y 1.B según el estado al que pasó el cuestionario al vencer. */
    private static final Map<EstadoCuestionario, String> AVISOS_VENCIMIENTO = Map.of(
            EstadoCuestionario.SIN_CONTESTAR,
            "El cuestionario superó el tiempo máximo permitido en estado activo y quedó Sin Contestar.",
            EstadoCuestionario.INCOMPLETO,
            "Superó el tiempo máximo para completar el cuestionario. El cuestionario quedó Incompleto.");

    private final CuestionarioDAO cuestionarioDAO;
    private final PropiedadesCuestionario propiedadesCuestionario;
    /** Patrón Strategy: fórmula con la que se puntúa el cuestionario al finalizar. */
    private final EstrategiaPuntaje estrategiaPuntaje;
    private final Random random;
    private final Clock reloj;

    @Autowired
    public GestorCuestionario(CuestionarioDAO cuestionarioDAO, PropiedadesCuestionario propiedadesCuestionario,
                              EstrategiaPuntaje estrategiaPuntaje) {
        this(cuestionarioDAO, propiedadesCuestionario, estrategiaPuntaje, new Random(), Clock.systemDefaultZone());
    }

    GestorCuestionario(CuestionarioDAO cuestionarioDAO, PropiedadesCuestionario propiedadesCuestionario,
                       EstrategiaPuntaje estrategiaPuntaje, Random random, Clock reloj) {
        this.cuestionarioDAO = cuestionarioDAO;
        this.propiedadesCuestionario = propiedadesCuestionario;
        this.estrategiaPuntaje = estrategiaPuntaje;
        this.random = random;
        this.reloj = reloj;
    }

    /** Paso 1: estado e instrucciones. Si venció un plazo guarda el nuevo estado y lo avisa. */
    @Transactional
    public CuestionarioDTO obtenerActivo(Long cuestionarioId) {
        Cuestionario cuestionario = buscar(cuestionarioId);
        return mapear(cuestionario, verificarPlazos(cuestionario, ahora()));
    }

    /**
     * Pasos 2 y 3 (Aceptar instrucciones): sortea {@link Factor#PREGUNTAS_POR_FACTOR} preguntas al
     * azar por factor, las mezcla entre factores y competencias, las agrupa en bloques, registra
     * el inicio y pasa a EN_PROCESO. Si ya estaba EN_PROCESO (flujo 1.C) no vuelve a sortear.
     */
    @Transactional(noRollbackFor = ReglaNegocioException.class)
    public CuestionarioDTO iniciarCuestionario(Long cuestionarioId) {
        LocalDateTime ahora = ahora();
        Cuestionario cuestionario = buscar(cuestionarioId);
        exigirAbierto(cuestionario, ahora);
        if (cuestionario.getEstado() == EstadoCuestionario.EN_PROCESO) {
            return mapear(cuestionario, null);
        }

        ModeloEvaluacion modelo = cuestionario.getEvaluacion().getModelo();
        List<ModeloPregunta> elegidas = new ArrayList<>();
        for (ModeloCompetencia competencia : modelo == null ? List.<ModeloCompetencia>of() : modelo.getCompetencias()) {
            for (ModeloFactor factor : competencia.getFactores()) {
                List<ModeloPregunta> universo = new ArrayList<>(factor.getPreguntas());
                Collections.shuffle(universo, random);
                elegidas.addAll(universo.subList(0, Math.min(Factor.PREGUNTAS_POR_FACTOR, universo.size())));
            }
        }
        if (elegidas.isEmpty()) {
            throw new ReglaNegocioException("El modelo de la evaluación no tiene preguntas para armar el cuestionario.");
        }
        Collections.shuffle(elegidas, random);

        int porBloque = cuestionario.getPreguntasPorBloque();
        for (int inicio = 0; inicio < elegidas.size(); inicio += porBloque) {
            BloqueCuestionario bloque = new BloqueCuestionario();
            bloque.setCuestionario(cuestionario);
            bloque.setNumero(inicio / porBloque + 1);
            List<ModeloPregunta> grupo = elegidas.subList(inicio, Math.min(inicio + porBloque, elegidas.size()));
            for (int i = 0; i < grupo.size(); i++) {
                bloque.getPreguntas().add(crearPregunta(bloque, grupo.get(i), i + 1));
            }
            cuestionario.getBloques().add(bloque);
        }
        cuestionario.setFechaInicio(ahora);
        cuestionario.cambiarEstado(EstadoCuestionario.EN_PROCESO, ahora);
        return mapear(cuestionarioDAO.guardar(cuestionario), null);
    }

    /** Paso 4: bloque del wizard que todavía no fue respondido. */
    @Transactional(noRollbackFor = ReglaNegocioException.class)
    public BloqueCuestionarioDTO obtenerBloqueActual(Long cuestionarioId) {
        Cuestionario cuestionario = buscar(cuestionarioId);
        exigirAbierto(cuestionario, ahora());
        BloqueCuestionario bloque = cuestionario.bloquePendiente();
        if (cuestionario.getEstado() != EstadoCuestionario.EN_PROCESO || bloque == null) {
            throw new ReglaNegocioException("Debe aceptar las instrucciones para comenzar el cuestionario.");
        }

        List<PreguntaCuestionarioDTO> preguntas = bloque.getPreguntas().stream()
                .map(p -> new PreguntaCuestionarioDTO(p.getId(), p.getOrden(), p.getEnunciadoSnapshot(),
                        p.getOpciones().stream()
                                .map(o -> new OpcionCuestionarioDTO(o.getId(), o.getOrden(), o.getDescripcionSnapshot()))
                                .toList()))
                .toList();
        int total = cuestionario.getBloques().size();
        return new BloqueCuestionarioDTO(bloque.getId(), bloque.getNumero(), total, bloque.getNumero() == total, preguntas);
    }

    /**
     * Pasos 5 a 8: valida que estén respondidas todas las preguntas del bloque (flujo 6.A), lo
     * guarda y, si era el último, finaliza. Si falta alguna respuesta no se modifica nada.
     */
    @Transactional(noRollbackFor = ReglaNegocioException.class)
    public CuestionarioDTO guardarBloque(Long cuestionarioId, BloqueRespondidoDTO datos) {
        LocalDateTime ahora = ahora();
        Cuestionario cuestionario = buscar(cuestionarioId);
        exigirAbierto(cuestionario, ahora);
        BloqueCuestionario bloque = cuestionario.bloquePendiente();
        if (cuestionario.getEstado() != EstadoCuestionario.EN_PROCESO || bloque == null
                || !bloque.getId().equals(datos.bloqueId())) {
            throw new ReglaNegocioException(
                    "Solo puede responderse el bloque pendiente; los bloques completados no se modifican.");
        }

        Map<Long, Long> elegidas = datos.respuestas().stream()
                .filter(r -> r.preguntaCuestionarioId() != null && r.opcionCuestionarioId() != null)
                .collect(Collectors.toMap(RespuestaDTO::preguntaCuestionarioId, RespuestaDTO::opcionCuestionarioId,
                        (primera, ultima) -> ultima));

        Map<String, String> sinResponder = new LinkedHashMap<>();
        Map<PreguntaCuestionario, OpcionCuestionario> respuestas = new LinkedHashMap<>();
        for (PreguntaCuestionario pregunta : bloque.getPreguntas()) {
            Long opcionId = elegidas.get(pregunta.getId());
            Optional<OpcionCuestionario> opcion = pregunta.getOpciones().stream()
                    .filter(o -> Objects.equals(o.getId(), opcionId))
                    .findFirst();
            if (opcion.isPresent()) {
                respuestas.put(pregunta, opcion.get());
            } else {
                sinResponder.put(String.valueOf(pregunta.getId()),
                        "La pregunta " + pregunta.getOrden() + " no ha sido respondida.");
            }
        }
        if (!sinResponder.isEmpty()) {
            throw new ReglaNegocioException("Debe responder todas las preguntas del bloque.", sinResponder);
        }

        respuestas.forEach((pregunta, opcion) -> {
            RespuestaCandidato respuesta = new RespuestaCandidato();
            respuesta.setPreguntaCuestionario(pregunta);
            respuesta.setOpcionCuestionario(opcion);
            respuesta.setFechaRespuesta(ahora);
            pregunta.setRespuesta(respuesta);
            pregunta.setRespondida(true);
        });
        bloque.setCompletado(true);
        bloque.setFechaCompletado(ahora);

        String mensaje = null;
        if (cuestionario.bloquePendiente() == null) {
            finalizar(cuestionario, ahora);
            mensaje = MENSAJE_COMPLETADO;
        }
        return mapear(cuestionarioDAO.guardar(cuestionario), mensaje);
    }

    /**
     * Paso 8 explícito: calcula los puntajes y pasa a COMPLETO cuando ya no quedan bloques
     * pendientes. Es idempotente: si el cuestionario ya estaba COMPLETO solo lo devuelve.
     * {@link #guardarBloque} ya finaliza al guardar el último bloque; este método cubre al
     * cliente que lo pide aparte.
     */
    @Transactional(noRollbackFor = ReglaNegocioException.class)
    public CuestionarioDTO finalizarCuestionario(Long cuestionarioId) {
        LocalDateTime ahora = ahora();
        Cuestionario cuestionario = buscar(cuestionarioId);
        if (cuestionario.getEstado() == EstadoCuestionario.COMPLETO) {
            return mapear(cuestionario, MENSAJE_COMPLETADO);
        }
        exigirAbierto(cuestionario, ahora);
        if (cuestionario.getEstado() != EstadoCuestionario.EN_PROCESO || cuestionario.bloquePendiente() != null) {
            throw new ReglaNegocioException("Debe responder todos los bloques antes de finalizar el cuestionario.");
        }
        finalizar(cuestionario, ahora);
        return mapear(cuestionarioDAO.guardar(cuestionario), MENSAJE_COMPLETADO);
    }

    // ---------------------------------------------------------------------------------------

    /** Paso 8: calcula los puntajes con la estrategia configurada (observación 3) y pasa a COMPLETO. */
    private void finalizar(Cuestionario cuestionario, LocalDateTime ahora) {
        estrategiaPuntaje.calcular(cuestionario);
        cuestionario.setFechaFin(ahora);
        cuestionario.cambiarEstado(EstadoCuestionario.COMPLETO, ahora);
    }

    private Cuestionario buscar(Long id) {
        return cuestionarioDAO.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El cuestionario no existe."));
    }

    /** Flujos 1.A y 1.B: aplica el plazo vencido y devuelve el aviso, o null si sigue abierto. */
    private static String verificarPlazos(Cuestionario cuestionario, LocalDateTime ahora) {
        Optional<EstadoCuestionario> vencido = cuestionario.aplicarVencimiento(ahora);
        if (vencido.isPresent()) {
            return AVISOS_VENCIMIENTO.get(vencido.get());
        }
        if (cuestionario.estaAbierto() || cuestionario.getEstado() == EstadoCuestionario.COMPLETO) {
            return null;
        }
        return "El cuestionario se encuentra en estado " + cuestionario.getEstado() + " y no puede completarse.";
    }

    private static void exigirAbierto(Cuestionario cuestionario, LocalDateTime ahora) {
        String aviso = verificarPlazos(cuestionario, ahora);
        if (aviso != null) {
            throw new ReglaNegocioException(aviso);
        }
        if (!cuestionario.estaAbierto()) {
            throw new ReglaNegocioException("El cuestionario ya fue completado.");
        }
    }

    private static PreguntaCuestionario crearPregunta(BloqueCuestionario bloque, ModeloPregunta modelo, int orden) {
        PreguntaCuestionario pregunta = new PreguntaCuestionario();
        pregunta.setBloqueCuestionario(bloque);
        pregunta.setModeloPregunta(modelo);
        pregunta.setOrden(orden);
        pregunta.setEnunciadoSnapshot(modelo.getEnunciadoSnapshot());
        for (ModeloOpcion modeloOpcion : modelo.getOpciones()) {
            OpcionCuestionario opcion = new OpcionCuestionario();
            opcion.setPreguntaCuestionario(pregunta);
            opcion.setModeloOpcion(modeloOpcion);
            opcion.setOrden(modeloOpcion.getOrdenSnapshot());
            opcion.setDescripcionSnapshot(modeloOpcion.getDescripcionSnapshot());
            opcion.setPonderacionSnapshot(modeloOpcion.getPonderacionSnapshot());
            pregunta.getOpciones().add(opcion);
        }
        return pregunta;
    }

    private CuestionarioDTO mapear(Cuestionario cuestionario, String mensaje) {
        BloqueCuestionario pendiente = cuestionario.bloquePendiente();
        return new CuestionarioDTO(
                cuestionario.getId(),
                cuestionario.getEstado(),
                cuestionario.getEvaluacion().getPuesto().getNombre(),
                propiedadesCuestionario.instrucciones(),
                pendiente != null ? pendiente.getNumero() : null,
                cuestionario.getBloques().size(),
                cuestionario.getCantidadAccesos(),
                cuestionario.getCantidadMaximaAccesos(),
                cuestionario.getMinutosMaximosResolucion(),
                mensaje);
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj).truncatedTo(ChronoUnit.SECONDS);
    }
}
