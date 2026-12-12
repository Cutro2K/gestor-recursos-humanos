"use client";

import { Fragment, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Spinner, Stack, Surface, useToast } from "react-ui-lib";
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
import {
  agruparPorEstado,
  diferenciaCompetencia,
  filtrarCandidatosPorMerito,
  filtrarEvaluaciones,
  opcionesPuesto,
  ordenarPorPuntaje,
  parsearPonderacionMinima,
} from "./orden-merito-filtros";
import type { CriteriosBusquedaPuesto, FiltrosMerito } from "./orden-merito-filtros";
import styles from "./orden-merito.module.css";

const FORMATO_FECHA = new Intl.DateTimeFormat("es-AR", {
  dateStyle: "short",
  timeStyle: "short",
});

const FORMATO_PUNTAJE = new Intl.NumberFormat("es-AR", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const FORMATO_DIFERENCIA = new Intl.NumberFormat("es-AR", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
  signDisplay: "exceptZero",
});

const SIN_FILTROS_MERITO: FiltrosMerito = { competenciaId: null, minimo: null };

function formatearFecha(iso: string | null): string {
  if (!iso) return "—";
  const fecha = new Date(iso);
  return Number.isNaN(fecha.getTime()) ? iso : FORMATO_FECHA.format(fecha);
}

function formatearPuntaje(valor: number | null): string {
  if (valor === null || valor === undefined) return "—";
  return FORMATO_PUNTAJE.format(valor);
}

function formatearDiferencia(valor: number | null): string {
  if (valor === null) return "—";
  return FORMATO_DIFERENCIA.format(valor);
}

