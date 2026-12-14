package com.deso.api.exception;

import com.deso.api.dto.ErrorResponseDTO;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import lombok.extern.slf4j.Slf4j;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/*
    GlobalExceptionHandler: 
         Se encarga de hacer catch de las excepciones en cualquier parte del codigo y centralizar el formateo
        de los errores a un DTO común llamado ErrorResponseDTO, donde cada una de los ExceptionHandler internos
        devolveran una entidad de respuesta http de la clase ResponseEntity.

    -> El objetivo principal de formatear las excepciones hacia el frontend es facilitar el rastreo de errores.
*/
@Slf4j  // Anotación para utilzar la log function de la lombok
@RestControllerAdvice 
public class GlobalExceptionHandler {

	@ExceptionHandler(FormatoCsvException.class)
	public ResponseEntity<ErrorResponseDTO> handleFormatoCsv(FormatoCsvException ex, HttpServletRequest request) {
		return respuestaError(HttpStatus.BAD_REQUEST, "CSV inválido", ex.getMessage(), request);
	}

	@ExceptionHandler(MissingServletRequestPartException.class)
	public ResponseEntity<ErrorResponseDTO> handleArchivoFaltante(
			MissingServletRequestPartException ex, HttpServletRequest request) {

		return respuestaError(HttpStatus.BAD_REQUEST, "Archivo faltante",
				"Debe enviar el archivo en el campo multipart '" + ex.getRequestPartName() + "'.", request);
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ErrorResponseDTO> handleArchivoGrande(
			MaxUploadSizeExceededException ex, HttpServletRequest request) {

		return respuestaError(HttpStatus.CONTENT_TOO_LARGE, "Carga demasiado grande",
				"El archivo o la petición supera el tamaño máximo permitido.", request);
	}

	@ExceptionHandler(MultipartException.class)
	public ResponseEntity<ErrorResponseDTO> handleMultipart(MultipartException ex, HttpServletRequest request) {
		return respuestaError(HttpStatus.BAD_REQUEST, "Carga inválida",
				"No se pudo interpretar la carga multipart. Enviá un archivo en el campo 'archivo'.", request);
	}

	@ExceptionHandler(HandlerMethodValidationException.class)
	public ResponseEntity<ErrorResponseDTO> handleParametrosInvalidos(
			HandlerMethodValidationException ex, HttpServletRequest request) {

		Map<String, String> errores = new HashMap<>();

		ex.getParameterValidationResults().forEach(resultado -> {
			String parametro = resultado.getMethodParameter().getParameterName();

			resultado.getResolvableErrors().forEach(error -> errores.put(parametro, error.getDefaultMessage()));
		});

		ErrorResponseDTO respuesta = new ErrorResponseDTO(
				LocalDateTime.now(), ex.getStatusCode().value(), "Parámetros inválidos",
				"Revisá los parámetros de la consulta.", request.getRequestURI(), errores);

		return ResponseEntity.status(ex.getStatusCode()).contentType(MediaType.APPLICATION_JSON).body(respuesta);
	}

	@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
	public ResponseEntity<ErrorResponseDTO> handleContentType(
			HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {

		return respuestaError(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de contenido no admitido",
				"El Content-Type enviado no es compatible con este endpoint.", request);
	}

	@ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
	public ResponseEntity<ErrorResponseDTO> handleAccept(
			HttpMediaTypeNotAcceptableException ex, HttpServletRequest request) {

		return respuestaError(HttpStatus.NOT_ACCEPTABLE, "Formato de respuesta no admitido",
				"El formato solicitado en Accept no es compatible con este endpoint.", request);
	}

	private ResponseEntity<ErrorResponseDTO> respuestaError(
			HttpStatus estado, String titulo, String mensaje, HttpServletRequest request) {

		ErrorResponseDTO respuesta = new ErrorResponseDTO(estado.value(), titulo, mensaje, request.getRequestURI());

		return ResponseEntity.status(estado).contentType(MediaType.APPLICATION_JSON).body(respuesta);
	}

    // 1. Validaciones de DTOs (@Valid) -> 400 Bad Request
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDTO> handleNotValidArguments(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errores = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errores.put(error.getField(), error.getDefaultMessage());
        }
        ErrorResponseDTO errorDto = new ErrorResponseDTO(
            LocalDateTime.now(),
            HttpStatus.BAD_REQUEST.value(),
            "Argumentos no validos",
            "Los datos enviados contienen errores en uno o más campos",
            request.getRequestURI(),
            errores
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorDto);
    }

    // 1b. Validaciones de parámetros o métodos (@Validated en servicios) -> 400 Bad Request
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponseDTO> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> errores = new HashMap<>();
        if (ex.getConstraintViolations() != null) {
            for (ConstraintViolation<?> violacion : ex.getConstraintViolations()) {
                if (violacion == null) {
                    continue;
                }
                String campo = "parametro";
                if (violacion.getPropertyPath() != null) {
                    for (Path.Node nodo : violacion.getPropertyPath()) {
                        if (nodo.getName() != null && !nodo.getName().isBlank()) {
                            campo = nodo.getName();
                        }
                    }
                }
                errores.put(campo, violacion.getMessage());
            }
        }
        String mensaje = errores.isEmpty() && ex.getMessage() != null && !ex.getMessage().isBlank()
                ? ex.getMessage()
                : "Los datos enviados contienen errores en uno o más campos";
        ErrorResponseDTO errorDto = new ErrorResponseDTO(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Argumentos no validos",
                mensaje,
                request.getRequestURI(),
                errores.isEmpty() ? null : errores
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(errorDto);
    }

    // 2. JSON mal formado o tipos incompatibles en el body -> 400 Bad Request
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponseDTO> handleMalformedJson(HttpMessageNotReadableException ex, HttpServletRequest request) {
        ErrorResponseDTO error = new ErrorResponseDTO(
            HttpStatus.BAD_REQUEST.value(),
            "Petición Inválida",
            "El cuerpo de la petición (JSON) está mal formado o contiene tipos de datos incompatibles",
            request.getRequestURI()
        );
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    // 3. Parámetro de URL con tipo erroneo (ej: /puestos/abc en vez de /puestos/1) -> 400 Bad Request
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponseDTO> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String mensaje = String.format(
            "El parámetro '%s' con valor '%s' no es válido. Se esperaba un valor de tipo '%s'",
            ex.getName(), 
            ex.getValue(), 
            ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "desconocido"
        );
        
        ErrorResponseDTO error = new ErrorResponseDTO(
            HttpStatus.BAD_REQUEST.value(),
            "Parámetro Inválido",
            mensaje,
            request.getRequestURI()
        );
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    // 4. Violación de restricciones de base de datos (UNIQUE / FK) -> 409 Conflict
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponseDTO> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Violación de integridad de datos en {}: {}", request.getRequestURI(), ex.getMessage());
        
        ErrorResponseDTO error = new ErrorResponseDTO(
            HttpStatus.CONFLICT.value(),
            "Conflicto de Datos",
            "La operación no se pudo completar porque viola una restricción de unicidad o clave foránea",
            request.getRequestURI()
        );
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    // 5. Método HTTP no soportado (ej: POST en endpoint GET) -> 405 Method Not Allowed
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponseDTO> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        ErrorResponseDTO error = new ErrorResponseDTO(
            HttpStatus.METHOD_NOT_ALLOWED.value(),
            "Método no permitido",
            String.format("El método HTTP '%s' no está soportado para esta ruta", ex.getMethod()),
            request.getRequestURI()
        );
        
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(error);
    }

    // 6. Credenciales inválidas en autenticación -> 401 Unauthorized
    @ExceptionHandler(CredencialesInvalidasException.class)
    public ResponseEntity<ErrorResponseDTO> handleCredencialesInvalidas(CredencialesInvalidasException ex, HttpServletRequest request) {
        log.warn("Intento de acceso fallido en {}: {}", request.getRequestURI(), ex.getMessage());

        ErrorResponseDTO error = new ErrorResponseDTO(
            HttpStatus.UNAUTHORIZED.value(),
            "No Autorizado",
            ex.getMessage(),
            request.getRequestURI()
        );

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
    }

    // 7. Conflicto por recurso duplicado (CU 13 / CU 17 / CU 18) -> 409 Conflict
    @ExceptionHandler(RecursoDuplicadoException.class)
    public ResponseEntity<ErrorResponseDTO> handleRecursoDuplicado(
            RecursoDuplicadoException ex, HttpServletRequest request) {
        log.warn("Conflicto de recurso duplicado en {}: {}", request.getRequestURI(), ex.getMessage());

        Map<String, String> errores = ex.getErrores().isEmpty() ? null : ex.getErrores();

        ErrorResponseDTO respuesta = new ErrorResponseDTO(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Recurso Duplicado",
                ex.getMessage(),
                request.getRequestURI(),
                errores
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body(respuesta);
    }

    // 7b. Conflicto por recurso en uso en base de datos (CU 31) -> 409 Conflict
    @ExceptionHandler(RecursoEnUsoException.class)
    public ResponseEntity<ErrorResponseDTO> handleRecursoEnUso(
            RecursoEnUsoException ex, HttpServletRequest request) {
        log.warn("Conflicto de recurso en uso en {}: {}", request.getRequestURI(), ex.getMessage());
        return respuestaError(HttpStatus.CONFLICT, "Recurso en Uso", ex.getMessage(), request);
    }

    // 7c. La evaluación de candidatos no se puede generar (CU 25, flujos 6.A y 9.A) -> 409 Conflict
    @ExceptionHandler(EvaluacionNoPermitidaException.class)
    public ResponseEntity<ErrorResponseDTO> handleEvaluacionNoPermitida(
            EvaluacionNoPermitidaException ex, HttpServletRequest request) {
        log.warn("Evaluación no permitida en {}: {}", request.getRequestURI(), ex.getMessage());
        return respuestaError(HttpStatus.CONFLICT, "Evaluación no permitida", ex.getMessage(), request);
    }

    // 7d. Regla de negocio incumplida (CU 26: cuestionario vencido, bloque incompleto) -> 422
    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ErrorResponseDTO> handleReglaNegocio(
            ReglaNegocioException ex, HttpServletRequest request) {
        log.warn("Regla de negocio incumplida en {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorResponseDTO respuesta = new ErrorResponseDTO(
                LocalDateTime.now(),
                HttpStatus.UNPROCESSABLE_CONTENT.value(),
                "Regla de negocio",
                ex.getMessage(),
                request.getRequestURI(),
                ex.getErrores() == null || ex.getErrores().isEmpty() ? null : ex.getErrores()
        );
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .contentType(MediaType.APPLICATION_JSON).body(respuesta);
    }

    // 7e. Sesión válida sin permiso sobre el recurso (CU 26: cuestionario de otro) -> 403
    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<ErrorResponseDTO> handleAccesoDenegado(
            AccesoDenegadoException ex, HttpServletRequest request) {
        log.warn("Acceso denegado en {}: {}", request.getRequestURI(), ex.getMessage());
        return respuestaError(HttpStatus.FORBIDDEN, "Acceso denegado", ex.getMessage(), request);
    }

    // 8. Recurso no encontrado (CU 13 / CU 17 / CU 18) -> 404 Not Found
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponseDTO> handleRecursoNoEncontrado(
            RecursoNoEncontradoException ex, HttpServletRequest request) {
        log.warn("Recurso no encontrado en {}: {}", request.getRequestURI(), ex.getMessage());
        return respuestaError(HttpStatus.NOT_FOUND, "Recurso No Encontrado", ex.getMessage(), request);
    }

    // 9. Recurso actualmente eliminado (baja lógica) -> 404 Not Found
    @ExceptionHandler(RecursoActualmenteEliminadoException.class)
    public ResponseEntity<ErrorResponseDTO> handleRecursoActualmenteEliminado(
            RecursoActualmenteEliminadoException ex, HttpServletRequest request) {
        log.warn("Recurso actualmente eliminado en {}: {}", request.getRequestURI(), ex.getMessage());
        return respuestaError(HttpStatus.NOT_FOUND, "Recurso actualmente eliminado", ex.getMessage(), request);
    }

    // 9 bis. Modelo de lenguaje no disponible (generación de preguntas con IA) -> 503 Service Unavailable
    @ExceptionHandler(GeneracionIaNoDisponibleException.class)
    public ResponseEntity<ErrorResponseDTO> handleGeneracionIaNoDisponible(
            GeneracionIaNoDisponibleException ex, HttpServletRequest request) {
        log.warn("Generación con IA no disponible en {}: {}", request.getRequestURI(), ex.getMessage(), ex.getCause());
        return respuestaError(HttpStatus.SERVICE_UNAVAILABLE, "Generación con IA no disponible", ex.getMessage(), request);
    }

    // 10. Argumentos o parámetros inválidos -> 400 Bad Request
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponseDTO> handleIllegalArgument(
            IllegalArgumentException ex, HttpServletRequest request) {
        log.warn("Petición inválida en {}: {}", request.getRequestURI(), ex.getMessage());
        return respuestaError(HttpStatus.BAD_REQUEST, "Petición Inválida", ex.getMessage(), request);
    }

    // 11. Handler general para cualquier error no previsto -> 500 Internal Server Error
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDTO> handleAllUncaughtExceptions(Exception ex, HttpServletRequest request) {
        log.error("Error inesperado en {}: ", request.getRequestURI(), ex);
        
        ErrorResponseDTO error = new ErrorResponseDTO(
            HttpStatus.INTERNAL_SERVER_ERROR.value(),
            "Error Interno del Servidor",
            "Ocurrió un error inesperado en el servidor. Por favor, intente más tarde",
            request.getRequestURI()
        );
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
}
