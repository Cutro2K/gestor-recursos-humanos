package com.deso.api.service.puntaje;

import com.deso.api.model.entity.BloqueCuestionario;
import com.deso.api.model.entity.Cuestionario;
import com.deso.api.model.entity.Factor;
import com.deso.api.model.entity.ModeloCompetencia;
import com.deso.api.model.entity.ModeloFactor;
import com.deso.api.model.entity.PreguntaCuestionario;
import com.deso.api.model.entity.ResultadoCompetencia;
import com.deso.api.model.entity.ResultadoFactor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Estrategia concreta de la especificación (CU 26, observación 3), en escala 0 a 10:
 * <ul>
 *   <li>Factor: suma de las ponderaciones de las opciones elegidas dividida la cantidad de
 *       preguntas por factor ({@link Factor#PREGUNTAS_POR_FACTOR}).</li>
 *   <li>Competencia: promedio de los puntajes de sus factores evaluados.</li>
 *   <li>Total: promedio de las competencias.</li>
 * </ul>
 * Todos los valores se redondean a 2 decimales (HALF_UP).
 */
@Component
public class PuntajePromedio implements EstrategiaPuntaje {

    private static final int DECIMALES = 2;

    @Override
    public void calcular(Cuestionario cuestionario) {
        Map<ModeloCompetencia, Map<ModeloFactor, BigDecimal>> sumas = sumarPonderaciones(cuestionario.getBloques());

        List<ResultadoCompetencia> resultados = cuestionario.getResultados();
        resultados.clear();
        BigDecimal sumaCompetencias = BigDecimal.ZERO;
        for (Map.Entry<ModeloCompetencia, Map<ModeloFactor, BigDecimal>> porCompetencia : sumas.entrySet()) {
            ResultadoCompetencia competencia = new ResultadoCompetencia();
            competencia.setCuestionario(cuestionario);
            competencia.setModeloCompetencia(porCompetencia.getKey());
            BigDecimal sumaFactores = BigDecimal.ZERO;
            for (Map.Entry<ModeloFactor, BigDecimal> porFactor : porCompetencia.getValue().entrySet()) {
                ResultadoFactor factor = new ResultadoFactor();
                factor.setResultadoCompetencia(competencia);
                factor.setModeloFactor(porFactor.getKey());
                factor.setPuntajeObtenido(dividir(porFactor.getValue(), Factor.PREGUNTAS_POR_FACTOR));
                competencia.getFactores().add(factor);
                sumaFactores = sumaFactores.add(factor.getPuntajeObtenido());
            }
            competencia.setPuntajeObtenido(dividir(sumaFactores, competencia.getFactores().size()));
            resultados.add(competencia);
            sumaCompetencias = sumaCompetencias.add(competencia.getPuntajeObtenido());
        }
        cuestionario.setPuntajeTotal(resultados.isEmpty()
                ? BigDecimal.ZERO
                : dividir(sumaCompetencias, resultados.size()));
    }

    /** Suma, por competencia y factor, la ponderación de la opción elegida en cada pregunta respondida. */
    private static Map<ModeloCompetencia, Map<ModeloFactor, BigDecimal>> sumarPonderaciones(
            List<BloqueCuestionario> bloques) {
        Map<ModeloCompetencia, Map<ModeloFactor, BigDecimal>> sumas = new LinkedHashMap<>();
        for (BloqueCuestionario bloque : bloques) {
            for (PreguntaCuestionario pregunta : bloque.getPreguntas()) {
                if (pregunta.getRespuesta() == null) {
                    continue;
                }
                ModeloFactor factor = pregunta.getModeloPregunta().getModeloFactor();
                sumas.computeIfAbsent(factor.getModeloCompetencia(), k -> new LinkedHashMap<>())
                        .merge(factor, pregunta.getRespuesta().getOpcionCuestionario().getPonderacionSnapshot(),
                                BigDecimal::add);
            }
        }
        return sumas;
    }

    private static BigDecimal dividir(BigDecimal valor, int divisor) {
        return valor.divide(BigDecimal.valueOf(divisor), DECIMALES, RoundingMode.HALF_UP);
    }
}
