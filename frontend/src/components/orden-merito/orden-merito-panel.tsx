"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { Button, Spinner, Stack, Surface } from "react-ui-lib";
import { Icon } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";
import { useErrorFeedback } from "@/components/ui/use-error-feedback";
import { getSection } from "@/config/sections";
import { listarEvaluaciones, obtenerOrdenMerito } from "@/service/evaluaciones";
import type {
  EvaluacionResumen,
  LineaOrdenMerito,
  OrdenMerito,
} from "@/service/evaluaciones";
import styles from "./orden-merito.module.css";

const ETIQUETAS_ESTADO: Record<LineaOrdenMerito["estado"], string> = {
  ACTIVO: "Activo",
  EN_PROCESO: "En proceso",
  COMPLETO: "Completo",
  INCOMPLETO: "Incompleto",
  SIN_CONTESTAR: "Sin contestar",
};

const FORMATO_FECHA = new Intl.DateTimeFormat("es-AR", {
  dateStyle: "short",
  timeStyle: "short",
});

const FORMATO_PUNTAJE = new Intl.NumberFormat("es-AR", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

function formatearFecha(iso: string | null): string {
  if (!iso) return "—";
  const fecha = new Date(iso);
  return Number.isNaN(fecha.getTime()) ? iso : FORMATO_FECHA.format(fecha);
}

function formatearPuntaje(valor: number | null): string {
  if (valor === null || valor === undefined) return "—";
  return FORMATO_PUNTAJE.format(valor);
}

export function OrdenMeritoPanel() {
  const seccion = getSection("orden-merito")!;

  const [evaluaciones, setEvaluaciones] = useState<EvaluacionResumen[]>([]);
  const [evaluacionId, setEvaluacionId] = useState<number | null>(null);
  const evaluacionIdRef = useRef<number | null>(null);
  const [ordenMerito, setOrdenMerito] = useState<OrdenMerito | null>(null);

  const [cargandoListado, setCargandoListado] = useState(true);
  const [cargandoOrden, setCargandoOrden] = useState(false);
  const [listadoRevision, setListadoRevision] = useState(0);
  const [ordenRevision, setOrdenRevision] = useState(0);
  const [errorConsulta, setErrorConsulta] = useState<string | null>(null);

  const { reportError, feedback, hasRetryError, clearError } = useErrorFeedback({
    retrying: cargandoListado || cargandoOrden,
  });

  const recargar = useCallback(() => {
    clearError();
    setErrorConsulta(null);
    setCargandoListado(true);
    setCargandoOrden(false);
    setListadoRevision((n) => n + 1);
  }, [clearError]);

  const elegirEvaluacion = useCallback(
    (valorRaw: string) => {
      const valor = Number(valorRaw);
      const nuevoId = Number.isFinite(valor) && valor > 0 ? valor : null;
      clearError();
      setErrorConsulta(null);
      evaluacionIdRef.current = nuevoId;
      setEvaluacionId(nuevoId);
      setCargandoOrden(nuevoId !== null);
      if (nuevoId === null) {
        setOrdenMerito(null);
      }
    },
    [clearError],
  );

  useEffect(() => {
    const controller = new AbortController();

    void listarEvaluaciones(controller.signal)
      .then((lista) => {
        if (controller.signal.aborted) return;
        clearError();
        setErrorConsulta(null);
        setEvaluaciones(lista);
        const actual = evaluacionIdRef.current;
        const siguiente =
          actual !== null && lista.some((e) => e.evaluacionId === actual)
            ? actual
            : (lista[0]?.evaluacionId ?? null);
        evaluacionIdRef.current = siguiente;
        setEvaluacionId(siguiente);
        if (siguiente === null) {
          setOrdenMerito(null);
          setCargandoOrden(false);
        } else {
          // Dispara la consulta del orden recién cuando termina el listado (evita carreras con Actualizar).
          setCargandoOrden(true);
          setOrdenRevision((n) => n + 1);
        }
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        const mensaje =
          error instanceof Error
            ? error.message
            : "No se pudieron obtener las evaluaciones del servidor.";
        setEvaluaciones([]);
        evaluacionIdRef.current = null;
        setEvaluacionId(null);
        setOrdenMerito(null);
        setCargandoOrden(false);
        setErrorConsulta(mensaje);
        reportError(error, {
          title: "Error al consultar evaluaciones",
          fallback: "No se pudieron obtener las evaluaciones del servidor.",
          retry: recargar,
        });
      })
      .finally(() => {
        if (!controller.signal.aborted) setCargandoListado(false);
      });

    return () => controller.abort();
  }, [listadoRevision, clearError, reportError, recargar]);

  useEffect(() => {
    if (evaluacionId === null) {
      return;
    }

    const controller = new AbortController();

    void obtenerOrdenMerito(evaluacionId, controller.signal)
      .then((resultado) => {
        if (controller.signal.aborted) return;
        clearError();
        setErrorConsulta(null);
        setOrdenMerito(resultado);
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        const mensaje =
          error instanceof Error
            ? error.message
            : "No se pudo calcular el orden de mérito para la evaluación seleccionada.";
        setOrdenMerito(null);
        setErrorConsulta(mensaje);
        reportError(error, {
          title: "No pudimos emitir el orden de mérito",
          fallback: "No se pudo calcular el orden de mérito para la evaluación seleccionada.",
          retry: recargar,
        });
      })
      .finally(() => {
        if (!controller.signal.aborted) setCargandoOrden(false);
      });

    return () => controller.abort();
  }, [evaluacionId, ordenRevision, clearError, reportError, recargar]);

  if (hasRetryError) {
    return feedback;
  }

  return (
    <Stack gap="lg" className={styles.theme} layout={false}>
      <div className={styles.noPrint}>
        <PageHeader
          eyebrow={seccion.group}
          title={seccion.title}
          description="Consultá el ranking de candidatos evaluados clasificados según el cumplimiento de las competencias mínimas del puesto (CU 28)."
          actions={
            <Button
              onClick={() => window.print()}
              disabled={!ordenMerito || cargandoListado || cargandoOrden}
            >
              <Icon name="award" width="18" height="18" />
              Imprimir orden de mérito
            </Button>
          }
        />
      </div>

      <Surface as="section" bordered padding="lg" layout={false} className={styles.noPrint}>
        <div className={styles.selectorRow}>
          <div className={styles.campo}>
            <label htmlFor="selector-evaluacion" className={styles.etiqueta}>
              Evaluación / Función o puesto
            </label>
            <select
              id="selector-evaluacion"
              className={styles.selectControl}
              disabled={cargandoListado || evaluaciones.length === 0}
              value={evaluacionId ?? ""}
              onChange={(e) => elegirEvaluacion(e.target.value)}
            >
              {evaluaciones.length === 0 ? (
                <option value="">
                  {cargandoListado
                    ? "Cargando evaluaciones…"
                    : "No hay evaluaciones registradas"}
                </option>
              ) : (
                evaluaciones.map((ev) => (
                  <option key={ev.evaluacionId} value={ev.evaluacionId}>
                    #{ev.evaluacionId} — {ev.puestoNombre} ({ev.empresa}) · {ev.cantidadCompletos}/
                    {ev.cantidadCandidatos} completos · {formatearFecha(ev.fechaCreacion)}
                  </option>
                ))
              )}
            </select>
          </div>

          <div className={styles.acciones}>
            <Button
              variant="secondary"
              onClick={recargar}
              disabled={cargandoListado || cargandoOrden}
            >
              Actualizar
            </Button>
          </div>
        </div>
      </Surface>

      {(cargandoListado || cargandoOrden) && !ordenMerito && (
        <Surface bordered layout={false} style={{ minHeight: "220px", display: "grid", placeItems: "center" }}>
          <Stack align="center" gap="sm" layout={false}>
            <Spinner size="lg" />
            <p style={{ color: "var(--ui-muted)", fontSize: "0.875rem" }}>
              Calculando orden de mérito…
            </p>
          </Stack>
        </Surface>
      )}

      {!cargandoListado && !cargandoOrden && !errorConsulta && evaluaciones.length === 0 && (
        <Surface bordered layout={false} className={styles.emptyState}>
          <div className={styles.emptyIcon}>
            <Icon name="award" width="28" height="28" />
          </div>
          <h3 style={{ fontSize: "1.1rem", fontWeight: 600 }}>Sin evaluaciones disponibles</h3>
          <p style={{ color: "var(--ui-muted)", maxWidth: "420px", fontSize: "0.875rem" }}>
            Todavía no hay evaluaciones generadas para emitir un orden de mérito.
          </p>
        </Surface>
      )}

      {!cargandoListado && !cargandoOrden && errorConsulta && !ordenMerito && (
        <Surface bordered layout={false} className={styles.emptyState}>
          <div className={styles.emptyIcon}>
            <Icon name="info" width="28" height="28" />
          </div>
          <h3 style={{ fontSize: "1.1rem", fontWeight: 600 }}>No pudimos mostrar el orden de mérito</h3>
          <p role="alert" style={{ color: "var(--ui-muted)", maxWidth: "460px", fontSize: "0.875rem" }}>
            {errorConsulta}
          </p>
          <Button variant="secondary" onClick={recargar}>
            Reintentar
          </Button>
        </Surface>
      )}

      {ordenMerito && (
        <>
          <div className={styles.summary}>
            <div className={styles.summaryCard}>
              <span className={styles.summaryLabel}>Total evaluados</span>
              <span className={styles.summaryNumber}>{ordenMerito.candidatos.length}</span>
            </div>
            <div className={styles.summaryCard}>
              <span className={styles.summaryLabel}>Cumplen mínimos</span>
              <span className={`${styles.summaryNumber} ${styles.summaryOk}`}>
                {ordenMerito.cumplenMinimos.length}
              </span>
            </div>
            <div className={styles.summaryCard}>
              <span className={styles.summaryLabel}>No cumplen / pendientes</span>
              <span className={`${styles.summaryNumber} ${styles.summaryFail}`}>
                {ordenMerito.noCumplenMinimos.length}
              </span>
            </div>
          </div>

          <Surface as="section" bordered padding="lg" layout={false}>
            <Stack gap="md" layout={false}>
              <div className={styles.metaGrid}>
                <div className={styles.metaItem}>
                  <span className={styles.metaLabel}>Función o puesto</span>
                  <span className={styles.metaValue}>
                    {ordenMerito.puestoCodigo} — {ordenMerito.puestoNombre}
                  </span>
                </div>
                <div className={styles.metaItem}>
                  <span className={styles.metaLabel}>Empresa</span>
                  <span className={styles.metaValue}>{ordenMerito.empresa}</span>
                </div>
                <div className={styles.metaItem}>
                  <span className={styles.metaLabel}>Fecha de evaluación</span>
                  <span className={styles.metaValue}>
                    {formatearFecha(ordenMerito.fechaEvaluacion)}
                  </span>
                </div>
                <div className={styles.metaItem}>
                  <span className={styles.metaLabel}>Fecha de emisión</span>
                  <span className={styles.metaValue}>
                    {formatearFecha(ordenMerito.fechaEmision)}
                  </span>
                </div>
              </div>

              {ordenMerito.competenciasRequeridas.length > 0 && (
                <div>
                  <span className={styles.metaLabel}>Competencias y ponderaciones mínimas exigidas</span>
                  <div className={styles.chipsCompetencias}>
                    {ordenMerito.competenciasRequeridas.map((comp) => (
                      <span key={comp.modeloCompetenciaId} className={styles.chipCompetencia}>
                        <strong>{comp.nombre}</strong>
                        <span>Mín: {formatearPuntaje(comp.ponderacionMinima)}</span>
                      </span>
                    ))}
                  </div>
                </div>
              )}
            </Stack>
          </Surface>

          <TablaOrdenMerito
            idTitulo="orden-merito-cumplen"
            titulo="Candidatos que cumplen todas las competencias mínimas"
            filas={ordenMerito.cumplenMinimos}
            vacio="Ningún candidato alcanzó todas las ponderaciones mínimas exigidas."
            mostrarPosicion
            cargando={cargandoListado || cargandoOrden}
          />

          <TablaOrdenMerito
            idTitulo="orden-merito-no-cumplen"
            titulo="Candidatos que no cumplen los mínimos o están pendientes"
            filas={ordenMerito.noCumplenMinimos}
            vacio="Todos los candidatos evaluados cumplieron las ponderaciones mínimas."
            mostrarPosicion={false}
            cargando={cargandoListado || cargandoOrden}
          />
        </>
      )}
    </Stack>
  );
}

function TablaOrdenMerito({
  idTitulo,
  titulo,
  filas,
  vacio,
  mostrarPosicion,
  cargando,
}: {
  idTitulo: string;
  titulo: string;
  filas: LineaOrdenMerito[];
  vacio: string;
  mostrarPosicion: boolean;
  cargando: boolean;
}) {
  return (
    <Surface as="section" bordered padding="none" layout={false} aria-labelledby={idTitulo}>
      <div className={styles.encabezadoGrilla}>
        <h2 id={idTitulo} className="font-semibold">
          {titulo}
        </h2>
        <span className={styles.sectionCount}>
          {filas.length} {filas.length === 1 ? "candidato" : "candidatos"}
        </span>
      </div>

      {filas.length === 0 ? (
        <div className={styles.vacioTabla}>{vacio}</div>
      ) : (
        <div className={styles.tableScroll} data-cargando={cargando} aria-busy={cargando}>
          <table className={styles.table}>
            <thead>
              <tr>
                {mostrarPosicion && <th scope="col">Posición</th>}
                <th scope="col">Candidato</th>
                <th scope="col">Documento</th>
                <th scope="col">Estado</th>
                <th scope="col">Puntaje total</th>
                <th scope="col">Detalle por competencia</th>
                <th scope="col">Último ingreso</th>
              </tr>
            </thead>
            <tbody>
              {filas.map((fila) => (
                <tr key={fila.candidatoId}>
                  {mostrarPosicion && (
                    <td>
                      <span className={styles.posicion}>#{fila.posicion}</span>
                    </td>
                  )}
                  <td>
                    <strong>
                      {fila.apellido}, {fila.nombre}
                    </strong>
                  </td>
                  <td>
                    <span className={styles.codeBadge}>
                      {fila.tipoDocumento} {fila.nroDocumento}
                    </span>
                  </td>
                  <td>
                    <span className={styles.estadoPill}>
                      {ETIQUETAS_ESTADO[fila.estado] ?? fila.estado}
                    </span>
                  </td>
                  <td className={styles.puntaje}>{formatearPuntaje(fila.puntajeObtenido)}</td>
                  <td>
                    <div className={styles.detalleCompetencias}>
                      {fila.competencias.map((comp) => (
                        <span
                          key={comp.modeloCompetenciaId}
                          className={styles.puntajeComp}
                          data-aprobada={comp.aprobada}
                          title={`Mínimo requerido: ${formatearPuntaje(comp.ponderacionMinima)}`}
                        >
                          <span>{comp.nombre}:</span>
                          <strong>{formatearPuntaje(comp.puntajeObtenido)}</strong>
                        </span>
                      ))}
                    </div>
                  </td>
                  <td>{formatearFecha(fila.ultimoIngreso)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Surface>
  );
}
