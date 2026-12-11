package com.deso.api.service.puntaje;

import com.deso.api.model.entity.Cuestionario;

/**
 * Patrón <b>Strategy</b>: algoritmo con el que se calculan los puntajes de un cuestionario
 * completado (CU 26, observación 3), que después ordenan el orden de mérito (CU 28).
 *
 * <p>{@link com.deso.api.service.GestorCuestionario} es el contexto: al finalizar el
 * cuestionario le delega el cálculo a la estrategia inyectada sin conocer la fórmula. Cambiar
 * la forma de puntuar (por ejemplo, ponderar competencias) es agregar otra implementación, sin
 * tocar el gestor ni la entidad.
 */
public interface EstrategiaPuntaje {

    /**
     * Calcula los resultados por competencia y factor de las preguntas respondidas y el puntaje
     * total, y los registra en el cuestionario (reemplaza los resultados anteriores).
     */
    void calcular(Cuestionario cuestionario);
}
