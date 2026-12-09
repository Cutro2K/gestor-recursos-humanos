package com.deso.api.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Puntaje parcial de un factor (CU 26, observación 3): suma de las ponderaciones de las
 * opciones elegidas en sus preguntas, dividida la cantidad de preguntas por factor.
 */
@Entity
@Table(
    name = "resultado_factor",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_resultado_factor", columnNames = {"resultado_competencia_id", "modelo_factor_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoFactor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resultado_competencia_id", nullable = false)
    private ResultadoCompetencia resultadoCompetencia;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modelo_factor_id", nullable = false)
    private ModeloFactor modeloFactor;

    @Column(name = "puntaje_obtenido", nullable = false, precision = 6, scale = 2)
    private BigDecimal puntajeObtenido;
}
