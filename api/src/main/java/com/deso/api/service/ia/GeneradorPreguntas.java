package com.deso.api.service.ia;

/**
 * Redacta una pregunta del banco a partir de su contexto. Lo implementa un modelo de lenguaje
 * ({@link GeneradorPreguntasOllama}); los tests usan implementaciones falsas.
 *
 * <p>No valida nada: las reglas del dominio (largos, duplicados, suma de ponderaciones) las
 * aplica {@link GestorGeneracionPreguntas} sobre lo que devuelve.
 */
public interface GeneradorPreguntas {

    PreguntaGenerada generar(SolicitudPregunta solicitud);
}
