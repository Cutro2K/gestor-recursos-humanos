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
import com.deso.api.model.entity.Consultor;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ItemOpcion;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import com.deso.api.model.entity.PreguntaItemOpcionId;
import com.deso.api.model.entity.RegistroAuditoria;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Banco de preguntas: gestión (CU 20), alta (CU 21), modificación (CU 22) y baja lógica (CU 23).
 *
 * <p>Alta y modificación comparten las mismas validaciones ({@link #validarUnicidad},
 * {@link #validarPonderaciones}) y la misma forma de persistir las ponderaciones
 * ({@link #asignarPonderaciones}, por la colección {@code Pregunta.ponderaciones}).
 */
@Service
@Transactional(readOnly = true)
public class GestorPreguntas implements ServicioPreguntas {

    /** CU 21 (TP1, pág. 9): "La sumatoria de puntajes no es exactamente 10". */
    static final BigDecimal SUMA_PONDERACIONES = BigDecimal.TEN;
    static final String MENSAJE_SUMA_PONDERACIONES = "La sumatoria de puntajes no es exactamente 10.";

    private static final String ACCION_BAJA = "BAJA";
    private static final String ENTIDAD_PREGUNTA = "PREGUNTA";

    private final PreguntaDAO preguntaDAO;
    private final FactorDAO factorDAO;
    private final OpcionRespuestaDAO opcionRespuestaDAO;
    private final ConsultorDAO consultorDAO;
    private final AuditoriaDAO auditoriaDAO;

    public GestorPreguntas(
            PreguntaDAO preguntaDAO,
            FactorDAO factorDAO,
            OpcionRespuestaDAO opcionRespuestaDAO,
            ConsultorDAO consultorDAO,
            AuditoriaDAO auditoriaDAO
    ) {
        this.preguntaDAO = preguntaDAO;
        this.factorDAO = factorDAO;
        this.opcionRespuestaDAO = opcionRespuestaDAO;
        this.consultorDAO = consultorDAO;
        this.auditoriaDAO = auditoriaDAO;
    }

    /**
     * CU 21. Los textos solo se recortan (la especificación no pide mayúsculas). El estado
     * (Activa/Inactiva, TP1 CU021) se toma de {@code activa}; si no llega, la pregunta nace activa.
     */
    @Override
    @Transactional
    public PreguntaDTO darDeAlta(PreguntaDTO datos) {
        if (datos.getFactorId() == null) {
            throw new IllegalArgumentException("El factor es obligatorio.");
        }
        Factor factor = factorDAO.buscarPorId(datos.getFactorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El factor especificado no existe."));

        if (Boolean.TRUE.equals(factor.getEliminado())) {
            throw new RecursoActualmenteEliminadoException("No se pueden agregar preguntas a un factor eliminado.");
        }

        OpcionRespuesta opcion = obtenerOpcionVigente(datos.getOpcionRespuestaId());

        String nombre = normalizar(datos.getNombre());
        String enunciado = normalizar(datos.getEnunciado());
        String descripcion = normalizar(datos.getDescripcion());

        validarUnicidad(factor.getId(), nombre, enunciado, null);
        Map<Long, BigDecimal> ponderaciones = validarPonderaciones(opcion, datos.getPonderaciones());

        Pregunta nueva = new Pregunta();
        nueva.setFactor(factor);
        nueva.setOpcionRespuesta(opcion);
        nueva.setNombre(nombre);
        nueva.setEnunciado(enunciado);
        nueva.setDescripcion(descripcion);
        nueva.setActiva(datos.getActiva() == null || datos.getActiva());
        nueva.setEliminada(false);
        asignarPonderaciones(nueva, opcion, ponderaciones);

        return mapearAPreguntaDTO(preguntaDAO.guardar(nueva));
    }

    /**
     * Lista preguntas no eliminadas aplicando filtros dinámicos y paginación (CU 20).
     *
     * @param competenciaId filtro opcional por competencia.
     * @param factorId filtro opcional por factor.
     * @param nombre filtro parcial por nombre.
     * @param enunciado filtro parcial por enunciado.
     * @param activa filtro opcional por estado activo.
     * @param offset desplazamiento inicial.
     * @param cantidad límite de resultados.
     * @return lista paginada de preguntas.
     */
    @Override
    public List<ListadoPreguntaDTO> buscarConFiltros(
            Long competenciaId,
            Long factorId,
            String nombre,
            String enunciado,
            Boolean activa,
            Integer offset,
            Integer cantidad
    ) {
        return preguntaDAO.buscarConFiltros(competenciaId, factorId, nombre, enunciado, activa, offset, cantidad)
                .stream()
                .map(this::mapearAListadoDTO)
                .toList();
    }

    /** Detalle de una pregunta no eliminada, con sus ponderaciones ordenadas por el orden del ítem. */
    @Override
    public PreguntaDTO buscarPorId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("El ID de la pregunta no puede ser nulo.");
        }
        return mapearAPreguntaDTO(obtenerActivaPorId(id));
    }

    /**
     * CU 22. La competencia y el factor quedan fijos: se ignora cualquier {@code factorId} recibido.
     * Los textos solo se recortan, igual que en el alta. El estado (Activa/Inactiva) se aplica si
     * llega {@code activa}; si es {@code null}, se conserva el actual.
     */
    @Override
    @Transactional
    public PreguntaDTO actualizar(PreguntaDTO datos) {
        Pregunta existente = obtenerActivaPorId(datos.getId());

        String nombre = normalizar(datos.getNombre());
        String enunciado = normalizar(datos.getEnunciado());
        String descripcion = normalizar(datos.getDescripcion());

        validarUnicidad(existente.getFactor().getId(), nombre, enunciado, existente);
        OpcionRespuesta opcion = obtenerOpcionVigente(datos.getOpcionRespuestaId());
        Map<Long, BigDecimal> ponderaciones = validarPonderaciones(opcion, datos.getPonderaciones());

        existente.setNombre(nombre);
        existente.setEnunciado(enunciado);
        existente.setDescripcion(descripcion);
        existente.setOpcionRespuesta(opcion);
        if (datos.getActiva() != null) {
            existente.setActiva(datos.getActiva());
        }

        // Se vacía la colección y se sincroniza (flush en guardar) para que los DELETE de
        // pregunta_item_opcion salgan antes que los INSERT: si se conserva un ítem, la PK compuesta
        // (pregunta_id, item_opcion_id) se repite.
        existente.getPonderaciones().clear();
        preguntaDAO.guardar(existente);
        asignarPonderaciones(existente, opcion, ponderaciones);

        return mapearAPreguntaDTO(preguntaDAO.guardar(existente));
    }

    /** CU 23: baja lógica (deja de sortearse en cuestionarios futuros) y registro de auditoría. */
    @Override
    @Transactional
    public void eliminarLogicamente(Long id, Long consultorId) {
        Consultor consultor = consultorDAO.buscarPorId(consultorId)
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión no es válida o venció"));

        Pregunta pregunta = obtenerActivaPorId(id);

        preguntaDAO.eliminarLogicamente(pregunta.getId());

        auditoriaDAO.guardar(new RegistroAuditoria(
                null,
                consultor,
                LocalDateTime.now(),
                ACCION_BAJA,
                ENTIDAD_PREGUNTA,
                pregunta.getId(),
                "Baja lógica de la pregunta " + pregunta.getNombre()
        ));
    }

    private Pregunta obtenerActivaPorId(Long id) {
        Pregunta pregunta = preguntaDAO.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró la pregunta con ID " + id + "."));

        if (Boolean.TRUE.equals(pregunta.getEliminada())) {
            throw new RecursoActualmenteEliminadoException(
                    "La pregunta con ID " + id + " se encuentra eliminada.");
        }
        return pregunta;
    }

    private OpcionRespuesta obtenerOpcionVigente(Long opcionRespuestaId) {
        OpcionRespuesta opcion = opcionRespuestaDAO.buscarPorId(opcionRespuestaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La opción de respuesta especificada no existe."));

        if (Boolean.TRUE.equals(opcion.getEliminada())) {
            throw new RecursoActualmenteEliminadoException("No se puede asignar una opción de respuesta eliminada.");
        }
        return opcion;
    }

    /**
     * Recorta el texto (vacío pasa a {@code null}) sin cambiar mayúsculas ni minúsculas.
     * Único punto de normalización de alta y modificación.
     */
    private String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.strip();
        return recortado.isEmpty() ? null : recortado;
    }

    /**
     * "Pregunta duplicada" (CU 21): nombre y enunciado son únicos dentro del factor, sin distinguir
     * mayúsculas (el DAO compara con lower()). En la modificación no se compara la pregunta consigo misma.
     */
    private void validarUnicidad(Long factorId, String nombre, String enunciado, Pregunta actual) {
        boolean mismoNombre = actual != null && actual.getNombre().equalsIgnoreCase(nombre);
        if (!mismoNombre && preguntaDAO.existePorFactorYNombre(factorId, nombre)) {
            throw new RecursoDuplicadoException("nombre", "Ya existe una pregunta con ese nombre para este factor.");
        }

        boolean mismoEnunciado = actual != null && actual.getEnunciado().equalsIgnoreCase(enunciado);
        if (!mismoEnunciado && preguntaDAO.existePorFactorYEnunciado(factorId, enunciado)) {
            throw new RecursoDuplicadoException("enunciado", "Ya existe una pregunta con ese enunciado para este factor.");
        }
    }

    /**
     * Una ponderación ≥ 0 por cada ítem de la opción de respuesta, sin repetir ítems, y la suma
     * exactamente 10 (CU 21, TP1 pág. 9; DER: "suma por pregunta igual a 10").
     */
    private Map<Long, BigDecimal> validarPonderaciones(OpcionRespuesta opcion, List<PonderacionDTO> ponderaciones) {
        if (ponderaciones == null || ponderaciones.isEmpty()) {
            throw new IllegalArgumentException("Debe informar las ponderaciones para los ítems de la opción de respuesta.");
        }

        Map<Long, BigDecimal> porItem = new HashMap<>();
        BigDecimal suma = BigDecimal.ZERO;
        for (PonderacionDTO p : ponderaciones) {
            if (p.getPonderacion() == null || p.getPonderacion().signum() < 0) {
                throw new IllegalArgumentException("Las ponderaciones deben ser mayores o iguales a 0.");
            }
            if (porItem.put(p.getItemOpcionId(), p.getPonderacion()) != null) {
                throw new IllegalArgumentException("Hay ítems de opción repetidos en las ponderaciones.");
            }
            suma = suma.add(p.getPonderacion());
        }

        boolean coinciden = porItem.size() == opcion.getItems().size()
                && opcion.getItems().stream().allMatch(item -> porItem.containsKey(item.getId()));
        if (!coinciden) {
            throw new IllegalArgumentException(
                    "Debe informar exactamente una ponderación por cada ítem de la opción de respuesta.");
        }

        if (suma.compareTo(SUMA_PONDERACIONES) != 0) {
            throw new IllegalArgumentException(MENSAJE_SUMA_PONDERACIONES);
        }
        return porItem;
    }

    private void asignarPonderaciones(Pregunta pregunta, OpcionRespuesta opcion, Map<Long, BigDecimal> porItem) {
        for (ItemOpcion item : opcion.getItems()) {
            pregunta.getPonderaciones().add(new PreguntaItemOpcion(
                    new PreguntaItemOpcionId(pregunta.getId(), item.getId()),
                    pregunta,
                    item,
                    porItem.get(item.getId())));
        }
    }

    private PreguntaDTO mapearAPreguntaDTO(Pregunta pregunta) {
        List<PonderacionDTO> ponderaciones = pregunta.getPonderaciones().stream()
                .sorted(Comparator.comparing(
                        (PreguntaItemOpcion pio) -> pio.getItemOpcion().getOrden(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(pio -> new PonderacionDTO(pio.getItemOpcion().getId(), pio.getPonderacion()))
                .toList();
        return new PreguntaDTO(
                pregunta.getId(),
                pregunta.getFactor().getCompetencia().getId(),
                pregunta.getFactor().getId(),
                pregunta.getOpcionRespuesta().getId(),
                pregunta.getNombre(),
                pregunta.getEnunciado(),
                pregunta.getDescripcion(),
                pregunta.getActiva(),
                ponderaciones
        );
    }

    private ListadoPreguntaDTO mapearAListadoDTO(Pregunta pregunta) {
        return new ListadoPreguntaDTO(
                pregunta.getId(),
                pregunta.getNombre(),
                pregunta.getEnunciado(),
                pregunta.getFactor().getId(),
                pregunta.getFactor().getNombre(),
                pregunta.getFactor().getCompetencia().getId(),
                pregunta.getFactor().getCompetencia().getNombre(),
                pregunta.getOpcionRespuesta().getId(),
                pregunta.getOpcionRespuesta().getNombre(),
                pregunta.getActiva()
        );
    }
}
