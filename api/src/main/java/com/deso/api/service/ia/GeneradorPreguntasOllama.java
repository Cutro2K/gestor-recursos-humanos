package com.deso.api.service.ia;

import com.deso.api.exception.GeneracionIaNoDisponibleException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.util.json.JsonParser;
import org.springframework.stereotype.Component;

/**
 * Genera preguntas con un modelo local servido por Ollama, a través de Spring AI.
 *
 * <p>El modelo y la URL se configuran con {@code spring.ai.ollama.*} (variables {@code IA_MODELO}
 * y {@code OLLAMA_URL}). En cada llamada:
 * <ul>
 *   <li>se desactiva el modo de razonamiento: es texto corto con formato fijo y razonar solo
 *       suma tiempo;</li>
 *   <li>se pasa el esquema JSON de {@link PromptPreguntas#esquema} como formato estructurado, así
 *       el modelo solo puede devolver un JSON con esos campos.</li>
 * </ul>
 * Si Ollama no responde o no tiene el modelo, lanza {@link GeneracionIaNoDisponibleException}
 * (HTTP 503).
 */
@Component
public class GeneradorPreguntasOllama implements GeneradorPreguntas {

    private final ChatClient chatClient;

    public GeneradorPreguntasOllama(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    @Override
    public PreguntaGenerada generar(SolicitudPregunta solicitud) {
        String json;
        try {
            json = chatClient.prompt()
                    .messages(new SystemMessage(PromptPreguntas.SISTEMA), new UserMessage(PromptPreguntas.usuario(solicitud)))
                    .options(OllamaChatOptions.builder()
                            .disableThinking()
                            .format(PromptPreguntas.esquema(solicitud.items())))
                    .call()
                    .content();
        } catch (RuntimeException e) {
            // Ollama apagado, inaccesible o sin el modelo descargado: no es un error del pedido.
            throw new GeneracionIaNoDisponibleException(
                    "No se pudo conectar con el modelo de lenguaje. Verifique que Ollama esté en ejecución y tenga el modelo descargado.", e);
        }
        try {
            return JsonParser.fromJson(json, PreguntaGenerada.class);
        } catch (RuntimeException e) {
            throw new RespuestaModeloInvalidaException("La respuesta del modelo no es una pregunta válida: " + json, e);
        }
    }
}
