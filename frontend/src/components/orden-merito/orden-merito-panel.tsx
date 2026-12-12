"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Select, Spinner, Stack, Surface, TextField, useToast } from "react-ui-lib";
import { Icon } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";
import { Tabla, TablaVacia } from "@/components/ui/tabla/tabla";
import type { ColumnaTabla } from "@/components/ui/tabla/tabla";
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
            <Select
              label="Puesto"
              name="puesto"
              disabled={cargandoListado || evaluaciones.length === 0}
              value={criterios.puesto}
              onChange={(puesto) => setCriterios((c) => ({ ...c, puesto }))}
              placeholder={
                cargandoListado
                  ? "Cargando evaluaciones…"
                  : evaluaciones.length === 0
                    ? "No hay evaluaciones registradas"
                    : "Todos los puestos"
              }
              options={puestos.map((p) => ({ value: p, label: p }))}
            />
          </div>

          <div className={styles.campo}>
            <TextField
              label="Empresa"
              name="empresa"
              maxLength={100}
              disabled={cargandoListado}
              value={criterios.empresa}
              onChange={(empresa) => setCriterios((c) => ({ ...c, empresa }))}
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
              <TablaVacia
                icono="briefcase"
                titulo="Sin resultados"
                descripcion="No se encontraron evaluaciones para el puesto y la empresa ingresados."
              />
            ) : (
              <Tabla
                etiqueta="Evaluaciones encontradas"
                descripcion="Evaluaciones que coinciden con el puesto y la empresa ingresados."
                filas={resultadosBusqueda}
                claveFila={(ev) => ev.evaluacionId}
                filaResaltada={(ev) => ev.evaluacionId === evaluacionId}
                columnas={[
                  {
                    id: "evaluacion",
                    encabezado: "Evaluación",
                    tipo: "codigo",
                    celda: (ev) => `#${ev.evaluacionId}`,
                  },
                  { id: "puesto", encabezado: "Puesto", tipo: "principal", celda: (ev) => ev.puestoNombre },
                  { id: "empresa", encabezado: "Empresa", celda: (ev) => ev.empresa },
                  {
                    id: "fecha",
                    encabezado: "Fecha",
                    tipo: "fecha",
                    celda: (ev) => formatearFecha(ev.fechaCreacion),
                  },
                  {
                    id: "completos",
                    encabezado: "Completos",
                    tipo: "numero",
                    celda: (ev) => `${ev.cantidadCompletos}/${ev.cantidadCandidatos}`,
                  },
                  {
                    id: "accion",
                    encabezado: "Acción",
                    encabezadoOculto: true,
                    tipo: "accion",
                    celda: (ev) => {
                      const seleccionada = ev.evaluacionId === evaluacionId;
                      return (
                        <Button
                          size="sm"
                          variant={seleccionada ? "primary" : "secondary"}
                          onClick={() => elegirEvaluacion(ev.evaluacionId)}
                          disabled={ocupado && seleccionada}
                          aria-pressed={seleccionada}
                        >
                          {seleccionada ? "Seleccionada" : "Seleccionar"}
                        </Button>
                      );
                    },
                  },
                ]}
              />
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
          <h3 className="text-lg font-semibold">Sin evaluaciones disponibles</h3>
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
          <h3 className="text-lg font-semibold">No pudimos mostrar el orden de mérito</h3>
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
                <Select
                  label="Competencia"
                  name="competencia"
                  value={competenciaFiltro}
                  onChange={setCompetenciaFiltro}
                  placeholder="Puntaje total"
                  options={ordenMerito.competenciasRequeridas.map((comp) => ({
                    value: String(comp.modeloCompetenciaId),
                    label: comp.nombre,
                  }))}
                />
              </div>

              <div className={`${styles.campo} ${styles.campoCorto}`}>
                <TextField
                  label="Ponderación mínima"
                  name="minimo"
                  inputMode="decimal"
                  maxLength={5}
                  value={minimoFiltro}
                  error={errorMinimo ?? undefined}
                  onChange={(valor) => {
                    setMinimoFiltro(valor);
                    setErrorMinimo(null);
                  }}
                  placeholder="Ej.: 7"
                />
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

function idDetalleCandidato(candidatoId: number) {
  return `detalle-candidato-${candidatoId}`;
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
        <TablaVacia icono="users" titulo="Sin candidatos" descripcion={vacio} />
      ) : (
        <Tabla
          className="mx-4 mb-4"
          etiqueta={titulo}
          filas={ordenadas}
          claveFila={(fila) => fila.candidatoId}
          cargando={cargando}
          detalle={(fila) =>
            detalleAbierto === fila.candidatoId ? (
              <div id={idDetalleCandidato(fila.candidatoId)}>
                <DetalleCandidato candidato={fila} />
              </div>
            ) : null
          }
          columnas={[
            {
              id: "posicion",
              encabezado: "Posición",
              tipo: "numero",
              celda: (fila) =>
                fila.posicion !== null ? <span className={styles.posicion}>#{fila.posicion}</span> : "—",
            },
            { id: "candidato", encabezado: "ID Candidato", tipo: "codigo", celda: (fila) => fila.candidatoId },
            { id: "apellido", encabezado: "Apellido", tipo: "principal", celda: (fila) => fila.apellido },
            { id: "nombre", encabezado: "Nombre", celda: (fila) => fila.nombre },
            {
              id: "puntaje",
              encabezado: "Puntaje total",
              tipo: "numero",
              className: styles.puntaje,
              celda: (fila) => formatearPuntaje(fila.puntajeObtenido),
            },
            {
              id: "detalle",
              encabezado: "Detalle",
              encabezadoOculto: true,
              tipo: "accion",
              celda: (fila) => {
                const abierto = detalleAbierto === fila.candidatoId;
                return (
                  <Button
                    size="sm"
                    variant="secondary"
                    aria-expanded={abierto}
                    aria-controls={idDetalleCandidato(fila.candidatoId)}
                    onClick={() => alternarDetalle(fila.candidatoId)}
                  >
                    {abierto ? "Ocultar detalle" : "Ver detalle"}
                  </Button>
                );
              },
            },
          ]}
        />
      )}
    </Surface>
  );
}

