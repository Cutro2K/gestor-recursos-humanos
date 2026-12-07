package com.deso.api.exception;

import lombok.Getter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Excepción lanzada al dar de alta o modificar entidades de catálogo (ej. Factor en CU17/CU18,
 * Competencia en CU13, Puesto o Pregunta) cuando se intenta registrar un valor que ya existe para un
 * atributo único (como código, nombre o número de orden dentro de una competencia).
 * Se traduce en una respuesta HTTP 409 Conflict.
 */
@Getter
public class RecursoDuplicadoException extends RuntimeException {

    private final String campo;

    /** Mensaje por campo en conflicto; vacío si el error no se asocia a un campo. */
    private final Map<String, String> errores;

    public RecursoDuplicadoException(String message) {
        super(message);
        this.campo = null;
        this.errores = Map.of();
    }

    public RecursoDuplicadoException(String campo, String message) {
        super(message);
        this.campo = campo;
        this.errores = campo == null || campo.isBlank() ? Map.of() : Map.of(campo, message);
    }

    /**
     * Varios campos en conflicto a la vez (ej. código y nombre del puesto en CU 09, flujo 2.B).
     */
    public RecursoDuplicadoException(Map<String, String> errores) {
        super(String.join(" ", errores.values()));
        if (errores.isEmpty()) {
            throw new IllegalArgumentException("Debe indicarse al menos un campo en conflicto.");
        }
        this.errores = Collections.unmodifiableMap(new LinkedHashMap<>(errores));
        this.campo = errores.keySet().iterator().next();
    }
}
