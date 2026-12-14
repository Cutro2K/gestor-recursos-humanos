package com.deso.api.service.ia;

import com.deso.api.exception.GeneracionIaNoDisponibleException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeneradorPreguntasOllamaTests {

    @Test
    void sinOllamaLanzaGeneracionIaNoDisponible() {
        // Puerto 9 (discard): nadie escucha, así que la conexión se rechaza enseguida.
        OllamaChatModel chatModel = OllamaChatModel.builder()
                .ollamaApi(OllamaApi.builder().baseUrl("http://127.0.0.1:9").build())
                .options(OllamaChatOptions.builder().model("qwen3.5:4b").build())
                .retryTemplate(new RetryTemplate(RetryPolicy.builder().maxRetries(0).build()))
                .build();
        GeneradorPreguntasOllama generador = new GeneradorPreguntasOllama(ChatClient.builder(chatModel));
        SolicitudPregunta solicitud = new SolicitudPregunta("Liderazgo", "ACTITUDINAL", null, "Delegación", null,
                "VERDADERO_FALSO", "V/F", List.of("Verdadero", "Falso"), List.of(), List.of(), List.of());

        assertThatThrownBy(() -> generador.generar(solicitud))
                .isInstanceOf(GeneracionIaNoDisponibleException.class)
                .hasMessageContaining("Ollama");
    }
}