function DetalleCandidato({ candidato }: { candidato: LineaOrdenMerito }) {
  if (candidato.competencias.length === 0) {
    return <p className={styles.vacioBusqueda}>El candidato no tiene puntajes por competencia.</p>;
  }
  const nombre = `${candidato.apellido}, ${candidato.nombre}`;
  return (
    <Tabla
      className={styles.tablaDetalle}
      etiqueta={`Detalle por competencia de ${nombre}`}
      descripcion={`Detalle por competencia de ${nombre}`}
      filas={candidato.competencias}
      claveFila={(comp) => comp.modeloCompetenciaId}
      columnas={[
        { id: "competencia", encabezado: "Competencia", tipo: "principal", celda: (comp) => comp.nombre },
        {
          id: "obtenido",
          encabezado: "Puntaje obtenido",
          tipo: "numero",
          className: styles.puntaje,
          celda: (comp) => formatearPuntaje(comp.puntajeObtenido),
        },
        {
          id: "esperado",
          encabezado: "Esperado",
          tipo: "numero",
          celda: (comp) => formatearPuntaje(comp.ponderacionMinima),
        },
        {
          id: "diferencia",
          encabezado: "Diferencia",
          tipo: "numero",
          celda: (comp) => {
            const diferencia = diferenciaCompetencia(comp);
            return (
              <span
                className={styles.diferencia}
                data-signo={diferencia === null ? "nulo" : diferencia >= 0 ? "positivo" : "negativo"}
              >
                {formatearDiferencia(diferencia)}
              </span>
            );
          },
        },
      ]}
    />
  );
}

/** Columnas de las tablas por estado del reporte impreso (CU 28). */
const COLUMNAS_REPORTE: ColumnaTabla<LineaOrdenMerito>[] = [
  {
    id: "posicion",
    encabezado: "Posición",
    tipo: "numero",
    celda: (c) => (c.posicion !== null ? `#${c.posicion}` : "—"),
  },
  { id: "candidato", encabezado: "ID Candidato", tipo: "codigo", celda: (c) => c.candidatoId },
  { id: "apellido", encabezado: "Apellido", tipo: "principal", celda: (c) => c.apellido },
  { id: "nombre", encabezado: "Nombre", celda: (c) => c.nombre },
  {
    id: "puntaje",
    encabezado: "Puntaje total",
    tipo: "numero",
    celda: (c) => formatearPuntaje(c.puntajeObtenido),
  },
  { id: "inicio", encabezado: "Fecha inicio", tipo: "fecha", celda: (c) => formatearFecha(c.fechaInicio) },
  { id: "fin", encabezado: "Fecha fin", tipo: "fecha", celda: (c) => formatearFecha(c.fechaFin) },
  {
    id: "ultimo-ingreso",
    encabezado: "Último ingreso",
    tipo: "fecha",
    celda: (c) => formatearFecha(c.ultimoIngreso),
  },
  { id: "accesos", encabezado: "Accesos", tipo: "numero", celda: (c) => c.cantidadAccesos },
];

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
            <Tabla
              className={styles.tablaReporte}
              etiqueta={`Cuestionarios en estado ${grupo.etiqueta}`}
              filas={grupo.candidatos}
              claveFila={(c) => c.candidatoId}
              columnas={COLUMNAS_REPORTE}
            />
          </div>
        ))
      )}
    </section>
  );
}
