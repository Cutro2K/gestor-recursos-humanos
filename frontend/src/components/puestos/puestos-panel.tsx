"use client";

import { useCallback, useEffect, useState } from "react";
import { Button, Spinner, Stack, Surface, TextField } from "react-ui-lib";
import { CriteriosBusqueda } from "@/components/ui/criterios-busqueda";
import type { CriterioAplicado } from "@/components/ui/criterios-busqueda";
import { Icon } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";
import { useErrorFeedback } from "@/components/ui/use-error-feedback";
import { listarPuestosCatalogo } from "@/service/puestos";
import type { FiltrosPuestos, Puesto } from "@/service/puestos";
import { AltaPuestoModal } from "./alta-puesto-modal";
import { LIMITES_PUESTO, formatearPonderacion } from "./puesto-validation";
import styles from "./puestos.module.css";

type Criterio = keyof FiltrosPuestos;

const FILTROS_INICIALES: Required<FiltrosPuestos> = { codigo: "", nombre: "", empresa: "" };

const ETIQUETAS: Record<Criterio, string> = {
  codigo: "Código",
  nombre: "Nombre",
  empresa: "Empresa",
};

function normalizar(filtros: FiltrosPuestos): Required<FiltrosPuestos> {
  return {
    codigo: filtros.codigo?.trim() ?? "",
    nombre: filtros.nombre?.trim() ?? "",
    empresa: filtros.empresa?.trim() ?? "",
  };
}

function tieneFiltros(filtros: FiltrosPuestos) {
  return Boolean(filtros.codigo?.trim() || filtros.nombre?.trim() || filtros.empresa?.trim());
}

