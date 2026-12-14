package com.deso.api.model.enums;

import com.deso.api.config.PropiedadesCuestionario;
import com.deso.api.model.entity.Cuestionario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Patrón State: cada estado decide si está abierto, sus transiciones y su vencimiento. */
class EstadoCuestionarioTests {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 10, 0);
    /** 1440 minutos en ACTIVO y 60 de resolución. */
    private static final PropiedadesCuestionario PROPIEDADES =
            new PropiedadesCuestionario("Instrucciones", 3, 1440, 60, 2);

    private Cuestionario cuestionario;

    @BeforeEach
    void setUp() {
        cuestionario = new Cuestionario(null, null, "A1B2C3D4", PROPIEDADES);
        cuestionario.setFechaGeneracion(AHORA.minusHours(1));
    }

    @Test
    void soloActivoYEnProcesoEstanAbiertos() {
        assertThat(EstadoCuestionario.ACTIVO.estaAbierto()).isTrue();
        assertThat(EstadoCuestionario.EN_PROCESO.estaAbierto()).isTrue();
        assertThat(EstadoCuestionario.COMPLETO.estaAbierto()).isFalse();
        assertThat(EstadoCuestionario.INCOMPLETO.estaAbierto()).isFalse();
        assertThat(EstadoCuestionario.SIN_CONTESTAR.estaAbierto()).isFalse();
    }

    @Test
    void transicionesValidasDelCicloDeVida() {
        assertThat(EstadoCuestionario.ACTIVO.permiteTransicionA(EstadoCuestionario.EN_PROCESO)).isTrue();
        assertThat(EstadoCuestionario.ACTIVO.permiteTransicionA(EstadoCuestionario.SIN_CONTESTAR)).isTrue();
        assertThat(EstadoCuestionario.EN_PROCESO.permiteTransicionA(EstadoCuestionario.COMPLETO)).isTrue();
        assertThat(EstadoCuestionario.EN_PROCESO.permiteTransicionA(EstadoCuestionario.INCOMPLETO)).isTrue();

        assertThat(EstadoCuestionario.ACTIVO.permiteTransicionA(EstadoCuestionario.COMPLETO)).isFalse();
        assertThat(EstadoCuestionario.ACTIVO.permiteTransicionA(EstadoCuestionario.INCOMPLETO)).isFalse();
        assertThat(EstadoCuestionario.EN_PROCESO.permiteTransicionA(EstadoCuestionario.ACTIVO)).isFalse();
        assertThat(EstadoCuestionario.EN_PROCESO.permiteTransicionA(EstadoCuestionario.SIN_CONTESTAR)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCuestionario.class, names = {"COMPLETO", "INCOMPLETO", "SIN_CONTESTAR"})
    void losEstadosFinalesNoCambianNiVencen(EstadoCuestionario estadoFinal) {
        for (EstadoCuestionario destino : EstadoCuestionario.values()) {
            assertThat(estadoFinal.permiteTransicionA(destino)).isFalse();
        }
        cuestionario.setEstado(estadoFinal);
        cuestionario.setFechaGeneracion(AHORA.minusYears(1));
        cuestionario.setFechaInicio(AHORA.minusYears(1));

        assertThat(estadoFinal.estadoPorVencimiento(cuestionario, AHORA)).isEmpty();
        assertThat(cuestionario.estadoEfectivo(AHORA)).isEqualTo(estadoFinal);
    }

    @Test
    void activoVenceASinContestarAlSuperarElTiempoMaximoActivo() {
        cuestionario.setFechaGeneracion(AHORA.minusMinutes(1440));
        assertThat(EstadoCuestionario.ACTIVO.estadoPorVencimiento(cuestionario, AHORA)).isEmpty();

        cuestionario.setFechaGeneracion(AHORA.minusMinutes(1441));
        assertThat(EstadoCuestionario.ACTIVO.estadoPorVencimiento(cuestionario, AHORA))
                .contains(EstadoCuestionario.SIN_CONTESTAR);
    }

    @Test
    void enProcesoVenceAIncompletoAlSuperarElTiempoDeResolucion() {
        cuestionario.setFechaInicio(AHORA.minusMinutes(60));
        assertThat(EstadoCuestionario.EN_PROCESO.estadoPorVencimiento(cuestionario, AHORA)).isEmpty();

        cuestionario.setFechaInicio(AHORA.minusMinutes(61));
        assertThat(EstadoCuestionario.EN_PROCESO.estadoPorVencimiento(cuestionario, AHORA))
                .contains(EstadoCuestionario.INCOMPLETO);
    }

    @Test
    void enProcesoSinFechaDeInicioNoVence() {
        cuestionario.setFechaInicio(null);

        assertThat(EstadoCuestionario.EN_PROCESO.estadoPorVencimiento(cuestionario, AHORA)).isEmpty();
    }

    @Test
    void estadoEfectivoInformaElVencimientoSinModificarElCuestionario() {
        cuestionario.setFechaGeneracion(AHORA.minusDays(2));

        assertThat(cuestionario.estadoEfectivo(AHORA)).isEqualTo(EstadoCuestionario.SIN_CONTESTAR);
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.ACTIVO);
    }

    @Test
    void aplicarVencimientoCambiaElEstadoYRegistraLaFecha() {
        cuestionario.setEstado(EstadoCuestionario.EN_PROCESO);
        cuestionario.setFechaInicio(AHORA.minusHours(2));

        assertThat(cuestionario.aplicarVencimiento(AHORA)).contains(EstadoCuestionario.INCOMPLETO);
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.INCOMPLETO);
        assertThat(cuestionario.getFechaCambioEstado()).isEqualTo(AHORA);
        assertThat(cuestionario.estaAbierto()).isFalse();
    }

    @Test
    void aplicarVencimientoNoHaceNadaSiElCuestionarioSigueVigente() {
        LocalDateTime cambioAnterior = cuestionario.getFechaCambioEstado();

        assertThat(cuestionario.aplicarVencimiento(AHORA)).isEmpty();
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.ACTIVO);
        assertThat(cuestionario.getFechaCambioEstado()).isEqualTo(cambioAnterior);
    }

    @Test
    void cambiarEstadoRechazaTransicionesInvalidas() {
        assertThatThrownBy(() -> cuestionario.cambiarEstado(EstadoCuestionario.COMPLETO, AHORA))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ACTIVO")
                .hasMessageContaining("COMPLETO");
        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.ACTIVO);
    }

    @Test
    void cambiarEstadoAplicaTransicionesValidas() {
        cuestionario.cambiarEstado(EstadoCuestionario.EN_PROCESO, AHORA);
        cuestionario.cambiarEstado(EstadoCuestionario.COMPLETO, AHORA.plusMinutes(5));

        assertThat(cuestionario.getEstado()).isEqualTo(EstadoCuestionario.COMPLETO);
        assertThat(cuestionario.getFechaCambioEstado()).isEqualTo(AHORA.plusMinutes(5));
    }
}
