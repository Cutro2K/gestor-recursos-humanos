package com.deso.api.controller;

import com.deso.api.config.OpenApiConfig;
import com.deso.api.dto.LoginCandidatoDTO;
import com.deso.api.dto.LoginConsultorDTO;
import com.deso.api.dto.SesionDTO;
import com.deso.api.dto.SesionEmitida;
import com.deso.api.security.ClaveFirma;
import com.deso.api.security.PropiedadesAuth;
import com.deso.api.service.ServicioAutenticacion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Controlador REST para el CU 01 - Autenticar Usuario.
 * Los tokens viajan solo en cookies HttpOnly: el JavaScript del front nunca los ve.
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Inicio de sesión, refresco de tokens, cierre de sesión y JWKS (CU 01).")
public class AuthController {

    public static final String COOKIE_ACCESS = "access_token";
    public static final String COOKIE_REFRESH = "refresh_token";
    /** El refresh token solo se manda a /api/auth (refresco y logout), no en cada request. */
    private static final String PATH_REFRESH = "/api/auth";

    private final ServicioAutenticacion servicioAutenticacion;
    private final ClaveFirma claveFirma;
    private final boolean cookiesSeguras;

    public AuthController(ServicioAutenticacion servicioAutenticacion, ClaveFirma claveFirma, PropiedadesAuth propiedades) {
        this.servicioAutenticacion = servicioAutenticacion;
        this.claveFirma = claveFirma;
        this.cookiesSeguras = propiedades.cookies().secure();
    }

    /**
     * POST /api/auth/consultor
     * Inicia sesión para un Consultor con usuario y contraseña.
     */
    @Operation(summary = "Autenticar consultor", description = "Valida las credenciales del consultor contra LDAP y emite cookies HttpOnly de sesión.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Autenticación exitosa"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos"),
            @ApiResponse(responseCode = "401", description = "Credenciales inválidas o consultor inactivo")
    })
    @PostMapping("/consultor")
    public ResponseEntity<SesionDTO> loginConsultor(@Valid @RequestBody LoginConsultorDTO loginConsultorDTO) {
        return conCookies(servicioAutenticacion.autenticarConsultor(loginConsultorDTO));
    }

    /**
     * POST /api/auth/candidato
     * Inicia sesión para un Candidato con tipo/nro de documento y clave de cuestionario.
     */
    @Operation(summary = "Autenticar candidato", description = "Valida documento y clave de acceso del candidato al cuestionario y emite cookies HttpOnly de sesión.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Autenticación exitosa"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos"),
            @ApiResponse(responseCode = "401", description = "Datos inválidos o accesos superados")
    })
    @PostMapping("/candidato")
    public ResponseEntity<SesionDTO> loginCandidato(@Valid @RequestBody LoginCandidatoDTO loginCandidatoDTO) {
        return conCookies(servicioAutenticacion.autenticarCandidato(loginCandidatoDTO));
    }

    /**
     * POST /api/auth/refresco
     * Canjea la cookie de refresco por tokens nuevos. Si no es válida responde 401 y el
     * front manda al usuario a /login.
     */
    @Operation(summary = "Refrescar sesión", description = "Rota el refresh token enviado por cookie HttpOnly y devuelve un nuevo access token.")
    @SecurityRequirement(name = OpenApiConfig.ESQUEMA_COOKIE_REFRESH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sesión renovada correctamente"),
            @ApiResponse(responseCode = "401", description = "Token de refresco ausente, inválido o vencido")
    })
    @PostMapping("/refresco")
    public ResponseEntity<SesionDTO> refrescar(
            @Parameter(hidden = true) @CookieValue(name = COOKIE_REFRESH, required = false) String refreshToken) {
        return conCookies(servicioAutenticacion.refrescar(refreshToken));
    }

    /**
     * POST /api/auth/logout
     * Cierra la sesión en el servidor y borra las cookies. Responde 204 aunque no hubiera sesión.
     */
    @Operation(summary = "Cerrar sesión", description = "Invalida la sesión en el servidor y limpia las cookies de acceso y refresco.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Parameter(hidden = true) @CookieValue(name = COOKIE_REFRESH, required = false) String refreshToken) {
        servicioAutenticacion.cerrarSesion(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie(COOKIE_ACCESS, "", "/", Duration.ZERO).toString())
                .header(HttpHeaders.SET_COOKIE, cookie(COOKIE_REFRESH, "", PATH_REFRESH, Duration.ZERO).toString())
                .build();
    }

    /**
     * GET /api/auth/jwks.json
     * Clave pública con la que el front (proxy.ts) verifica la firma de los access tokens.
     */
    @Operation(summary = "Obtener JWKS público", description = "Expone la clave pública RSA en formato JWK Set para verificar la firma de los JWT.")
    @ApiResponse(responseCode = "200", description = "JWKS público")
    @GetMapping("/jwks.json")
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(claveFirma.jwksPublico());
    }

    private ResponseEntity<SesionDTO> conCookies(SesionEmitida emitida) {
        // Las dos cookies viven lo que la sesión. La de acceso dura más que su JWT a propósito:
        // así proxy.ts distingue "token vencido, hay que refrescar" de "no hay sesión".
        Duration vida = Duration.between(Instant.now(), emitida.sesionExpira());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(COOKIE_ACCESS, emitida.accessToken(), "/", vida).toString())
                .header(HttpHeaders.SET_COOKIE, cookie(COOKIE_REFRESH, emitida.refreshToken(), PATH_REFRESH, vida).toString())
                .cacheControl(CacheControl.noStore())
                .body(emitida.sesion());
    }

    private ResponseCookie cookie(String nombre, String valor, String path, Duration vida) {
        return ResponseCookie.from(nombre, valor)
                .httpOnly(true)
                .secure(cookiesSeguras)
                .sameSite("Lax")
                .path(path)
                .maxAge(vida)
                .build();
    }
}