export function OrdenMeritoPanel() {
  const seccion = getSection("orden-merito")!;
  const router = useRouter();
  const toast = useToast();

  const [evaluaciones, setEvaluaciones] = useState<EvaluacionResumen[]>([]);
  const [evaluacionId, setEvaluacionId] = useState<number | null>(null);
  const evaluacionIdRef = useRef<number | null>(null);
  const [ordenMerito, setOrdenMerito] = useState<OrdenMerito | null>(null);

  // Búsqueda de puesto (CU 28): los criterios en edición y los aplicados con [BUSCAR].
  const [criterios, setCriterios] = useState<CriteriosBusquedaPuesto>({ puesto: "", empresa: "" });
  const [criteriosAplicados, setCriteriosAplicados] = useState<CriteriosBusquedaPuesto | null>(null);

  // Filtros de mérito: valores en edición y los aplicados con [APLICAR FILTROS].
  const [competenciaFiltro, setCompetenciaFiltro] = useState("");
  const [minimoFiltro, setMinimoFiltro] = useState("");
  const [errorMinimo, setErrorMinimo] = useState<string | null>(null);
  const [filtrosMerito, setFiltrosMerito] = useState<FiltrosMerito>(SIN_FILTROS_MERITO);

  const [detalleAbierto, setDetalleAbierto] = useState<number | null>(null);

  const [cargandoListado, setCargandoListado] = useState(true);
  const [cargandoOrden, setCargandoOrden] = useState(false);
  const [listadoRevision, setListadoRevision] = useState(0);
  const [ordenRevision, setOrdenRevision] = useState(0);
  const [errorConsulta, setErrorConsulta] = useState<string | null>(null);

  const afterPrintRef = useRef<(() => void) | null>(null);

  const { reportError, feedback, hasRetryError, clearError } = useErrorFeedback({
    retrying: cargandoListado || cargandoOrden,
  });

  const puestos = useMemo(() => opcionesPuesto(evaluaciones), [evaluaciones]);
  const resultadosBusqueda = useMemo(
    () => (criteriosAplicados ? filtrarEvaluaciones(evaluaciones, criteriosAplicados) : []),
    [evaluaciones, criteriosAplicados],
  );

  const candidatosFiltrados = useMemo(
    () => (ordenMerito ? filtrarCandidatosPorMerito(ordenMerito.candidatos, filtrosMerito) : []),
    [ordenMerito, filtrosMerito],
  );
  const idsVisibles = useMemo(
    () => new Set(candidatosFiltrados.map((c) => c.candidatoId)),
    [candidatosFiltrados],
  );
  const cumplenVisibles = useMemo(
    () => ordenMerito?.cumplenMinimos.filter((c) => idsVisibles.has(c.candidatoId)) ?? [],
    [ordenMerito, idsVisibles],
  );
  const noCumplenVisibles = useMemo(
    () => ordenMerito?.noCumplenMinimos.filter((c) => idsVisibles.has(c.candidatoId)) ?? [],
    [ordenMerito, idsVisibles],
  );
  const gruposReporte = useMemo(() => agruparPorEstado(candidatosFiltrados), [candidatosFiltrados]);

  const ocupado = cargandoListado || cargandoOrden;
  const filtrosActivos = filtrosMerito.minimo !== null;

  const recargar = useCallback(() => {
    clearError();
    setErrorConsulta(null);
    setCargandoListado(true);
    setCargandoOrden(false);
    setListadoRevision((n) => n + 1);
  }, [clearError]);

  const limpiarFiltrosMerito = useCallback(() => {
    setCompetenciaFiltro("");
    setMinimoFiltro("");
    setErrorMinimo(null);
    setFiltrosMerito(SIN_FILTROS_MERITO);
  }, []);

  const elegirEvaluacion = useCallback(
    (nuevoId: number | null) => {
      clearError();
      setErrorConsulta(null);
      limpiarFiltrosMerito();
      setDetalleAbierto(null);
      evaluacionIdRef.current = nuevoId;
      setEvaluacionId(nuevoId);
      setOrdenMerito(null);
      setCargandoOrden(nuevoId !== null);
      if (nuevoId !== null) setOrdenRevision((n) => n + 1);
    },
    [clearError, limpiarFiltrosMerito],
  );

  const buscar = useCallback(() => {
    setCriteriosAplicados({ ...criterios });
    elegirEvaluacion(null);
  }, [criterios, elegirEvaluacion]);

  const aplicarFiltros = useCallback(() => {
    const ponderacion = parsearPonderacionMinima(minimoFiltro);
    if (!ponderacion.ok) {
      setErrorMinimo(ponderacion.error);
      return;
    }
    setErrorMinimo(null);
    const competencia = Number(competenciaFiltro);
    setFiltrosMerito({
      competenciaId: competenciaFiltro !== "" && Number.isFinite(competencia) ? competencia : null,
      minimo: ponderacion.valor,
    });
  }, [competenciaFiltro, minimoFiltro]);

  const imprimir = useCallback(() => {
    if (afterPrintRef.current) window.removeEventListener("afterprint", afterPrintRef.current);
    const alTerminar = () => {
      afterPrintRef.current = null;
      toast.success("Reporte impreso", "El reporte fue impreso correctamente.");
    };
    afterPrintRef.current = alTerminar;
    window.addEventListener("afterprint", alTerminar, { once: true });
    window.print();
  }, [toast]);

  useEffect(
    () => () => {
      if (afterPrintRef.current) window.removeEventListener("afterprint", afterPrintRef.current);
    },
    [],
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
          actual !== null && lista.some((e) => e.evaluacionId === actual) ? actual : null;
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
          description="Buscá la evaluación de un puesto y consultá el ranking de candidatos según el cumplimiento de las competencias mínimas (CU 28)."
          actions={
            <div className={styles.acciones}>
              <Button onClick={imprimir} disabled={!ordenMerito || ocupado}>
                <Icon name="award" width="18" height="18" />
                Imprimir reporte
              </Button>
              <Button variant="secondary" onClick={() => router.push("/")}>
                Salir
              </Button>
            </div>
          }
        />
      </div>

      <Surface as="section" bordered padding="lg" layout={false} className={styles.noPrint}>
        <form
          className={styles.selectorRow}
          onSubmit={(e) => {
            e.preventDefault();
            buscar();
          }}
        >
          <div className={styles.campo}>
            <label htmlFor="filtro-puesto" className={styles.etiqueta}>
              Puesto
            </label>
            <select
              id="filtro-puesto"
              className={styles.selectControl}
              disabled={cargandoListado || evaluaciones.length === 0}
              value={criterios.puesto}
              onChange={(e) => setCriterios((c) => ({ ...c, puesto: e.target.value }))}
            >
              <option value="">
                {cargandoListado
                  ? "Cargando evaluaciones…"
                  : evaluaciones.length === 0
                    ? "No hay evaluaciones registradas"
                    : "Todos los puestos"}
              </option>
              {puestos.map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>
          </div>

          <div className={styles.campo}>
            <label htmlFor="filtro-empresa" className={styles.etiqueta}>
              Empresa
            </label>
            <input
              id="filtro-empresa"
              type="text"
              className={styles.selectControl}
              maxLength={100}
              disabled={cargandoListado}
              value={criterios.empresa}
              onChange={(e) => setCriterios((c) => ({ ...c, empresa: e.target.value }))}
              placeholder="Nombre de la empresa"
            />
          </div>

          <div className={styles.acciones}>
            <Button type="submit" disabled={cargandoListado || evaluaciones.length === 0}>
              Buscar
            </Button>
            <Button type="button" variant="secondary" onClick={recargar} disabled={ocupado}>
              Actualizar
            </Button>
          </div>
        </form>

        {criteriosAplicados && (
          <div className={styles.resultadosBusqueda}>
            <span className={styles.metaLabel}>
              Evaluaciones encontradas ({resultadosBusqueda.length})
            </span>
            {resultadosBusqueda.length === 0 ? (
              <p className={styles.vacioBusqueda}>
                No se encontraron evaluaciones para el puesto y la empresa ingresados.
              </p>
            ) : (
              <div className={styles.tableScroll}>
                <table className={styles.table}>
                  <thead>
                    <tr>
                      <th scope="col">Evaluación</th>
                      <th scope="col">Puesto</th>
                      <th scope="col">Empresa</th>
                      <th scope="col">Fecha</th>
                      <th scope="col">Completos</th>
                      <th scope="col">
                        <span className={styles.srOnly}>Acción</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {resultadosBusqueda.map((ev) => {
                      const seleccionada = ev.evaluacionId === evaluacionId;
                      return (
                        <tr key={ev.evaluacionId} data-seleccionada={seleccionada}>
                          <td>#{ev.evaluacionId}</td>
                          <td>
                            <strong>{ev.puestoNombre}</strong>
                          </td>
                          <td>{ev.empresa}</td>
                          <td>{formatearFecha(ev.fechaCreacion)}</td>
                          <td>
                            {ev.cantidadCompletos}/{ev.cantidadCandidatos}
                          </td>
                          <td>
                            <Button
                              size="sm"
                              variant={seleccionada ? "primary" : "secondary"}
                              onClick={() => elegirEvaluacion(ev.evaluacionId)}
                              disabled={ocupado && seleccionada}
                              aria-pressed={seleccionada}
                            >
                              {seleccionada ? "Seleccionada" : "Seleccionar"}
                            </Button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}
      </Surface>

      {ocupado && !ordenMerito && (cargandoListado || evaluacionId !== null) && (
        <Surface
          bordered
          layout={false}
          className={styles.noPrint}
          style={{ minHeight: "220px", display: "grid", placeItems: "center" }}
        >
          <Stack align="center" gap="sm" layout={false}>
            <Spinner size="lg" />
            <p style={{ color: "var(--ui-muted)", fontSize: "0.875rem" }}>
              {cargandoListado ? "Cargando evaluaciones…" : "Calculando orden de mérito…"}
            </p>
          </Stack>
        </Surface>
      )}

      {!ocupado && !errorConsulta && evaluaciones.length === 0 && (
        <Surface bordered layout={false} className={`${styles.emptyState} ${styles.noPrint}`}>
          <div className={styles.emptyIcon}>
            <Icon name="award" width="28" height="28" />
          </div>
          <h3 style={{ fontSize: "1.1rem", fontWeight: 600 }}>Sin evaluaciones disponibles</h3>
          <p style={{ color: "var(--ui-muted)", maxWidth: "420px", fontSize: "0.875rem" }}>
            Todavía no hay evaluaciones generadas para emitir un orden de mérito.
          </p>
        </Surface>
      )}

      {!ocupado && errorConsulta && !ordenMerito && (
        <Surface bordered layout={false} className={`${styles.emptyState} ${styles.noPrint}`}>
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
          <div className={`${styles.summary} ${styles.noPrint}`}>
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

          <Surface as="section" bordered padding="lg" layout={false} className={styles.noPrint}>
            <Stack gap="md" layout={false}>
              <MetadatosEvaluacion ordenMerito={ordenMerito} />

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

          <Surface as="section" bordered padding="lg" layout={false} className={styles.noPrint}>
            <form
              className={styles.selectorRow}
              onSubmit={(e) => {
                e.preventDefault();
                aplicarFiltros();
              }}
            >
              <div className={styles.campo}>
                <label htmlFor="filtro-competencia" className={styles.etiqueta}>
                  Competencia
                </label>
                <select
                  id="filtro-competencia"
                  className={styles.selectControl}
                  value={competenciaFiltro}
                  onChange={(e) => setCompetenciaFiltro(e.target.value)}
                >
                  <option value="">Puntaje total</option>
                  {ordenMerito.competenciasRequeridas.map((comp) => (
                    <option key={comp.modeloCompetenciaId} value={comp.modeloCompetenciaId}>
                      {comp.nombre}
                    </option>
                  ))}
                </select>
              </div>

              <div className={`${styles.campo} ${styles.campoCorto}`}>
                <label htmlFor="filtro-minimo" className={styles.etiqueta}>
                  Ponderación mínima
                </label>
                <input
                  id="filtro-minimo"
                  type="text"
                  inputMode="decimal"
                  maxLength={5}
                  className={styles.selectControl}
                  value={minimoFiltro}
                  aria-invalid={errorMinimo !== null}
                  aria-describedby={errorMinimo ? "filtro-minimo-error" : undefined}
                  onChange={(e) => {
                    setMinimoFiltro(e.target.value);
                    setErrorMinimo(null);
                  }}
                  placeholder="Ej.: 7"
                />
                {errorMinimo && (
                  <span id="filtro-minimo-error" role="alert" className={styles.errorCampo}>
                    {errorMinimo}
                  </span>
                )}
              </div>

              <div className={styles.acciones}>
                <Button type="submit">Aplicar filtros</Button>
                {filtrosActivos && (
                  <Button type="button" variant="secondary" onClick={limpiarFiltrosMerito}>
                    Quitar filtros
                  </Button>
                )}
              </div>
            </form>
          </Surface>

          <div className={styles.noPrint}>
            <Stack gap="lg" layout={false}>
              <TablaOrdenMerito
                idTitulo="orden-merito-cumplen"
                titulo="Candidatos que cumplen todas las competencias mínimas"
                filas={cumplenVisibles}
                vacio={
                  filtrosActivos
                    ? "Ningún candidato que cumple los mínimos alcanza el filtro aplicado."
                    : "Ningún candidato alcanzó todas las ponderaciones mínimas exigidas."
                }
                cargando={ocupado}
                detalleAbierto={detalleAbierto}
                alternarDetalle={(id) => setDetalleAbierto((actual) => (actual === id ? null : id))}
              />

              <TablaOrdenMerito
                idTitulo="orden-merito-no-cumplen"
                titulo="Candidatos que no cumplen los mínimos o están pendientes"
                filas={noCumplenVisibles}
                vacio={
                  filtrosActivos
                    ? "Ningún candidato de este grupo alcanza el filtro aplicado."
                    : "Todos los candidatos evaluados cumplieron las ponderaciones mínimas."
                }
                cargando={ocupado}
                detalleAbierto={detalleAbierto}
                alternarDetalle={(id) => setDetalleAbierto((actual) => (actual === id ? null : id))}
              />
            </Stack>
          </div>

          <ReporteImpreso ordenMerito={ordenMerito} grupos={gruposReporte} filtrosActivos={filtrosActivos} />
        </>
      )}
    </Stack>
  );
}

function MetadatosEvaluacion({ ordenMerito }: { ordenMerito: OrdenMerito }) {
  return (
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
        <span className={styles.metaValue}>{formatearFecha(ordenMerito.fechaEvaluacion)}</span>
      </div>
      <div className={styles.metaItem}>
        <span className={styles.metaLabel}>Fecha de emisión</span>
        <span className={styles.metaValue}>{formatearFecha(ordenMerito.fechaEmision)}</span>
      </div>
    </div>
  );
}

function TablaOrdenMerito({
  idTitulo,
  titulo,
  filas,
  vacio,
  cargando,
  detalleAbierto,
  alternarDetalle,
}: {
  idTitulo: string;
  titulo: string;
  filas: LineaOrdenMerito[];
  vacio: string;
  cargando: boolean;
  detalleAbierto: number | null;
  alternarDetalle: (candidatoId: number) => void;
}) {
  const ordenadas = useMemo(() => ordenarPorPuntaje(filas), [filas]);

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
                <th scope="col">Posición</th>
                <th scope="col">ID Candidato</th>
                <th scope="col">Apellido</th>
                <th scope="col">Nombre</th>
                <th scope="col">Puntaje total</th>
                <th scope="col">
                  <span className={styles.srOnly}>Detalle</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {ordenadas.map((fila) => {
                const abierto = detalleAbierto === fila.candidatoId;
                const idDetalle = `detalle-candidato-${fila.candidatoId}`;
                return (
                  <Fragment key={fila.candidatoId}>
                    <tr>
                      <td>
                        {fila.posicion !== null ? (
                          <span className={styles.posicion}>#{fila.posicion}</span>
                        ) : (
                          "—"
                        )}
                      </td>
                      <td>
                        <span className={styles.codeBadge}>{fila.candidatoId}</span>
                      </td>
                      <td>
                        <strong>{fila.apellido}</strong>
                      </td>
                      <td>{fila.nombre}</td>
                      <td className={styles.puntaje}>{formatearPuntaje(fila.puntajeObtenido)}</td>
                      <td>
                        <Button
                          size="sm"
                          variant="secondary"
                          aria-expanded={abierto}
                          aria-controls={idDetalle}
                          onClick={() => alternarDetalle(fila.candidatoId)}
                        >
                          {abierto ? "Ocultar detalle" : "Ver detalle"}
                        </Button>
                      </td>
                    </tr>
                    {abierto && (
                      <tr id={idDetalle} className={styles.filaDetalle}>
                        <td colSpan={6}>
                          <DetalleCandidato candidato={fila} />
                        </td>
                      </tr>
                    )}
                  </Fragment>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </Surface>
  );
}

function DetalleCandidato({ candidato }: { candidato: LineaOrdenMerito }) {
  if (candidato.competencias.length === 0) {
    return <p className={styles.vacioBusqueda}>El candidato no tiene puntajes por competencia.</p>;
  }
  return (
    <table className={styles.tablaDetalle}>
      <caption className={styles.srOnly}>
        Detalle por competencia de {candidato.apellido}, {candidato.nombre}
      </caption>
      <thead>
        <tr>
          <th scope="col">Competencia</th>
          <th scope="col">Puntaje obtenido</th>
          <th scope="col">Esperado</th>
          <th scope="col">Diferencia</th>
        </tr>
      </thead>
      <tbody>
        {candidato.competencias.map((comp) => {
          const diferencia = diferenciaCompetencia(comp);
          return (
            <tr key={comp.modeloCompetenciaId}>
              <td>{comp.nombre}</td>
              <td className={styles.puntaje}>{formatearPuntaje(comp.puntajeObtenido)}</td>
              <td>{formatearPuntaje(comp.ponderacionMinima)}</td>
              <td
                className={styles.diferencia}
                data-signo={diferencia === null ? "nulo" : diferencia >= 0 ? "positivo" : "negativo"}
              >
                {formatearDiferencia(diferencia)}
              </td>
            </tr>
          );
        })}
      </tbody>
    </table>
  );
}

function ReporteImpreso({
  ordenMerito,
  grupos,
  filtrosActivos,
}: {
  ordenMerito: OrdenMerito;
  grupos: ReturnType<typeof agruparPorEstado>;
  filtrosActivos: boolean;
}) {
  return (
    <section className={styles.soloImpresion} aria-hidden="true">
      <h1 className={styles.reporteTitulo}>Orden de mérito</h1>
      <MetadatosEvaluacion ordenMerito={ordenMerito} />
      {filtrosActivos && (
        <p className={styles.reporteNota}>Reporte emitido con filtros de mérito aplicados.</p>
      )}

      {grupos.length === 0 ? (
        <p className={styles.reporteNota}>No hay candidatos para informar.</p>
      ) : (
        grupos.map((grupo) => (
          <div key={grupo.estado} className={styles.reporteGrupo}>
            <h2 className={styles.reporteGrupoTitulo}>
              Cuestionarios en estado {grupo.etiqueta} ({grupo.candidatos.length})
            </h2>
            <table className={styles.table}>
              <thead>
                <tr>
                  <th scope="col">Posición</th>
                  <th scope="col">ID Candidato</th>
                  <th scope="col">Apellido</th>
                  <th scope="col">Nombre</th>
                  <th scope="col">Puntaje total</th>
                  <th scope="col">Fecha inicio</th>
                  <th scope="col">Fecha fin</th>
                  <th scope="col">Último ingreso</th>
                  <th scope="col">Accesos</th>
                </tr>
              </thead>
              <tbody>
                {grupo.candidatos.map((c) => (
                  <tr key={c.candidatoId}>
                    <td>{c.posicion !== null ? `#${c.posicion}` : "—"}</td>
                    <td>{c.candidatoId}</td>
                    <td>{c.apellido}</td>
                    <td>{c.nombre}</td>
                    <td>{formatearPuntaje(c.puntajeObtenido)}</td>
                    <td>{formatearFecha(c.fechaInicio)}</td>
                    <td>{formatearFecha(c.fechaFin)}</td>
                    <td>{formatearFecha(c.ultimoIngreso)}</td>
                    <td>{c.cantidadAccesos}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ))
      )}
    </section>
  );
}
