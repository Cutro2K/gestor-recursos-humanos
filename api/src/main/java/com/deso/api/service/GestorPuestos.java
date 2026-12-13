package com.deso.api.service; 

import com.deso.api.dao.CompetenciaDAO;
import com.deso.api.dao.PuestoDAO;
import com.deso.api.dto.CompetenciaRequeridaDTO;
import com.deso.api.dto.PuestoDetalleDTO;
import com.deso.api.exception.RecursoDuplicadoException;
import com.deso.api.exception.RecursoNoEncontradoException;
import com.deso.api.model.entity.Competencia;
import com.deso.api.model.entity.CompetenciaRequerida;
import com.deso.api.model.entity.Puesto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Gestor de los casos de uso CU 08 (Gestionar Puestos) y CU 09 (Dar de alta Puesto).
 */
@Validated
@Service
public class GestorPuestos implements ServicioPuestos {

    private final PuestoDAO puestoDAO;
    private final CompetenciaDAO competenciaDAO;

    /**
     * Construye el gestor de puestos con sus DAOs inyectados por constructor.
     *
     * @param puestoDAO DAO de acceso a puestos.
     * @param competenciaDAO DAO de acceso a competencias.
     */
    public GestorPuestos(PuestoDAO puestoDAO, CompetenciaDAO competenciaDAO) {
        this.puestoDAO = puestoDAO;
        this.competenciaDAO = competenciaDAO;
    }

    /**
     * Da de alta un puesto con sus competencias requeridas. Los campos obligatorios, longitudes y el
     * rango de las ponderaciones se validan con Bean Validation (@Valid); acá van las reglas que
     * necesitan la base: competencias existentes y sin repetir, y código y nombre únicos.
     *
     * @return DTO del puesto persistido, con su ID y el nombre de cada competencia.
     * @throws IllegalArgumentException     Si una competencia se repite o una ponderación está fuera de rango.
     * @throws RecursoNoEncontradoException Si una competencia no existe o está eliminada.
     * @throws RecursoDuplicadoException    Si el código y/o el nombre ya existen (informa ambos).
     */
    @Override
    @Transactional
    public PuestoDetalleDTO darDeAlta(PuestoDetalleDTO datos) {
        if (datos == null) {
            throw new IllegalArgumentException("Los datos del puesto no pueden ser nulos.");
        }

        String codigo = datos.getCodigo() != null ? datos.getCodigo().strip().toUpperCase(Locale.ROOT) : null;
        String nombre = normalizarTexto(datos.getNombre());

        Puesto puesto = new Puesto();
        puesto.setCodigo(codigo);
        puesto.setNombre(nombre);
        puesto.setDescripcion(normalizarTexto(datos.getDescripcion()));
        puesto.setEmpresa(normalizarTexto(datos.getEmpresa()));
        puesto.setEliminado(false);

        Set<Long> competenciasAgregadas = new HashSet<>();
        for (CompetenciaRequeridaDTO requerida : datos.getCompetencias()) {
            Long competenciaId = requerida.getCompetenciaId();

            if (!competenciasAgregadas.add(competenciaId)) {
                throw new IllegalArgumentException("Cada competencia puede figurar una sola vez en el puesto.");
            }

            // buscarPorId excluye las competencias eliminadas.
            Competencia competencia = competenciaDAO.buscarPorId(competenciaId)
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "No se encontró la competencia con ID " + competenciaId + "."));

            puesto.agregarCompetencia(competencia, requerida.getPonderacionMinima());
        }

        if (!puesto.getCompetencias().stream().allMatch(CompetenciaRequerida::validarRango)) {
            throw new IllegalArgumentException("Las ponderaciones deben estar entre 0 y 10.");
        }

        Map<String, String> duplicados = new LinkedHashMap<>();
        if (codigo != null && puestoDAO.existePorCodigo(codigo)) {
            duplicados.put("codigo", "Ya existe un puesto registrado con el código '" + codigo + "'.");
        }
        if (nombre != null && puestoDAO.existePorNombre(nombre)) {
            duplicados.put("nombre", "Ya existe un puesto registrado con el nombre '" + nombre + "'.");
        }
        if (!duplicados.isEmpty()) {
            throw new RecursoDuplicadoException(duplicados);
        }

        return mapearADTO(puestoDAO.guardar(puesto));
    }

    /**
     * Lista los puestos activos cuyo código, nombre y empresa contienen los textos indicados (CU 08).
     */
    @Override
    @Transactional(readOnly = true)
    public List<PuestoDetalleDTO> buscar(String codigo, String nombre, String empresa) {
        return puestoDAO.buscar(codigo, nombre, empresa)
                .stream()
                .map(this::mapearADTO)
                .toList();
    }

    /**
     * Obtiene un puesto activo por su identificador, con sus competencias requeridas.
     *
     * @throws RecursoNoEncontradoException Si el puesto no existe o está eliminado.
     */
    @Override
    @Transactional(readOnly = true)
    public PuestoDetalleDTO buscarPorId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("El ID del puesto no puede ser nulo.");
        }
        return puestoDAO.buscarPorId(id)
                .map(this::mapearADTO)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el puesto con ID " + id + "."));
    }

    private PuestoDetalleDTO mapearADTO(Puesto entidad) {
        List<CompetenciaRequeridaDTO> competencias = entidad.getCompetencias().stream()
                .map(requerida -> CompetenciaRequeridaDTO.builder()
                        .competenciaId(requerida.getCompetencia().getId())
                        .nombre(requerida.getCompetencia().getNombre())
                        .ponderacionMinima(requerida.getPonderacionMinima())
                        .build())
                .toList();

        return PuestoDetalleDTO.builder()
                .id(entidad.getId())
                .codigo(entidad.getCodigo())
                .nombre(entidad.getNombre())
                .descripcion(entidad.getDescripcion())
                .empresa(entidad.getEmpresa())
                .competencias(competencias)
                .build();
    }

    private String normalizarTexto(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.strip();
        return recortado.isEmpty() ? null : recortado;
    }
}
