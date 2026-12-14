package com.deso.api.service.ia;

/** El modelo respondió algo que no se puede interpretar como una {@link PreguntaGenerada}. */
public class RespuestaModeloInvalidaException extends RuntimeException {

    public RespuestaModeloInvalidaException(String message, Throwable cause) {
        super(message, cause);
    }
}
