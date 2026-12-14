package com.deso.api.service.ia;

import com.deso.api.dao.FactorDAO;
import com.deso.api.dao.OpcionRespuestaDAO;
import com.deso.api.dao.PreguntaDAO;
import com.deso.api.dto.PonderacionDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.RecursoActualmenteEliminadoException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.exception.ReglaNegocioException;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ItemOpcion;
import com.deso.api.model.entity.OpcionRespuesta;
import com.deso.api.model.entity.Pregunta;
import com.deso.api.model.entity.PreguntaItemOpcion;
import com.deso.api.service.ServicioGeneracionPreguntas;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Genera el borrador de una pregunta del banco con un modelo de lenguaje.
 *
 * <p>El borrador no se guarda: se devuelve como {@link PreguntaDTO} para que el consultor lo
 * revise y lo dé de alta con el CU 21, que vuelve a validar todo. Antes de devolverlo se aplican
 * las mismas reglas del alta y, si el modelo no las cumple, se le pide otra propuesta indicando
 * los motivos (hasta {@code ia.preguntas.intentos} veces):
 * <ul>
 *   <li>nombre y enunciado obligatorios, de hasta 50 y 255 caracteres; descripción de hasta 200;</li>
 *   <li>nombre y enunciado sin repetir dentro del factor;</li>
 *   <li>una ponderación ≥ 0 por cada ítem de la opción de respuesta.</li>
 * </ul>
 * Las ponderaciones se escalan para que sumen exactamente 10 (CU 21): el modelo decide cuánto
 * vale cada ítem respecto de los demás y la cuenta la hace el backend, porque un modelo chico
 * suele equivocarse en la suma.
 */
@Service
@Transactional(readOnly = true)
public class GestorGeneracionPreguntas implements ServicioGeneracionPreguntas {

    static final int LARGO_NOMBRE = 50;
    static final int LARGO_ENUNCIADO = 255;
    static final int LARGO_DESCRIPCION = 200;
    static final BigDecimal SUMA_PONDERACIONES = BigDecimal.TEN;

    /** Ejemplos del banco que se pasan al modelo y preguntas existentes que se le muestran. */
    static final int MAX_EJEMPLOS = 4;
    static final int MAX_EXISTENTES = 30;
    private static final int MAX_BANCO = 200;

    private final GeneradorPreguntas generador;
    private final FactorDAO factorDAO;
    private final OpcionRespuestaDAO opcionRespuestaDAO;
    private final PreguntaDAO preguntaDAO;
    private final int intentos;

    public GestorGeneracionPreguntas(
            GeneradorPreguntas generador,
            FactorDAO factorDAO,
            OpcionRespuestaDAO opcionRespuestaDAO,
            PreguntaDAO preguntaDAO,
            @Value("${ia.preguntas.intentos:3}") int intentos) {
        this.generador = generador;
        this.factorDAO = factorDAO;
        this.opcionRespuestaDAO = opcionRespuestaDAO;
        this.preguntaDAO = preguntaDAO;
        this.intentos = Math.max(1, intentos);
    }

    /**
     * Genera una pregunta para el factor, que se responde con la opción de respuesta indicada.
     *
     * @throws RecursoNoEncontradoException         si el factor o la opción no existen
     * @throws RecursoActualmenteEliminadoException si el factor o la opción están eliminados
     * @throws ReglaNegocioException                si la opción no tiene ítems o el modelo no
     *                                              generó una pregunta válida en ningún intento
     */
    @Override
    public PreguntaDTO generarBorrador(Long factorId, Long opcionRespuestaId) {
        Factor factor = obtenerFactorVigente(factorId);
        OpcionRespuesta opcion = obtenerOpcionVigente(opcionRespuestaId);
        List<ItemOpcion> items = opcion.getItems().stream()
                .sorted(Comparator.comparing(ItemOpcion::getOrden))
                .toList();
        if (items.isEmpty()) {
            throw new ReglaNegocioException("La opción de respuesta no tiene ítems para ponderar.");
        }

        SolicitudPregunta solicitud = armarSolicitud(factor, opcion, items);
        List<String> errores = List.of();
        for (int intento = 1; intento <= intentos; intento++) {
            SolicitudPregunta pedido = errores.isEmpty() ? solicitud : solicitud.reintentoPor(errores);
            Borrador borrador;
            try {
                borrador = revisar(generador.generar(pedido), factor, opcion, items);
            } catch (RespuestaModeloInvalidaException e) {
                borrador = Borrador.rechazado(List.of("La respuesta no tenía el formato JSON pedido."));
            }
            if (borrador.errores().isEmpty()) {
                return borrador.pregunta();
            }
            errores = borrador.errores();
        }

        Map<String, String> detalle = new LinkedHashMap<>();
        for (int i = 0; i < errores.size(); i++) {
            detalle.put("error" + (i + 1), errores.get(i));
        }
        throw new ReglaNegocioException(
                "El modelo no generó una pregunta válida en " + intentos + " intentos.", detalle);
    }

