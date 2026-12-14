package com.deso.api.exception;

/**
 * El servidor del modelo de lenguaje (Ollama) no respondió o rechazó el pedido, así que no se
 * pudo generar el borrador de una pregunta. La API sigue funcionando: solo falla la generación.
 * Se traduce en una respuesta HTTP 503 Service Unavailable.
 */
public class GeneracionIaNoDisponibleException extends RuntimeException {

    public GeneracionIaNoDisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