/** Listado de puestos con criterios de búsqueda (contiene) y acceso al alta (CU 09). */
export function PuestosPanel() {
  const [altaAbierta, setAltaAbierta] = useState(false);
  const [borrador, setBorrador] = useState<Required<FiltrosPuestos>>(FILTROS_INICIALES);
  const [consulta, setConsulta] = useState({ filtros: FILTROS_INICIALES, revision: 0 });
  const [puestos, setPuestos] = useState<Puesto[]>([]);
  const [cargando, setCargando] = useState(true);

  const { reportError, feedback, hasRetryError, clearError } = useErrorFeedback({ retrying: cargando });

  const recargar = useCallback(() => {
    setCargando(true);
    setConsulta((anterior) => ({ ...anterior, revision: anterior.revision + 1 }));
  }, []);

  useEffect(() => {
    const controller = new AbortController();

    void listarPuestosCatalogo(consulta.filtros, controller.signal)
      .then((data) => {
        if (controller.signal.aborted) return;
        setPuestos(data);
        clearError();
      })
      .catch((err) => {
        if (controller.signal.aborted) return;
        setPuestos([]);
        reportError(err, {
          title: "Error al consultar puestos",
          fallback: "No se pudieron obtener los puestos del servidor.",
          retry: recargar,
        });
      })
      .finally(() => {
        if (controller.signal.aborted) return;
        setCargando(false);
      });

    return () => controller.abort();
  }, [consulta, recargar, clearError, reportError]);

  function aplicar(filtros: FiltrosPuestos) {
    setCargando(true);
    setConsulta((prev) => ({ filtros: normalizar(filtros), revision: prev.revision + 1 }));
  }

  function limpiar() {
    setBorrador(FILTROS_INICIALES);
    aplicar(FILTROS_INICIALES);
  }

  function quitarCriterio(criterio: Criterio) {
    setBorrador((prev) => ({ ...prev, [criterio]: "" }));
    aplicar({ ...consulta.filtros, [criterio]: "" });
  }

  const irAlAlta = () => setAltaAbierta(true);
  const hayFiltrosAplicados = tieneFiltros(consulta.filtros);

  const aplicados: CriterioAplicado[] = (Object.keys(ETIQUETAS) as Criterio[])
    .filter((criterio) => consulta.filtros[criterio])
    .map((criterio) => ({
      clave: criterio,
      etiqueta: ETIQUETAS[criterio],
      valor: `“${consulta.filtros[criterio]}”`,
      onQuitar: () => quitarCriterio(criterio),
    }));

  if (hasRetryError) {
    return feedback;
  }

  return (
    <Stack gap="lg" layout={false}>
      <AltaPuestoModal open={altaAbierta} onOpenChange={setAltaAbierta} onCreado={recargar} />

      <PageHeader
        eyebrow="Catálogos"
        title="Puestos"
        description="Consultá los puestos registrados con las competencias que requiere cada uno y dá de alta nuevos perfiles (CU 09)."
        actions={<Button onClick={irAlAlta}>Nuevo puesto</Button>}
      />

      <CriteriosBusqueda
        campos={
          <>
            <TextField
              label="Código"
              name="codigo"
              uppercase
              value={borrador.codigo}
              onChange={(codigo) => setBorrador((prev) => ({ ...prev, codigo }))}
              maxLength={LIMITES_PUESTO.codigo}
              placeholder="Ej.: PUE-01"
              autoComplete="off"
            />
            <TextField
              label="Nombre del puesto"
              name="nombre"
              value={borrador.nombre}
              onChange={(nombre) => setBorrador((prev) => ({ ...prev, nombre }))}
              maxLength={LIMITES_PUESTO.nombre}
              placeholder="Contiene…"
              autoComplete="off"
            />
            <TextField
              label="Empresa"
              name="empresa"
              value={borrador.empresa}
              onChange={(empresa) => setBorrador((prev) => ({ ...prev, empresa }))}
              maxLength={LIMITES_PUESTO.empresa}
              placeholder="Contiene…"
              autoComplete="off"
            />
          </>
        }
        onBuscar={() => aplicar(borrador)}
        onLimpiar={limpiar}
        puedeLimpiar={tieneFiltros(borrador) || hayFiltrosAplicados}
        aplicados={aplicados}
        sinCriterios="Mostrando todos los puestos"
        resumen={cargando ? "Buscando…" : `${puestos.length} ${puestos.length === 1 ? "resultado" : "resultados"}`}
      />

      {cargando && puestos.length === 0 ? (
        <Surface bordered style={{ minHeight: "220px", display: "grid", placeItems: "center" }}>
          <Stack align="center" gap="sm">
            <Spinner size="lg" />
            <p className={styles.muted}>Cargando puestos…</p>
          </Stack>
        </Surface>
      ) : puestos.length === 0 ? (
        <Surface bordered layout={false} className={styles.emptyState}>
          <div className={styles.emptyIcon}>
            <Icon name="briefcase" width="28" height="28" />
          </div>
          <h3 style={{ fontSize: "1.1rem", fontWeight: 600 }}>No se encontraron puestos</h3>
          <p className={styles.muted} style={{ maxWidth: "400px" }}>
            {hayFiltrosAplicados
              ? "No se encontraron resultados para los criterios ingresados."
              : "Todavía no se dieron de alta puestos en el sistema."}
          </p>
          {hayFiltrosAplicados ? (
            <Button variant="secondary" onClick={limpiar}>
              Limpiar filtros
            </Button>
          ) : (
            <Button onClick={irAlAlta}>Nuevo puesto</Button>
          )}
        </Surface>
      ) : (
        <div className={styles.tableScroll} data-cargando={cargando} aria-busy={cargando}>
          <table className={styles.table}>
            <thead>
              <tr>
                <th style={{ width: "130px" }}>Código</th>
                <th>Nombre del puesto</th>
                <th>Empresa</th>
                <th>Competencias requeridas</th>
              </tr>
            </thead>
            <tbody>
              {puestos.map((puesto) => (
                <tr key={puesto.id}>
                  <td>
                    <span className={styles.codeBadge}>{puesto.codigo}</span>
                  </td>
                  <td className={styles.nombre}>{puesto.nombre}</td>
                  <td>{puesto.empresa}</td>
                  <td>
                    <div className={styles.competenciasLista}>
                      {puesto.competencias.map((comp) => (
                        <span key={comp.competenciaId} className={styles.chip}>
                          {comp.nombre} · {formatearPonderacion(comp.ponderacionMinima)}
                        </span>
                      ))}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Stack>
  );
}
