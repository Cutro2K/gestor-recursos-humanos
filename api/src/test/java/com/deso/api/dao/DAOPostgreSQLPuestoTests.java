package com.deso.api.dao;

import com.deso.api.dao.impl.PuestoPostgreSQLDAO;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Puesto;
import com.deso.api.model.enums.TipoCompetencia;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.annotation.PersistenceExceptionTranslationPostProcessor;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        // La app usa ddl-auto=none (el esquema sale de db/01-schema.sql); en H2 lo crea Hibernate.
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "logging.file.name=target/puesto-dao-tests.log"
})
@Import({PuestoPostgreSQLDAO.class, PersistenceExceptionTranslationPostProcessor.class})
class DAOPostgreSQLPuestoTests {

    @Autowired
    private PuestoDAO puestoDAO;

    @Autowired
    private EntityManager entityManager;

    private Competencia liderazgo;
    private Competencia java;

    @BeforeEach
    void setUp() {
        liderazgo = new Competencia(null, "COMP-01", "Liderazgo", null, TipoCompetencia.ACTITUDINAL, false);
        java = new Competencia(null, "COMP-02", "Java", null, TipoCompetencia.TECNICA, false);
        entityManager.persist(liderazgo);
        entityManager.persist(java);
        entityManager.flush();
    }

    @Test
    void guardaElPuestoConSusCompetenciasYLoRecuperaPorId() {
        Puesto puesto = nuevoPuesto("PUE-01", "Desarrollador", "ACME", false);
        puesto.agregarCompetencia(liderazgo, new BigDecimal("6.50"));
        puesto.agregarCompetencia(java, new BigDecimal("9"));

        puestoDAO.guardar(puesto);
        entityManager.clear();

        Puesto recuperado = puestoDAO.buscarPorId(puesto.getId()).orElseThrow();
        assertThat(recuperado.getCodigo()).isEqualTo("PUE-01");
        assertThat(recuperado.getCompetencias())
                .extracting(cr -> cr.getCompetencia().getNombre(), cr -> cr.getPonderacionMinima())
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Liderazgo", new BigDecimal("6.50")),
                        org.assertj.core.groups.Tuple.tuple("Java", new BigDecimal("9.00")));
    }

    @Test
    void buscarPorIdNoDevuelvePuestosEliminados() {
        Puesto eliminado = nuevoPuesto("PUE-X", "Eliminado", "ACME", true);
        eliminado.agregarCompetencia(java, BigDecimal.ONE);
        puestoDAO.guardar(eliminado);
        entityManager.clear();

        assertThat(puestoDAO.buscarPorId(eliminado.getId())).isEmpty();
        assertThat(puestoDAO.buscarPorId(null)).isEmpty();
    }

    @Test
    void existePorCodigoYNombreIgnoraMayusculasEIncluyeEliminados() {
        Puesto eliminado = nuevoPuesto("PUE-07", "Analista Funcional", "ACME", true);
        eliminado.agregarCompetencia(java, BigDecimal.ONE);
        puestoDAO.guardar(eliminado);
        entityManager.clear();

        assertThat(puestoDAO.existePorCodigo(" pue-07 ")).isTrue();
        assertThat(puestoDAO.existePorCodigo("PUE-08")).isFalse();
        assertThat(puestoDAO.existePorNombre("analista funcional")).isTrue();
        assertThat(puestoDAO.existePorNombre("Otro")).isFalse();
        assertThat(puestoDAO.existePorCodigo(" ")).isFalse();
        assertThat(puestoDAO.existePorNombre(null)).isFalse();
    }

    @Test
    void buscarFiltraPorContieneSinRepetirPuestosConVariasCompetencias() {
        Puesto desarrollador = nuevoPuesto("PUE-01", "Desarrollador Java", "ACME", false);
        desarrollador.agregarCompetencia(liderazgo, BigDecimal.ONE);
        desarrollador.agregarCompetencia(java, BigDecimal.TEN);
        Puesto lider = nuevoPuesto("PUE-02", "Líder Técnico", "Globex", false);
        lider.agregarCompetencia(liderazgo, BigDecimal.TEN);
        Puesto eliminado = nuevoPuesto("PUE-03", "Desarrollador Viejo", "ACME", true);
        eliminado.agregarCompetencia(java, BigDecimal.ONE);
        puestoDAO.guardar(desarrollador);
        puestoDAO.guardar(lider);
        puestoDAO.guardar(eliminado);
        entityManager.clear();

        assertThat(puestoDAO.buscar(null, null, null))
                .extracting(Puesto::getCodigo).containsExactly("PUE-01", "PUE-02");
        assertThat(puestoDAO.buscar(null, "desarrollador", null))
                .extracting(Puesto::getCodigo).containsExactly("PUE-01");
        assertThat(puestoDAO.buscar(null, null, "glob"))
                .extracting(Puesto::getCodigo).containsExactly("PUE-02");
        assertThat(puestoDAO.buscar("pue-0", "", " "))
                .extracting(Puesto::getCodigo).containsExactly("PUE-01", "PUE-02");
        assertThat(puestoDAO.buscar("%", null, null)).isEmpty();

        List<Puesto> conCompetencias = puestoDAO.buscar("PUE-01", null, null);
        assertThat(conCompetencias.getFirst().getCompetencias()).hasSize(2);
    }

    @Test
    void listarCompetenciasRequeridasDevuelveLasDelPuestoOrdenadasPorNombre() {
        Puesto desarrollador = nuevoPuesto("PUE-01", "Desarrollador", "ACME", false);
        desarrollador.agregarCompetencia(liderazgo, new BigDecimal("6.50"));
        desarrollador.agregarCompetencia(java, BigDecimal.TEN);
        Puesto otro = nuevoPuesto("PUE-02", "Otro", "ACME", false);
        otro.agregarCompetencia(java, BigDecimal.ONE);
        puestoDAO.guardar(desarrollador);
        puestoDAO.guardar(otro);
        entityManager.clear();

        assertThat(puestoDAO.listarCompetenciasRequeridas(desarrollador.getId()))
                .extracting(cp -> cp.competencia().getNombre(), PuestoDAO.CompetenciaPonderada::ponderacionMinima)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Java", new BigDecimal("10.00")),
                        org.assertj.core.groups.Tuple.tuple("Liderazgo", new BigDecimal("6.50")));
        assertThat(puestoDAO.listarCompetenciasRequeridas(999L)).isEmpty();
    }

    @Test
    void listarActivosExcluyeEliminadosYOrdenaPorNombre() {
        puestoDAO.guardar(nuevoPuesto("PUE-01", "Tester", "ACME", false));
        puestoDAO.guardar(nuevoPuesto("PUE-02", "Analista", "ACME", false));
        puestoDAO.guardar(nuevoPuesto("PUE-03", "Borrado", "ACME", true));
        entityManager.clear();

        assertThat(puestoDAO.listarActivos()).extracting(Puesto::getNombre).containsExactly("Analista", "Tester");
    }

    private Puesto nuevoPuesto(String codigo, String nombre, String empresa, boolean eliminado) {
        Puesto puesto = new Puesto();
        puesto.setCodigo(codigo);
        puesto.setNombre(nombre);
        puesto.setDescripcion("Descripción de " + nombre);
        puesto.setEmpresa(empresa);
        puesto.setEliminado(eliminado);
        return puesto;
    }
}
