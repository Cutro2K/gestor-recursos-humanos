package com.deso.api.exception;

import com.deso.api.dto.CompetenciaDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTests {

    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new ControladorDePrueba())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void recursoEnUsoDevuelve409ConErrorResponseDtoYPreservaElMensajeDeNegocio() throws Exception {
        String mensajeEsperado =
                "La opción de respuesta VERDADERO/FALSO está siendo usada en la base de datos y no puede eliminarse.";

        mockMvc.perform(delete("/api/opciones-respuesta/5"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").isNotEmpty())
                .andExpect(jsonPath("$.message").value(mensajeEsperado))
                .andExpect(jsonPath("$.path").value("/api/opciones-respuesta/5"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.erroresValidacion").doesNotExist());
    }

    @Test
    void constraintViolationDevuelve400ConErroresValidacion() throws Exception {
        mockMvc.perform(get("/api/prueba-validacion"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Argumentos no validos"))
                .andExpect(jsonPath("$.path").value("/api/prueba-validacion"))
                .andExpect(jsonPath("$.erroresValidacion.codigo").isNotEmpty());
    }

    @Test
    void constraintViolationSinViolacionesDevuelve400SinNullPointer() throws Exception {
        mockMvc.perform(get("/api/prueba-validacion-sin-violaciones"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Argumentos no validos"))
                .andExpect(jsonPath("$.message").value("Parámetro inválido"))
                .andExpect(jsonPath("$.path").value("/api/prueba-validacion-sin-violaciones"))
                .andExpect(jsonPath("$.erroresValidacion").doesNotExist());
    }

    @RestController
    private static class ControladorDePrueba {

        @DeleteMapping("/api/opciones-respuesta/{id}")
        void eliminar(@PathVariable Long id) {
            throw new RecursoEnUsoException(
                    "La opción de respuesta VERDADERO/FALSO está siendo usada en la base de datos y no puede eliminarse.");
        }

        @GetMapping("/api/prueba-validacion")
        void validar() {
            try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
                Validator validator = factory.getValidator();
                Set<ConstraintViolation<CompetenciaDTO>> violaciones = validator.validate(new CompetenciaDTO());
                throw new ConstraintViolationException(violaciones);
            }
        }

        @GetMapping("/api/prueba-validacion-sin-violaciones")
        void validarSinViolaciones() {
            throw new ConstraintViolationException("Parámetro inválido", null);
        }
    }
}
