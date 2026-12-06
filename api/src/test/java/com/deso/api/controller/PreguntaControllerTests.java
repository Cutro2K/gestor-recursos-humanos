package com.deso.api.controller;

import com.deso.api.dto.PonderacionItemDTO;
import com.deso.api.dto.PreguntaDTO;
import com.deso.api.exception.GlobalExceptionHandler;
import com.deso.api.exception.RecursoDuplicadoException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.security.EmisorTokens;
import com.deso.api.service.GestorAutenticacion;
import com.deso.api.service.GestorPreguntas;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PreguntaControllerTests {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private GestorPreguntas gestorPreguntas;

    @Mock
    private EmisorTokens emisorTokens;

    @InjectMocks
    private PreguntaController preguntaController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(preguntaController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void obtenerPorId_existente_devuelve200() throws Exception {
        PreguntaDTO dto = crearDtoValido();
        when(gestorPreguntas.buscarPorId(100L)).thenReturn(dto);

        mockMvc.perform(get("/api/preguntas/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.nombre").value("PREG 1"));
    }

    @Test
    void obtenerPorId_inexistente_devuelve404() throws Exception {
        when(gestorPreguntas.buscarPorId(999L))
                .thenThrow(new RecursoNoEncontradoException("No se encontró la pregunta con ID 999."));

        mockMvc.perform(get("/api/preguntas/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void modificar_datosValidos_devuelve200() throws Exception {
        PreguntaDTO dto = crearDtoValido();
        when(gestorPreguntas.actualizar(any(PreguntaDTO.class))).thenReturn(dto);

        mockMvc.perform(put("/api/preguntas/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.nombre").value("PREG 1"));
    }

    @Test
    void modificar_nombreDuplicado_devuelve409() throws Exception {
        PreguntaDTO dto = crearDtoValido();
        when(gestorPreguntas.actualizar(any(PreguntaDTO.class)))
                .thenThrow(new RecursoDuplicadoException("nombre", "Ya existe una pregunta con ese nombre."));

        mockMvc.perform(put("/api/preguntas/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erroresValidacion.nombre").exists());
    }

    @Test
    void eliminar_conSesionConsultor_devuelve204() throws Exception {
        when(emisorTokens.leerAccess("token-valido"))
                .thenReturn(Optional.of(new EmisorTokens.DatosAccess(5L, "5", GestorAutenticacion.ROL_CONSULTOR)));

        mockMvc.perform(delete("/api/preguntas/100")
                        .cookie(new Cookie(AuthController.COOKIE_ACCESS, "token-valido")))
                .andExpect(status().isNoContent());

        verify(gestorPreguntas).eliminarLogicamente(100L, 5L);
    }

    @Test
    void eliminar_sinSesion_devuelve401() throws Exception {
        when(emisorTokens.leerAccess(null)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/api/preguntas/100"))
                .andExpect(status().isUnauthorized());
    }

    private PreguntaDTO crearDtoValido() {
        return new PreguntaDTO(
                100L,
                1L,
                2L,
                3L,
                "PREG 1",
                "ENUNCIADO DE PRUEBA",
                "DESCRIPCION",
                true,
                List.of(
                        new PonderacionItemDTO(10L, new BigDecimal("6.00")),
                        new PonderacionItemDTO(11L, new BigDecimal("4.00"))
                )
        );
    }
}