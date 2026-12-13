package com.deso.api.dao;

import com.deso.api.dao.impl.CandidatoPostgreDAO;
import com.deso.api.dao.impl.CompetenciaPostgreSQLDAO;
import com.deso.api.dao.impl.ConsultorPostgreSQLDAO;
import com.deso.api.model.entity.Candidato;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.Consultor;
import com.deso.api.model.enums.TipoCompetencia;
import com.deso.api.model.enums.TipoDocumento;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.annotation.PersistenceExceptionTranslationPostProcessor;
import org.springframework.transaction.interceptor.TransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttributeSource;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifica el contrato genérico {@link GenericDAO} y su implementación base sobre JPA.
 */
@DataJpaTest(showSql = false, properties = {
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"logging.file.name=target/generic-dao-tests.log"
})
@Import({
		CandidatoPostgreDAO.class,
		ConsultorPostgreSQLDAO.class,
		CompetenciaPostgreSQLDAO.class,
		PersistenceExceptionTranslationPostProcessor.class
})
class GenericDAOTests {

	@Autowired
	private CandidatoDAO candidatoDAO;

	@Autowired
	private ConsultorDAO consultorDAO;

	@Autowired
	private CompetenciaDAO competenciaDAO;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private TransactionAttributeSource transactionAttributeSource;

	@Test
	void buscarPorIdDevuelveOptionalVacioCuandoEsNullONoExiste() {
		assertThat(consultorDAO.buscarPorId(null)).isEmpty();
		assertThat(consultorDAO.buscarPorId(999999L)).isEmpty();
		assertThat(competenciaDAO.buscarPorId(null)).isEmpty();
	}

	@Test
	void guardarRechazaNulosConNullPointerException() {
		assertThatThrownBy(() -> consultorDAO.guardar(null))
				.isInstanceOf(NullPointerException.class);
	}

	@Test
	void guardarResuelveTransaccionDeEscrituraSobreMetodoGenerico() throws NoSuchMethodException {
		Class<?> claseConsultor = AopUtils.getTargetClass(consultorDAO);
		Method guardarConsultor = ConsultorDAO.class.getMethod("guardar", Consultor.class);
		Method guardarGenerico = GenericDAO.class.getMethod("guardar", Object.class);
		TransactionAttribute attrConsultor = transactionAttributeSource.getTransactionAttribute(guardarConsultor, claseConsultor);
		TransactionAttribute attrGenericoConsultor = transactionAttributeSource.getTransactionAttribute(guardarGenerico, claseConsultor);

		assertThat(attrConsultor).isNotNull();
		assertThat(attrConsultor.isReadOnly()).isFalse();
		assertThat(attrGenericoConsultor).isNotNull();
		assertThat(attrGenericoConsultor.isReadOnly()).isFalse();

		Class<?> claseCompetencia = AopUtils.getTargetClass(competenciaDAO);
		Method guardarCompetencia = CompetenciaDAO.class.getMethod("guardar", Competencia.class);
		TransactionAttribute attrCompetencia = transactionAttributeSource.getTransactionAttribute(guardarCompetencia, claseCompetencia);
		TransactionAttribute attrGenericoCompetencia = transactionAttributeSource.getTransactionAttribute(guardarGenerico, claseCompetencia);

		assertThat(attrCompetencia).isNotNull();
		assertThat(attrCompetencia.isReadOnly()).isFalse();
		assertThat(attrGenericoCompetencia).isNotNull();
		assertThat(attrGenericoCompetencia.isReadOnly()).isFalse();
	}

	@Test
	void guardarInsertaYActualizaDevolviendoOptionalPresenteYUsaBuscarUnico() {
		GenericDAO<Consultor, Long> daoGenerico = consultorDAO;
		Consultor nuevo = new Consultor(
				null, "JPEREZ", "Juan", "Pérez", "jperez@deso.local", true, LocalDateTime.now());

		Consultor guardado = daoGenerico.guardar(nuevo);
		entityManager.flush();
		entityManager.clear();

		assertThat(guardado.getId()).isPositive();
		assertThat(daoGenerico.buscarPorId(guardado.getId()))
				.isPresent()
				.get()
				.extracting(Consultor::getUsername)
				.isEqualTo("JPEREZ");
		assertThat(consultorDAO.buscarPorUsername("JPEREZ"))
				.isPresent()
				.get()
				.extracting(Consultor::getId)
				.isEqualTo(guardado.getId());
		assertThat(consultorDAO.buscarPorUsername("NO_EXISTE")).isEmpty();

		guardado.setNombre("Juan Carlos");
		daoGenerico.guardar(guardado);
		entityManager.flush();
		entityManager.clear();

		assertThat(daoGenerico.buscarPorId(guardado.getId()))
				.get()
				.extracting(Consultor::getNombre)
				.isEqualTo("Juan Carlos");
	}

	@Test
	void candidatoDAOSincronizaAlGuardarDetectandoViolacionesDeUnicidad() {
		Candidato primero = new Candidato(
				null, 1001L, "Gómez", "Ana", TipoDocumento.DNI, "30111222",
				LocalDate.of(1995, 5, 10), "F", "Argentina", "ana@deso.local", "Universitario", false);
		candidatoDAO.guardar(primero);

		Candidato duplicado = new Candidato(
				null, 1002L, "López", "Ana", TipoDocumento.DNI, "30111222",
				LocalDate.of(1994, 3, 20), "F", "Argentina", "analopez@deso.local", "Universitario", false);
		assertThatThrownBy(() -> candidatoDAO.guardar(duplicado))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void subclaseConFlushYSoftDeleteMantieneSuSemantica() {
		Competencia competencia = new Competencia(
				null, "COMP-GEN", "Trabajo en Equipo", "Desc", TipoCompetencia.ACTITUDINAL, false);
		Competencia guardada = competenciaDAO.guardar(competencia);
		entityManager.clear();

		assertThat(competenciaDAO.buscarPorId(guardada.getId())).isPresent();

		guardada.setEliminada(true);
		competenciaDAO.guardar(guardada);
		entityManager.clear();

		assertThat(competenciaDAO.buscarPorId(guardada.getId())).isEmpty();
	}
}
