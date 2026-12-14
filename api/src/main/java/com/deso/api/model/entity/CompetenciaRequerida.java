package com.deso.api.model.entity;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Competencia que un puesto solicita, con la ponderación mínima deseada (tabla puesto_competencia).
 * Una competencia aparece una sola vez por puesto: la clave es (puesto_id, competencia_id).
 */
@Entity
@Table(name = "puesto_competencia")
@Getter
@Setter
@NoArgsConstructor
public class CompetenciaRequerida {

    public static final BigDecimal PONDERACION_MINIMA = BigDecimal.ZERO;
    public static final BigDecimal PONDERACION_MAXIMA = BigDecimal.TEN;

    @EmbeddedId
    private Clave id = new Clave();

    @MapsId("puestoId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "puesto_id", nullable = false)
    private Puesto puesto;

    @MapsId("competenciaId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "competencia_id", nullable = false)
    private Competencia competencia;

    @Column(name = "ponderacion_minima", nullable = false, precision = 4, scale = 2)
    private BigDecimal ponderacionMinima;

    public CompetenciaRequerida(Puesto puesto, Competencia competencia, BigDecimal ponderacionMinima) {
        this.puesto = puesto;
        this.competencia = competencia;
        this.ponderacionMinima = ponderacionMinima;
    }

    public boolean validarRango() {
        return ponderacionMinima != null
                && ponderacionMinima.compareTo(PONDERACION_MINIMA) >= 0
                && ponderacionMinima.compareTo(PONDERACION_MAXIMA) <= 0;
    }

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Clave implements Serializable {
        private Long puestoId;
        private Long competenciaId;
    }
}