    private SolicitudPregunta armarSolicitud(Factor factor, OpcionRespuesta opcion, List<ItemOpcion> items) {
        List<Pregunta> delFactor = preguntaDAO.buscarConFiltros(
                null, factor.getId(), null, null, null, 0, MAX_EXISTENTES);

        // Ejemplos: preguntas activas con la misma opción de respuesta y ponderaciones que sumen 10;
        // primero las del mismo factor, después las de otros factores.
        List<SolicitudPregunta.Ejemplo> ejemplos = preguntaDAO.buscarConFiltros(
                        null, null, null, null, true, 0, MAX_BANCO).stream()
                .filter(p -> Objects.equals(p.getOpcionRespuesta().getId(), opcion.getId()))
                .filter(p -> sumaPonderaciones(p).compareTo(SUMA_PONDERACIONES) == 0)
                .sorted(Comparator.comparing((Pregunta p) -> !Objects.equals(p.getFactor().getId(), factor.getId())))
                .limit(MAX_EJEMPLOS)
                .map(GestorGeneracionPreguntas::ejemplo)
                .toList();

        return new SolicitudPregunta(
                factor.getCompetencia().getNombre(),
                factor.getCompetencia().getTipo().name(),
                factor.getCompetencia().getDescripcion(),
                factor.getNombre(),
                factor.getDescripcion(),
                opcion.getNombre(),
                opcion.getDescripcion(),
                items.stream().map(ItemOpcion::getDescripcion).toList(),
                ejemplos,
                delFactor.stream().map(Pregunta::getEnunciado).toList(),
                List.of());
    }

    /** Aplica las reglas del alta a la propuesta del modelo y, si las cumple, arma el borrador. */
    private Borrador revisar(PreguntaGenerada generada, Factor factor, OpcionRespuesta opcion, List<ItemOpcion> items) {
        List<String> errores = new ArrayList<>();
        String nombre = recortar(generada.nombre());
        String enunciado = recortar(generada.enunciado());
        String descripcion = recortar(generada.descripcion());

        validarTexto(errores, "nombre", nombre, LARGO_NOMBRE, true);
        validarTexto(errores, "enunciado", enunciado, LARGO_ENUNCIADO, true);
        validarTexto(errores, "descripcion", descripcion, LARGO_DESCRIPCION, false);
        if (nombre != null && preguntaDAO.existePorFactorYNombre(factor.getId(), nombre)) {
            errores.add("Ya existe una pregunta llamada \"" + nombre + "\" en el factor: usá otro nombre.");
        }
        if (enunciado != null && preguntaDAO.existePorFactorYEnunciado(factor.getId(), enunciado)) {
            errores.add("El enunciado repite una pregunta que ya existe en el factor.");
        }

        Map<Long, BigDecimal> ponderaciones = ponderacionesPorItem(errores, generada.ponderaciones(), items);
        if (!errores.isEmpty()) {
            return Borrador.rechazado(errores);
        }

        List<PonderacionDTO> escaladas = escalarADiez(ponderaciones);
        return new Borrador(new PreguntaDTO(
                null,
                factor.getCompetencia().getId(),
                factor.getId(),
                opcion.getId(),
                nombre,
                enunciado,
                descripcion,
                true,
                escaladas), List.of());
    }

