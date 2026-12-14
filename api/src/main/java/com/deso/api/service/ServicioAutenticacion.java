package com.deso.api.service;

import com.deso.api.dto.LoginCandidatoDTO;
import com.deso.api.dto.LoginConsultorDTO;
import com.deso.api.dto.SesionEmitida;

/**
 * Contrato de servicio para los flujos de autenticación de consultores y candidatos (CU 01).
 */
public interface ServicioAutenticacion {

    String ROL_CONSULTOR = "CONSULTOR";
    String ROL_CANDIDATO = "CANDIDATO";

    /**
     * Autentica a un consultor verificando su estado activo y sus credenciales en LDAP.
     *
     * @param consultorDTO credenciales ingresadas por el consultor.
     * @return sesión emitida con tokens de acceso y refresco.
     */
    SesionEmitida autenticarConsultor(LoginConsultorDTO consultorDTO);

    /**
     * Autentica a un candidato mediante su documento y clave de ingreso al cuestionario.
     *
     * @param loginCandidatoDTO datos de identificación y clave del candidato.
     * @return sesión emitida con tokens de acceso y refresco.
     */
    SesionEmitida autenticarCandidato(LoginCandidatoDTO loginCandidatoDTO);

    /**
     * Renueva los tokens de una sesión vigente a partir del token de refresco.
     *
     * @param refreshToken token de refresco actual.
     * @return nueva emisión de tokens para la sesión.
     */
    SesionEmitida refrescar(String refreshToken);

    /**
     * Cierra e invalida la sesión asociada al token de refresco recibido.
     *
     * @param refreshToken token de refresco de la sesión a cerrar.
     */
    void cerrarSesion(String refreshToken);
}
