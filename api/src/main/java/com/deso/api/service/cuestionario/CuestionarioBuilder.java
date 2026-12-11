package com.deso.api.service.cuestionario;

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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Patrón <b>Builder</b>: arma paso a paso las preguntas de un cuestionario (CU 26, pasos 2 y 3).
 *
 * <p>Armar un cuestionario implica varias decisiones (de qué modelo congelado se sacan las
 * preguntas, cuántas se sortean por factor, cuántas van por bloque, con qué generador
 * aleatorio) y crear un árbol de objetos: bloques, preguntas y opciones con sus snapshots. El
 * builder separa esa construcción de {@link com.deso.api.service.GestorCuestionario}:
 *
 * <pre>{@code
 * CuestionarioBuilder.para(cuestionario)
 *         .conModelo(evaluacion.getModelo())
 *         .preguntasPorFactor(Factor.PREGUNTAS_POR_FACTOR)
 *         .preguntasPorBloque(cuestionario.getPreguntasPorBloque())
 *         .sorteandoCon(random)
 *         .construir();
 * }</pre>
 *
 * <p>{@link #construir()} sortea las preguntas de cada factor, las mezcla entre factores y
 * competencias y las agrupa en bloques numerados desde 1. Si falla no modifica el cuestionario.
 */
public final class CuestionarioBuilder {

    private final Cuestionario cuestionario;
    private ModeloEvaluacion modelo;
    private int preguntasPorFactor = Factor.PREGUNTAS_POR_FACTOR;
    private int preguntasPorBloque;
    private Random random = new Random();

    private CuestionarioBuilder(Cuestionario cuestionario) {
        this.cuestionario = Objects.requireNonNull(cuestionario, "El cuestionario es obligatorio");
        this.preguntasPorBloque = cuestionario.getPreguntasPorBloque() == null ? 0 : cuestionario.getPreguntasPorBloque();
    }

    /** Empieza a armar las preguntas del cuestionario indicado. */
    public static CuestionarioBuilder para(Cuestionario cuestionario) {
        return new CuestionarioBuilder(cuestionario);
    }

    /** Modelo congelado por el CU 25 del que se sortean las preguntas (puede ser null: sin preguntas). */
    public CuestionarioBuilder conModelo(ModeloEvaluacion modelo) {
        this.modelo = modelo;
        return this;
    }

    /** Cantidad de preguntas que se sortean de cada factor. Por defecto {@link Factor#PREGUNTAS_POR_FACTOR}. */
    public CuestionarioBuilder preguntasPorFactor(int cantidad) {
        this.preguntasPorFactor = positivo(cantidad, "preguntas por factor");
        return this;
    }

    /** Tamaño de cada bloque del wizard. Por defecto, el configurado en el cuestionario. */
    public CuestionarioBuilder preguntasPorBloque(int cantidad) {
        this.preguntasPorBloque = positivo(cantidad, "preguntas por bloque");
        return this;
    }

    /** Generador con el que se sortea y mezcla; con una semilla fija el resultado es reproducible. */
    public CuestionarioBuilder sorteandoCon(Random random) {
        this.random = Objects.requireNonNull(random, "El generador aleatorio es obligatorio");
        return this;
    }

    /**
     * Sortea las preguntas, arma los bloques y los agrega al cuestionario.
     *
     * @return el mismo cuestionario, con sus bloques
     * @throws ReglaNegocioException si el modelo no tiene preguntas para sortear
     * @throws IllegalStateException si el cuestionario ya tenía bloques o no tiene tamaño de bloque
     */
    public Cuestionario construir() {
        if (!cuestionario.getBloques().isEmpty()) {
            throw new IllegalStateException("El cuestionario ya tiene sus preguntas armadas.");
        }
        if (preguntasPorBloque <= 0) {
            throw new IllegalStateException("Falta indicar la cantidad de preguntas por bloque.");
        }

        List<ModeloPregunta> elegidas = sortearPreguntas();
        if (elegidas.isEmpty()) {
            throw new ReglaNegocioException("El modelo de la evaluación no tiene preguntas para armar el cuestionario.");
        }
        Collections.shuffle(elegidas, random);

        for (int inicio = 0; inicio < elegidas.size(); inicio += preguntasPorBloque) {
            List<ModeloPregunta> grupo = elegidas.subList(inicio, Math.min(inicio + preguntasPorBloque, elegidas.size()));
            cuestionario.getBloques().add(crearBloque(inicio / preguntasPorBloque + 1, grupo));
        }
        return cuestionario;
    }

    /** Sortea {@code preguntasPorFactor} preguntas de cada factor (todas si tiene menos). */
    private List<ModeloPregunta> sortearPreguntas() {
        List<ModeloPregunta> elegidas = new ArrayList<>();
        List<ModeloCompetencia> competencias = modelo == null ? List.of() : modelo.getCompetencias();
        for (ModeloCompetencia competencia : competencias) {
            for (ModeloFactor factor : competencia.getFactores()) {
                List<ModeloPregunta> universo = new ArrayList<>(factor.getPreguntas());
                Collections.shuffle(universo, random);
                elegidas.addAll(universo.subList(0, Math.min(preguntasPorFactor, universo.size())));
            }
        }
        return elegidas;
    }

    private BloqueCuestionario crearBloque(int numero, List<ModeloPregunta> preguntas) {
        BloqueCuestionario bloque = new BloqueCuestionario();
        bloque.setCuestionario(cuestionario);
        bloque.setNumero(numero);
        for (int i = 0; i < preguntas.size(); i++) {
            bloque.getPreguntas().add(crearPregunta(bloque, preguntas.get(i), i + 1));
        }
        return bloque;
    }

    /** Copia el enunciado y las opciones del modelo congelado (snapshot) en la pregunta del cuestionario. */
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

    private static int positivo(int valor, String nombre) {
        if (valor <= 0) {
            throw new IllegalArgumentException("La cantidad de " + nombre + " debe ser mayor a 0.");
        }
        return valor;
    }
}