    /** Asocia cada ítem con el puntaje propuesto (comparando descripciones sin mayúsculas ni espacios). */
    private static Map<Long, BigDecimal> ponderacionesPorItem(
            List<String> errores, Map<String, BigDecimal> propuestas, List<ItemOpcion> items) {
        Map<String, BigDecimal> porClave = new LinkedHashMap<>();
        if (propuestas != null) {
            propuestas.forEach((item, valor) -> porClave.put(clave(item), valor));
        }

        Map<Long, BigDecimal> resultado = new LinkedHashMap<>();
        BigDecimal suma = BigDecimal.ZERO;
        for (ItemOpcion item : items) {
            BigDecimal valor = porClave.get(clave(item.getDescripcion()));
            if (valor == null) {
                errores.add("Falta la ponderación del ítem \"" + item.getDescripcion() + "\".");
            } else if (valor.signum() < 0) {
                errores.add("La ponderación del ítem \"" + item.getDescripcion() + "\" no puede ser negativa.");
            } else {
                resultado.put(item.getId(), valor);
                suma = suma.add(valor);
            }
        }
        if (resultado.size() == items.size() && suma.signum() == 0) {
            errores.add("Todas las ponderaciones son 0: el ítem correcto o el mejor nivel debe recibir puntos.");
        }
        return resultado;
    }

    /**
     * Escala las ponderaciones para que sumen exactamente 10, con dos decimales. El redondeo que
     * sobra o falta se suma al ítem de mayor puntaje.
     */
    static List<PonderacionDTO> escalarADiez(Map<Long, BigDecimal> ponderaciones) {
        BigDecimal suma = ponderaciones.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<Long, BigDecimal> escaladas = new LinkedHashMap<>();
        ponderaciones.forEach((item, valor) -> escaladas.put(item,
                valor.multiply(SUMA_PONDERACIONES).divide(suma, 2, RoundingMode.HALF_UP)));

        BigDecimal diferencia = SUMA_PONDERACIONES.subtract(
                escaladas.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        if (diferencia.signum() != 0) {
            Long mayor = ponderaciones.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
            escaladas.merge(mayor, diferencia, BigDecimal::add);
        }
        return escaladas.entrySet().stream()
                .map(e -> new PonderacionDTO(e.getKey(), e.getValue()))
                .toList();
    }

    private static void validarTexto(List<String> errores, String campo, String valor, int largo, boolean obligatorio) {
        if (valor == null) {
            if (obligatorio) {
                errores.add("Falta el " + campo + ".");
            }
        } else if (valor.length() > largo) {
            errores.add("El " + campo + " tiene " + valor.length() + " caracteres y el máximo es " + largo + ".");
        }
    }

    private Factor obtenerFactorVigente(Long factorId) {
        Factor factor = factorDAO.buscarPorId(factorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El factor especificado no existe."));
        if (Boolean.TRUE.equals(factor.getEliminado())) {
            throw new RecursoActualmenteEliminadoException("No se pueden agregar preguntas a un factor eliminado.");
        }
        return factor;
    }

    private OpcionRespuesta obtenerOpcionVigente(Long opcionRespuestaId) {
        OpcionRespuesta opcion = opcionRespuestaDAO.buscarPorId(opcionRespuestaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La opción de respuesta especificada no existe."));
        if (Boolean.TRUE.equals(opcion.getEliminada())) {
            throw new RecursoActualmenteEliminadoException("No se puede asignar una opción de respuesta eliminada.");
        }
        return opcion;
    }

    private static SolicitudPregunta.Ejemplo ejemplo(Pregunta pregunta) {
        Map<String, BigDecimal> ponderaciones = pregunta.getPonderaciones().stream()
                .sorted(Comparator.comparing((PreguntaItemOpcion pio) -> pio.getItemOpcion().getOrden()))
                .collect(Collectors.toMap(
                        pio -> pio.getItemOpcion().getDescripcion(),
                        PreguntaItemOpcion::getPonderacion,
                        (a, b) -> a,
                        LinkedHashMap::new));
        return new SolicitudPregunta.Ejemplo(pregunta.getFactor().getNombre(), pregunta.getNombre(),
                pregunta.getEnunciado(), pregunta.getDescripcion(), ponderaciones);
    }

    private static BigDecimal sumaPonderaciones(Pregunta pregunta) {
        return pregunta.getPonderaciones().stream()
                .map(PreguntaItemOpcion::getPonderacion)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String recortar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.strip();
        return recortado.isEmpty() ? null : recortado;
    }

    private static String clave(String item) {
        return item == null ? "" : item.strip().toLowerCase(Locale.ROOT);
    }

    /** Resultado de revisar una propuesta: la pregunta si es válida, o los motivos del rechazo. */
    private record Borrador(PreguntaDTO pregunta, List<String> errores) {

        static Borrador rechazado(List<String> errores) {
            return new Borrador(null, errores);
        }
    }
}
