package com.deso.api.service;

import com.deso.api.dao.AuditoriaDAO;
import com.deso.api.dao.ConsultorDAO;
import com.deso.api.dao.OpcionRespuestaDAO;
import com.deso.api.dao.PreguntaDAO;
import com.deso.api.dto.PonderacionItemDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.CredencialesInvalidasException;
import com.deso.api.exception.RecursoActualmenteEliminadoException;
import com.deso.api.exception.RecursoDuplicadoException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.model.entity.Consultor;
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

@Service
@Transactional(readOnly = true)
public class GestorPreguntas {

    private static final BigDecimal SUMA_PONDERACIONES = BigDecimal.TEN;
    private static final String ACCION_BAJA = "BAJA";
    private static final String ENTIDAD_PREGUNTA = "PREGUNTA";

    private final PreguntaDAO preguntaDAO;
    private final OpcionRespuestaDAO opcionRespuestaDAO;
    private final ConsultorDAO consultorDAO;
    private final AuditoriaDAO auditoriaDAO;

    public GestorPreguntas(
            PreguntaDAO preguntaDAO,
            OpcionRespuestaDAO opcionRespuestaDAO,
            ConsultorDAO consultorDAO,
            AuditoriaDAO auditoriaDAO) {
        this.preguntaDAO = preguntaDAO;
        this.opcionRespuestaDAO = opcionRespuestaDAO;
        this.consultorDAO = consultorDAO;
        this.auditoriaDAO = auditoriaDAO;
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
        Map<Long, BigDecimal> ponderacionesPorItem = validarPonderaciones(opcion, datos.getPonderaciones());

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
            PreguntaItemOpcion pio = new PreguntaItemOpcion(
                    new PreguntaItemOpcionId(guardada.getId(), item.getId()),
                    guardada,
                    item,
                    valor
            );
            nuevasPonderaciones.add(pio);
        }
        preguntaDAO.guardarPonderaciones(nuevasPonderaciones);

        return mapearADTO(guardada, nuevasPonderaciones);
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

    private Map<Long, BigDecimal> validarPonderaciones(
            OpcionRespuesta opcion,
            List<PonderacionItemDTO> ponderaciones) {

        if (ponderaciones == null || ponderaciones.isEmpty()) {
            throw new IllegalArgumentException("Debe ingresar las ponderaciones para todos los ítems de la opción.");
        }

        Map<Long, BigDecimal> mapa = new HashMap<>();
        BigDecimal suma = BigDecimal.ZERO;

        for (PonderacionItemDTO dto : ponderaciones) {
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

    private PreguntaDTO mapearADTO(Pregunta pregunta, List<PreguntaItemOpcion> ponderaciones) {
        List<PonderacionItemDTO> itemsDTO = ponderaciones.stream()
                .map(pio -> new PonderacionItemDTO(pio.getItemOpcion().getId(), pio.getPonderacion()))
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
                itemsDTO
        );
    }

    public PreguntaDTO buscarPorId(Long id) {
    Pregunta pregunta = obtenerActivaPorId(id);
    List<PreguntaItemOpcion> ponderaciones = preguntaDAO.buscarPonderaciones(List.of(pregunta.getId()));
    return mapearADTO(pregunta, ponderaciones);
}
}