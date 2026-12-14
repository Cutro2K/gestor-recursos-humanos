package com.deso.api.exception;

/**
 * El usuario está autenticado pero no puede usar el recurso: por ejemplo, un consultor que
 * intenta completar un cuestionario o un candidato que pide el cuestionario de otro (CU 26).
 * Se traduce en HTTP 403 Forbidden.
 */
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException(String message) {
        super(message);
    }
}
