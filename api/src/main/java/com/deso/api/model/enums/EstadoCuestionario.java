package com.deso.api.model.enums;

import com.deso.api.model.entity.Cuestionario;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Estados del cuestionario (CU 25, CU 26) implementados con el patrón <b>State</b>.
 *
 * <p>Cada constante es un estado concreto que define su propio comportamiento: si el candidato
 * todavía puede completarlo, a qué estados puede pasar y a cuál pasa cuando vence su plazo.
 * {@link Cuestionario} es el contexto: guarda el estado actual y le delega estas decisiones, así
 * la regla de los plazos vive en un único lugar y ningún servicio compara estados a mano.
 *
 * <pre>
 * ACTIVO ──aceptar instrucciones──► EN_PROCESO ──último bloque──► COMPLETO
 *    │                                  │
 *    └─vence tiempo activo─► SIN_CONTESTAR   └─vence tiempo de resolución─► INCOMPLETO
 * </pre>
 *
 * <p>COMPLETO, INCOMPLETO y SIN_CONTESTAR son finales: no se abren ni cambian. Se persiste
 * el nombre de la constante ({@code EnumType.STRING}), por lo que no hay cambios de esquema.
 */
public enum EstadoCuestionario {

    /** Generado por el CU 25; el candidato todavía no aceptó las instrucciones. */
    ACTIVO {
        @Override
        public boolean estaAbierto() {
            return true;
        }

        @Override
        public boolean permiteTransicionA(EstadoCuestionario destino) {
            return destino == EN_PROCESO || destino == SIN_CONTESTAR;
        }

        /** CU 26, flujo 1.B: superó el tiempo máximo permitido en estado ACTIVO. */
        @Override
        public Optional<EstadoCuestionario> estadoPorVencimiento(Cuestionario cuestionario, LocalDateTime ahora) {
            boolean vencido = cuestionario.getFechaGeneracion()
                    .plusMinutes(cuestionario.getMinutosMaximosActivo())
                    .isBefore(ahora);
            return vencido ? Optional.of(SIN_CONTESTAR) : Optional.empty();
        }
    },

    /** El candidato aceptó las instrucciones y está respondiendo los bloques. */
    EN_PROCESO {
        @Override
        public boolean estaAbierto() {
            return true;
        }

        @Override
        public boolean permiteTransicionA(EstadoCuestionario destino) {
            return destino == COMPLETO || destino == INCOMPLETO;
        }

        /** CU 26, flujo 1.A y observación (2): desde el inicio pasó más que el tiempo de resolución. */
        @Override
        public Optional<EstadoCuestionario> estadoPorVencimiento(Cuestionario cuestionario, LocalDateTime ahora) {
            boolean vencido = cuestionario.getFechaInicio() != null
                    && cuestionario.getFechaInicio()
                            .plusMinutes(cuestionario.getMinutosMaximosResolucion())
                            .isBefore(ahora);
            return vencido ? Optional.of(INCOMPLETO) : Optional.empty();
        }
    },

    /** Respondió todos los bloques y tiene puntajes calculados. Estado final. */
    COMPLETO,

    /** Venció el tiempo de resolución con bloques sin responder. Estado final. */
    INCOMPLETO,

    /** Venció el tiempo en estado ACTIVO sin que el candidato lo empezara. Estado final. */
    SIN_CONTESTAR;

    /** Indica si el candidato todavía puede ingresar y completar el cuestionario. */
    public boolean estaAbierto() {
        return false;
    }

    /** Transiciones válidas desde este estado. Los estados finales no permiten ninguna. */
    public boolean permiteTransicionA(EstadoCuestionario destino) {
        return false;
    }

    /**
     * Estado al que pasa el cuestionario si venció el plazo de este estado, o vacío si sigue
     * vigente. Los estados finales nunca vencen.
     */
    public Optional<EstadoCuestionario> estadoPorVencimiento(Cuestionario cuestionario, LocalDateTime ahora) {
        return Optional.empty();
    }
}
