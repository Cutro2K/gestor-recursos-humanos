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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class GestorPreguntas {

    private static final BigDecimal SUMA_PONDERACIONES = BigDecimal.TEN;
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

    @Transactional
    public PreguntaDTO darDeAlta(PreguntaDTO datos) {
        // 1. Validar existencia y estado del factor padre
        Factor factor = factorDAO.buscarPorId(datos.getFactorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El factor especificado no existe."));

        if (Boolean.TRUE.equals(factor.getEliminado())) {
            throw new RecursoActualmenteEliminadoException("No se pueden agregar preguntas a un factor eliminado.");
        }

        // 2. Validar existencia y estado de la opción de respuesta
        OpcionRespuesta opcionRespuesta = opcionRespuestaDAO.buscarPorId(datos.getOpcionRespuestaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La opción de respuesta especificada no existe."));

        if (Boolean.TRUE.equals(opcionRespuesta.getEliminada())) {
            throw new RecursoActualmenteEliminadoException("No se puede asignar una opción de respuesta eliminada.");
        }

        // 3. Normalizar y validar unicidad dentro del factor (UQ en DER)
        String nombre = datos.getNombre().strip();
        String enunciado = datos.getEnunciado().strip();
        String descripcion = normalizarTexto(datos.getDescripcion());

        if (preguntaDAO.existePorFactorYNombre(factor.getId(), nombre)) {
            throw new RecursoDuplicadoException("nombre", "Ya existe una pregunta con ese nombre para este factor.");
        }

        if (preguntaDAO.existePorFactorYEnunciado(factor.getId(), enunciado)) {
            throw new RecursoDuplicadoException("enunciado", "Ya existe una pregunta con ese enunciado para este factor.");
        }

        // 4. Validar ponderaciones contra los ítems de la opción de respuesta
        Map<Long, ItemOpcion> itemsPorId = opcionRespuesta.getItems().stream()
                .collect(Collectors.toMap(ItemOpcion::getId, Function.identity()));

        validarPonderaciones(datos.getPonderaciones(), itemsPorId);

        // 5. Mapear y persistir la entidad
        Pregunta nuevaPregunta = new Pregunta();
        nuevaPregunta.setFactor(factor);
        nuevaPregunta.setOpcionRespuesta(opcionRespuesta);
        nuevaPregunta.setNombre(nombre);
        nuevaPregunta.setEnunciado(enunciado);
        nuevaPregunta.setDescripcion(descripcion);
        nuevaPregunta.setActiva(true);
        nuevaPregunta.setEliminada(false);

        for (PonderacionDTO p : datos.getPonderaciones()) {
            ItemOpcion item = itemsPorId.get(p.getItemOpcionId());
            PreguntaItemOpcion ponderacion = new PreguntaItemOpcion();
            ponderacion.setId(new PreguntaItemOpcionId(null, item.getId()));
            ponderacion.setPregunta(nuevaPregunta);
            ponderacion.setItemOpcion(item);
            ponderacion.setPonderacion(p.getPonderacion());
            nuevaPregunta.getPonderaciones().add(ponderacion);
        }

        Pregunta guardada = preguntaDAO.guardar(nuevaPregunta);
        return mapearAPreguntaDTO(guardada, datos.getPonderaciones());
    }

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

    public PreguntaDTO buscarPorId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("El ID de la pregunta no puede ser nulo.");
        }

        Pregunta pregunta = obtenerActivaPorId(id);
        List<PonderacionDTO> ponderaciones = preguntaDAO.buscarPonderaciones(List.of(pregunta.getId())).stream()
                .map(pio -> new PonderacionDTO(pio.getItemOpcion().getId(), pio.getPonderacion()))
                .toList();
        return mapearAPreguntaDTO(pregunta, ponderaciones);
    }

    @Transactional
    public PreguntaDTO actualizar(PreguntaDTO datos) {
        Pregunta existente = obtenerActivaPorId(datos.getId());

        // CU 22: los datos literales se guardan siempre en mayúsculas
        String nombreNuevo = datos.getNombre().strip().toUpperCase(Locale.ROOT);
        String enunciadoNuevo = datos.getEnunciado().strip().toUpperCase(Locale.ROOT);
        String descripcionNueva = (datos.getDescripcion() != null && !datos.getDescripcion().isBlank())
                ? datos.getDescripcion().strip().toUpperCase(Locale.ROOT)
                : null;

        Long factorId = existente.getFactor().getId();

        // Validar unicidad de nombre y enunciado dentro del mismo factor (Flujo 2.C)
        if (!existente.getNombre().equalsIgnoreCase(nombreNuevo)
                && preguntaDAO.existePorFactorYNombre(factorId, nombreNuevo)) {
            throw new RecursoDuplicadoException("nombre", "Ya existe una pregunta con ese nombre para este factor.");
        }

        if (!existente.getEnunciado().equalsIgnoreCase(enunciadoNuevo)
                && preguntaDAO.existePorFactorYEnunciado(factorId, enunciadoNuevo)) {
            throw new RecursoDuplicadoException("enunciado", "Ya existe una pregunta con ese enunciado para este factor.");
        }

        // Validar opción de respuesta seleccionada
        OpcionRespuesta opcion = opcionRespuestaDAO.buscarPorId(datos.getOpcionRespuestaId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró la opción de respuesta con ID " + datos.getOpcionRespuestaId() + "."));

        if (Boolean.TRUE.equals(opcion.getEliminada())) {
            throw new RecursoActualmenteEliminadoException(
                    "La opción de respuesta con ID " + datos.getOpcionRespuestaId() + " se encuentra eliminada.");
        }

        // Validar ponderaciones (todas >= 0, coinciden con los ítems de la opción y suman 10)
        Map<Long, BigDecimal> ponderacionesPorItem = validarPonderacionesModificacion(opcion, datos.getPonderaciones());

        // Actualizar la pregunta (Competencia y Factor son de solo lectura en CU 22)
        existente.setNombre(nombreNuevo);
        existente.setEnunciado(enunciadoNuevo);
        existente.setDescripcion(descripcionNueva);
        existente.setOpcionRespuesta(opcion);

        Pregunta guardada = preguntaDAO.guardar(existente);

        // Reemplazar ponderaciones en pregunta_item_opcion
        preguntaDAO.eliminarPonderacionesPorPregunta(guardada.getId());

        List<PreguntaItemOpcion> nuevasPonderaciones = new ArrayList<>();
        for (ItemOpcion item : opcion.getItems()) {
            BigDecimal valor = ponderacionesPorItem.get(item.getId());
            nuevasPonderaciones.add(new PreguntaItemOpcion(
                    new PreguntaItemOpcionId(guardada.getId(), item.getId()), guardada, item, valor));
        }
        preguntaDAO.guardarPonderaciones(nuevasPonderaciones);

        List<PonderacionDTO> ponderacionesDTO = nuevasPonderaciones.stream()
                .map(pio -> new PonderacionDTO(pio.getItemOpcion().getId(), pio.getPonderacion()))
                .toList();
        return mapearAPreguntaDTO(guardada, ponderacionesDTO);
    }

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

    private Map<Long, BigDecimal> validarPonderacionesModificacion(
            OpcionRespuesta opcion,
            List<PonderacionDTO> ponderaciones) {

        if (ponderaciones == null || ponderaciones.isEmpty()) {
            throw new IllegalArgumentException("Debe ingresar las ponderaciones para todos los ítems de la opción.");
        }

        Map<Long, BigDecimal> mapa = new HashMap<>();
        BigDecimal suma = BigDecimal.ZERO;

        for (PonderacionDTO dto : ponderaciones) {
            if (dto.getPonderacion() == null || dto.getPonderacion().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Las ponderaciones deben ser mayores o iguales a 0.");
            }
            if (mapa.put(dto.getItemOpcionId(), dto.getPonderacion()) != null) {
                throw new IllegalArgumentException("No puede repetir el mismo ítem de opción en las ponderaciones.");
            }
            suma = suma.add(dto.getPonderacion());
        }

        boolean coincidenTodos = mapa.size() == opcion.getItems().size()
                && opcion.getItems().stream().allMatch(i -> mapa.containsKey(i.getId()));
        if (!coincidenTodos) {
            throw new IllegalArgumentException(
                    "Las ponderaciones deben corresponder exactamente a los ítems de la opción de respuesta seleccionada.");
        }

        if (suma.compareTo(SUMA_PONDERACIONES) != 0) {
            throw new IllegalArgumentException("Las ponderaciones de las opciones de respuesta deben sumar exactamente 10 puntos.");
        }

        return mapa;
    }

    private void validarPonderaciones(List<PonderacionDTO> ponderaciones, Map<Long, ItemOpcion> itemsValidos) {
        if (ponderaciones == null || ponderaciones.isEmpty()) {
            throw new IllegalArgumentException("Debe informar las ponderaciones para los ítems de la opción de respuesta.");
        }

        Set<Long> idsRecibidos = ponderaciones.stream()
                .map(PonderacionDTO::getItemOpcionId)
                .collect(Collectors.toSet());

        if (idsRecibidos.size() != ponderaciones.size()) {
            throw new IllegalArgumentException("Hay ítems de opción repetidos en las ponderaciones.");
        }

        if (!idsRecibidos.equals(itemsValidos.keySet())) {
            throw new IllegalArgumentException("Debe informar exactamente una ponderación por cada ítem de la opción de respuesta.");
        }
    }

    private String normalizarTexto(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.strip();
        return recortado.isEmpty() ? null : recortado;
    }

    private PreguntaDTO mapearAPreguntaDTO(Pregunta pregunta, List<PonderacionDTO> ponderaciones) {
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
