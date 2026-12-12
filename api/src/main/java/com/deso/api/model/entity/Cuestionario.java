package com.deso.api.model.entity;

import com.deso.api.config.PropiedadesCuestionario;
import com.deso.api.model.enums.EstadoCuestionario;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Entity
@Table(
    name = "cuestionario",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_cuestionario_evaluacion_candidato", columnNames = {"evaluacion_id", "candidato_id"}),
        @UniqueConstraint(name = "uq_cuestionario_clave", columnNames = {"clave_ingreso"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Cuestionario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Relación Many-to-One: Evaluación a la que corresponde este cuestionario
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evaluacion_id", nullable = false)
    private Evaluacion evaluacion;

    // Relación Many-to-One: Candidato asignado para responderlo
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidato_id", nullable = false)
    private Candidato candidato;

    @Column(name = "clave_ingreso", nullable = false, unique = true, length = 8)
    private String claveIngreso;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EstadoCuestionario estado = EstadoCuestionario.ACTIVO;

    @Column(name = "fecha_generacion", nullable = false)
    private LocalDateTime fechaGeneracion = LocalDateTime.now();

    @Column(name = "fecha_inicio")
    private LocalDateTime fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDateTime fechaFin;

    @Column(name = "ultimo_ingreso")
    private LocalDateTime ultimoIngreso;

    @Column(name = "fecha_cambio_estado", nullable = false)
    private LocalDateTime fechaCambioEstado = LocalDateTime.now();

    @Column(name = "cantidad_accesos", nullable = false)
    private Integer cantidadAccesos = 0;

    @Column(name = "cantidad_maxima_accesos", nullable = false)
    private Integer cantidadMaximaAccesos;

    @Column(name = "minutos_maximos_activo", nullable = false)
    private Integer minutosMaximosActivo;

    @Column(name = "minutos_maximos_resolucion", nullable = false)
    private Integer minutosMaximosResolucion;

    @Column(name = "preguntas_por_bloque", nullable = false)
    private Integer preguntasPorBloque;

    @Column(name = "puntaje_total", precision = 6, scale = 2)
    private BigDecimal puntajeTotal;

    // Relación One-to-Many: El cuestionario se divide en bloques ordenados de preguntas
    @OneToMany(mappedBy = "cuestionario", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero ASC")
    private List<BloqueCuestionario> bloques = new ArrayList<>();

    // Relación One-to-Many: puntajes por competencia calculados al finalizar (CU 26, obs. 3)
    // por la estrategia de puntaje (patrón Strategy, ver service.puntaje.EstrategiaPuntaje)
    @OneToMany(mappedBy = "cuestionario", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ResultadoCompetencia> resultados = new ArrayList<>();

    public Cuestionario(Evaluacion evaluacion, Candidato candidato, String claveIngreso, PropiedadesCuestionario configuracion) {
        this.evaluacion = evaluacion;
        this.candidato = candidato;
        this.claveIngreso = claveIngreso;
        aplicarConfiguracion(configuracion);
    }

    /**
     * Aplica al cuestionario los parámetros operativos leídos desde application.properties.
     */
    public void aplicarConfiguracion(PropiedadesCuestionario configuracion) {
        Objects.requireNonNull(configuracion, "La configuración del cuestionario es obligatoria");
        this.cantidadMaximaAccesos = configuracion.cantidadMaximaAccesos();
        this.minutosMaximosActivo = configuracion.minutosMaximosActivo();
        this.minutosMaximosResolucion = configuracion.minutosMaximosResolucion();
        this.preguntasPorBloque = configuracion.preguntasPorBloque();
    }

    /**
     * Cambia el estado y registra la fecha y hora del cambio. El estado actual decide si la
     * transición es válida (patrón State, ver {@link EstadoCuestionario}).
     *
     * @throws IllegalStateException si el estado actual no permite pasar a {@code nuevoEstado}
     */
    public void cambiarEstado(EstadoCuestionario nuevoEstado, LocalDateTime ahora) {
        if (!estado.permiteTransicionA(nuevoEstado)) {
            throw new IllegalStateException(
                    "El cuestionario no puede pasar de " + estado + " a " + nuevoEstado + ".");
        }
        this.estado = nuevoEstado;
        this.fechaCambioEstado = ahora;
    }

    /** El candidato todavía puede completarlo (lo decide el estado actual). */
    public boolean estaAbierto() {
        return estado.estaAbierto();
    }

    /**
     * Estado con el que se debe informar el cuestionario: si venció el plazo del estado actual
     * (CU 26, flujos 1.A y 1.B) devuelve el estado al que pasaría, sin modificar la entidad.
     */
    public EstadoCuestionario estadoEfectivo(LocalDateTime ahora) {
        return estado.estadoPorVencimiento(this, ahora).orElse(estado);
    }

    /**
     * Si venció el plazo del estado actual, pasa al estado que corresponde y lo devuelve.
     *
     * @return el nuevo estado, o vacío si el cuestionario sigue vigente
     */
    public Optional<EstadoCuestionario> aplicarVencimiento(LocalDateTime ahora) {
        Optional<EstadoCuestionario> vencido = estado.estadoPorVencimiento(this, ahora);
        vencido.ifPresent(nuevo -> cambiarEstado(nuevo, ahora));
        return vencido;
    }

    /** Primer bloque todavía no respondido, o null si están todos completos. */
    public BloqueCuestionario bloquePendiente() {
        return bloques.stream()
                .filter(b -> !b.estaCompleto())
                .min(Comparator.comparing(BloqueCuestionario::getNumero))
                .orElse(null);
    }
}
