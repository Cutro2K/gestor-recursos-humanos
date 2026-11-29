package com.deso.api.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Puntaje final obtenido por un candidato en una competencia evaluada de su cuestionario (CU 26 / CU 28).
 */
@Entity
@Table(
    name = "resultado_competencia",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_resultado_competencia", columnNames = {"cuestionario_id", "modelo_competencia_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoCompetencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cuestionario_id", nullable = false)
    private Cuestionario cuestionario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modelo_competencia_id", nullable = false)
    private ModeloCompetencia modeloCompetencia;

    @Column(name = "puntaje_obtenido", nullable = false, precision = 6, scale = 2)
    private BigDecimal puntajeObtenido;
}
