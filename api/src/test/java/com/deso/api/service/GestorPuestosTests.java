package com.deso.api.service;

import com.deso.api.dao.CompetenciaDAO;
import com.deso.api.dao.PuestoDAO;
import com.deso.api.dto.CompetenciaRequeridaDTO;
import com.deso.api.dto.PuestoDetalleDTO;
import com.deso.api.exception.RecursoDuplicadoException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.enums.TipoCompetencia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class GestorPuestosTests {

    private FakePuestoDAO puestoDAO;
    private FakeCompetenciaDAO competenciaDAO;
    private GestorPuestos gestor;

    @BeforeEach
    void setUp() {
        puestoDAO = new FakePuestoDAO();
        competenciaDAO = new FakeCompetenciaDAO();
        competenciaDAO.agregar(new Competencia(1L, "COMP-01", "Liderazgo", null, TipoCompetencia.ACTITUDINAL, false));
        competenciaDAO.agregar(new Competencia(2L, "COMP-02", "Java", null, TipoCompetencia.TECNICA, false));
        competenciaDAO.agregar(new Competencia(3L, "COMP-03", "Eliminada", null, TipoCompetencia.TECNICA, true));
        gestor = new GestorPuestos(puestoDAO, competenciaDAO);
    }

    @Test
    void darDeAltaRegistraElPuestoConSusCompetenciasYNormalizaLosTextos() {
        PuestoDetalleDTO dto = puesto("pue-01", "  Desarrollador  ",
                requerida(1L, "6.5"), requerida(2L, "10"));

        PuestoDetalleDTO resultado = gestor.darDeAlta(dto);

        assertThat(resultado.getId()).isNotNull();
        assertThat(resultado.getCodigo()).isEqualTo("PUE-01");
        assertThat(resultado.getNombre()).isEqualTo("Desarrollador");
        assertThat(resultado.getDescripcion()).isEqualTo("Arma y mantiene sistemas.");
        assertThat(resultado.getEmpresa()).isEqualTo("ACME");
        assertThat(resultado.getCompetencias())
                .extracting(CompetenciaRequeridaDTO::getCompetenciaId, CompetenciaRequeridaDTO::getNombre,
                        CompetenciaRequeridaDTO::getPonderacionMinima)
                .containsExactly(tuple(1L, "Liderazgo", new BigDecimal("6.5")),
                        tuple(2L, "Java", new BigDecimal("10")));

        Puesto guardado = puestoDAO.guardados.getFirst();
        assertThat(guardado.getEliminado()).isFalse();
        assertThat(guardado.getCompetencias()).allSatisfy(cr -> assertThat(cr.getPuesto()).isSameAs(guardado));
    }

    @Test
    void darDeAltaInformaCodigoYNombreDuplicadosJuntos() {
        puestoDAO.codigos.add("PUE-01");
        puestoDAO.nombres.add("desarrollador");

        assertThatThrownBy(() -> gestor.darDeAlta(puesto("pue-01", "Desarrollador", requerida(1L, "5"))))
                .isInstanceOf(RecursoDuplicadoException.class)
                .satisfies(ex -> assertThat(((RecursoDuplicadoException) ex).getErrores())
                        .containsOnlyKeys("codigo", "nombre"));
        assertThat(puestoDAO.guardados).isEmpty();
    }

    @Test
    void darDeAltaInformaSoloElCampoDuplicado() {
        puestoDAO.nombres.add("desarrollador");

        assertThatThrownBy(() -> gestor.darDeAlta(puesto("PUE-02", "Desarrollador", requerida(1L, "5"))))
                .isInstanceOf(RecursoDuplicadoException.class)
                .hasMessageContaining("Desarrollador")
                .satisfies(ex -> {
                    RecursoDuplicadoException duplicado = (RecursoDuplicadoException) ex;
                    assertThat(duplicado.getErrores()).containsOnlyKeys("nombre");
                    assertThat(duplicado.getCampo()).isEqualTo("nombre");
                });
    }

    @Test
    void darDeAltaRechazaCompetenciasRepetidas() {
        PuestoDetalleDTO dto = puesto("PUE-01", "Desarrollador", requerida(1L, "5"), requerida(1L, "7"));

        assertThatThrownBy(() -> gestor.darDeAlta(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("una sola vez");
        assertThat(puestoDAO.guardados).isEmpty();
    }

    @Test
    void darDeAltaRechazaCompetenciasInexistentesOEliminadas() {
        assertThatThrownBy(() -> gestor.darDeAlta(puesto("PUE-01", "Desarrollador", requerida(99L, "5"))))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("99");
        assertThatThrownBy(() -> gestor.darDeAlta(puesto("PUE-01", "Desarrollador", requerida(3L, "5"))))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(puestoDAO.guardados).isEmpty();
    }

    @Test
    void darDeAltaRechazaPonderacionesFueraDeRangoAunqueNoPaseLaValidacionDelDTO() {
        assertThatThrownBy(() -> gestor.darDeAlta(puesto("PUE-01", "Desarrollador", requerida(1L, "10.01"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("entre 0 y 10");
        assertThatThrownBy(() -> gestor.darDeAlta(puesto("PUE-01", "Desarrollador", requerida(1L, "-1"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(puestoDAO.guardados).isEmpty();
    }

    @Test
    void darDeAltaAceptaLosExtremosDelRango() {
        PuestoDetalleDTO resultado = gestor.darDeAlta(puesto("PUE-01", "Desarrollador",
                requerida(1L, "0"), requerida(2L, "10")));

        assertThat(resultado.getCompetencias()).hasSize(2);
    }

    @Test
    void darDeAltaFallaSiDatosSonNulos() {
        assertThatThrownBy(() -> gestor.darDeAlta(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void buscarDevuelveLosPuestosDelDAOConvertidosADTO() {
        gestor.darDeAlta(puesto("PUE-01", "Desarrollador", requerida(2L, "8")));

        List<PuestoDetalleDTO> resultado = gestor.buscar("pue", null, null);

        assertThat(puestoDAO.ultimoFiltro).containsExactly("pue", null, null);
        assertThat(resultado).singleElement().satisfies(p -> {
            assertThat(p.getCodigo()).isEqualTo("PUE-01");
            assertThat(p.getCompetencias()).extracting(CompetenciaRequeridaDTO::getNombre).containsExactly("Java");
        });
    }

    @Test
    void buscarPorIdDevuelveElPuestoOFallaSiNoExiste() {
        PuestoDetalleDTO creado = gestor.darDeAlta(puesto("PUE-01", "Desarrollador", requerida(2L, "8")));

        assertThat(gestor.buscarPorId(creado.getId()).getCodigo()).isEqualTo("PUE-01");
        assertThatThrownBy(() -> gestor.buscarPorId(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("99");
        assertThatThrownBy(() -> gestor.buscarPorId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    private static PuestoDetalleDTO puesto(String codigo, String nombre, CompetenciaRequeridaDTO... competencias) {
        return PuestoDetalleDTO.builder()
                .codigo(codigo)
                .nombre(nombre)
                .descripcion("  Arma y mantiene sistemas.  ")
                .empresa(" ACME ")
                .competencias(new ArrayList<>(List.of(competencias)))
                .build();
    }

    private static CompetenciaRequeridaDTO requerida(Long competenciaId, String ponderacion) {
        return CompetenciaRequeridaDTO.builder()
                .competenciaId(competenciaId)
                .ponderacionMinima(new BigDecimal(ponderacion))
                .build();
    }

    private static class FakePuestoDAO implements PuestoDAO {
        private final List<Puesto> guardados = new ArrayList<>();
        private final Set<String> codigos = new HashSet<>();
        private final Set<String> nombres = new HashSet<>();
        private List<String> ultimoFiltro;
        private long secuencia = 1;

        @Override
        public List<Puesto> listarActivos() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Puesto> buscar(String codigo, String nombre, String empresa) {
            ultimoFiltro = Arrays.asList(codigo, nombre, empresa);
            return List.copyOf(guardados);
        }

        @Override
        public Optional<Puesto> buscarPorId(Long id) {
            return guardados.stream().filter(p -> p.getId().equals(id)).findFirst();
        }

        @Override
        public List<CompetenciaPonderada> listarCompetenciasRequeridas(Long puestoId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean existePorCodigo(String codigo) {
            return codigos.contains(codigo.toUpperCase(Locale.ROOT));
        }

        @Override
        public boolean existePorNombre(String nombre) {
            return nombres.contains(nombre.toLowerCase(Locale.ROOT));
        }

        @Override
        public Puesto guardar(Puesto puesto) {
            puesto.setId(secuencia++);
            guardados.add(puesto);
            return puesto;
        }
    }

    private static class FakeCompetenciaDAO implements CompetenciaDAO {
        private final Map<Long, Competencia> competencias = new HashMap<>();

        void agregar(Competencia competencia) {
            competencias.put(competencia.getId(), competencia);
        }

        @Override
        public List<Competencia> listarActivas(String nombre, String codigo, TipoCompetencia tipo) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Competencia> buscarPorId(Long id) {
            return Optional.ofNullable(competencias.get(id)).filter(c -> !c.getEliminada());
        }

        @Override
        public boolean existePorCodigo(String codigo) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean existePorNombre(String nombre) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<TipoCompetencia, Long> contarActivasPorTipo() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Competencia guardar(Competencia competencia) {
            throw new UnsupportedOperationException();
        }
    }
}
