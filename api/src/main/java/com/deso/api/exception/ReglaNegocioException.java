package com.deso.api.exception;

import lombok.Getter;

import java.util.Map;

/**
 * Datos válidos en forma que violan una regla del dominio: cuestionario vencido o cerrado,
 * bloque que no es el pendiente o bloque con preguntas sin responder (CU 26).
 * Se traduce en HTTP 422 Unprocessable Entity, con el detalle por campo si lo hay.
 */
@Getter
public class ReglaNegocioException extends RuntimeException {

    private final Map<String, String> errores;

    public ReglaNegocioException(String message) {
        this(message, null);
    }

    public ReglaNegocioException(String message, Map<String, String> errores) {
        super(message);
        this.errores = errores;
    }
}
