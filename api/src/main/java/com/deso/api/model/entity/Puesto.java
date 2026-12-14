package com.deso.api.model.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "puesto")
@Getter
@Setter
@NoArgsConstructor
public class Puesto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false, unique = true, length = 75)
    private String nombre;

    @Column(nullable = true, unique = false, columnDefinition = "TEXT")
    private String descripcion;

    @Column(nullable = false, unique = false, length = 100)
    private String empresa;

    @Column(nullable = false)
    private Boolean eliminado = false;

    // Composición: las competencias requeridas se guardan y se borran junto con el puesto.
    @OneToMany(mappedBy = "puesto", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CompetenciaRequerida> competencias = new ArrayList<>();

    // Sin la lista de competencias: se cargan con agregarCompetencia para mantener la relación bidireccional.
    public Puesto(Long id, String codigo, String nombre, String descripcion, String empresa, Boolean eliminado) {
        this.id = id;
        this.codigo = codigo;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.empresa = empresa;
        this.eliminado = eliminado;
    }

    public void agregarCompetencia(Competencia competencia, BigDecimal ponderacionMinima) {
        competencias.add(new CompetenciaRequerida(this, competencia, ponderacionMinima));
    }

    public void quitarCompetencia(Long competenciaId) {
        competencias.removeIf(requerida -> requerida.getCompetencia().getId().equals(competenciaId));
    }
}
