"use client";

import { useCallback, useEffect, useState } from "react";
import type { FormEvent, KeyboardEvent } from "react";
import { Button, Modal, Select, Spinner, Stack, Surface, TextField, useToast } from "react-ui-lib";
import { useErrorFeedback } from "@/components/ui/use-error-feedback";
import { ApiError } from "@/service/api";
import { listarCompetencias } from "@/service/competencias";
import type { Competencia } from "@/service/competencias";
import { crearPuesto } from "@/service/puestos";
import {
  LIMITES_PUESTO,
  formatearPonderacion,
  mapearErroresBackendPuesto,
  parsearPonderacion,
  sinErrores,
  validarCompetenciaNueva,
  validarCompetenciasPuesto,
  validarDatosPuesto,
} from "./puesto-validation";
import type {
  CampoPuesto,
  CompetenciaAgregada,
  DatosPuestoForm,
  ErroresDatosPuesto,
} from "./puesto-validation";
import styles from "./puestos.module.css";

const DATOS_INICIALES: DatosPuestoForm = { codigo: "", nombre: "", empresa: "", descripcion: "" };
const NUEVA_INICIAL = { competenciaId: "", ponderacion: "" };

type AltaPuestoModalProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** Se llama cada vez que se registra un puesto, para refrescar el listado. */
  onCreado: () => void;
};

/**
 * CU 09: alta de un puesto con sus datos principales y las competencias que requiere.
 * Es un modal controlado porque el listado lo abre desde más de un botón.
 */
export function AltaPuestoModal({ open, onOpenChange, onCreado }: AltaPuestoModalProps) {
  const toast = useToast();

  const [datos, setDatos] = useState<DatosPuestoForm>(DATOS_INICIALES);
  // Validación en tiempo real: cada campo muestra su error en cuanto se lo deja (o al intentar Aceptar).
  const [tocados, setTocados] = useState<Partial<Record<CampoPuesto, boolean>>>({});
  const [intentoAceptar, setIntentoAceptar] = useState(false);
  const [erroresServidor, setErroresServidor] = useState<ErroresDatosPuesto>({});

  const [catalogo, setCatalogo] = useState<Competencia[]>([]);
  const [cargandoCatalogo, setCargandoCatalogo] = useState(true);
  const [revisionCatalogo, setRevisionCatalogo] = useState(0);

  const [nueva, setNueva] = useState(NUEVA_INICIAL);
  const [intentoAgregar, setIntentoAgregar] = useState(false);
  const [agregadas, setAgregadas] = useState<CompetenciaAgregada[]>([]);
  const [seleccionadas, setSeleccionadas] = useState<Set<number>>(new Set());
  const [errorGrillaServidor, setErrorGrillaServidor] = useState<string>();

  const [guardando, setGuardando] = useState(false);
  const [puestoCreado, setPuestoCreado] = useState<string | null>(null);

  const { reportError, feedback, hasRetryError, clearError } = useErrorFeedback({
    retrying: cargandoCatalogo,
  });

  const recargarCatalogo = useCallback(() => {
    setCargandoCatalogo(true);
    setRevisionCatalogo((r) => r + 1);
  }, []);

  // El catálogo se pide cada vez que se abre el modal, así incluye las competencias recién creadas.
  useEffect(() => {
    if (!open) return;
    const controller = new AbortController();

    void listarCompetencias(undefined, controller.signal)
      .then((data) => {
        if (controller.signal.aborted) return;
        setCatalogo(data);
        clearError();
      })
      .catch((err) => {
        if (controller.signal.aborted) return;
        reportError(err, {
          title: "Error al consultar competencias",
          fallback: "No se pudieron obtener las competencias para armar el puesto.",
          retry: recargarCatalogo,
        });
      })
      .finally(() => {
        if (controller.signal.aborted) return;
        setCargandoCatalogo(false);
      });

    return () => controller.abort();
  }, [open, revisionCatalogo, recargarCatalogo, clearError, reportError]);

  // --- Errores visibles -------------------------------------------------------------------

  const erroresLocales = validarDatosPuesto(datos);
  const erroresDatos: ErroresDatosPuesto = {};
  for (const campo of Object.keys(DATOS_INICIALES) as CampoPuesto[]) {
    const local = intentoAceptar || tocados[campo] ? erroresLocales[campo] : undefined;
    erroresDatos[campo] = erroresServidor[campo] ?? local;
  }

  const erroresNuevaCompletos = validarCompetenciaNueva(nueva.competenciaId, nueva.ponderacion, agregadas);
  // Antes de [Agregar] solo se avisa lo que ya está mal escrito (repetida, fuera de rango), no lo vacío.
  const erroresNueva = {
    competencia: intentoAgregar || nueva.competenciaId ? erroresNuevaCompletos.competencia : undefined,
    ponderacion: intentoAgregar || nueva.ponderacion.trim() ? erroresNuevaCompletos.ponderacion : undefined,
  };

  const errorGrilla = errorGrillaServidor ?? (intentoAceptar ? validarCompetenciasPuesto(agregadas) : undefined);

  // --- Datos principales ------------------------------------------------------------------

  function cambiarDato(campo: CampoPuesto, valor: string) {
    setDatos((prev) => ({ ...prev, [campo]: valor }));
    if (erroresServidor[campo]) {
      setErroresServidor((prev) => ({ ...prev, [campo]: undefined }));
    }
  }

  function tocar(campo: CampoPuesto) {
    setTocados((prev) => (prev[campo] ? prev : { ...prev, [campo]: true }));
  }

  // --- Grilla de competencias -------------------------------------------------------------

  function agregarCompetencia() {
    setIntentoAgregar(true);
    if (!sinErrores(erroresNuevaCompletos)) {
      if (erroresNuevaCompletos.competencia?.startsWith("Competencia repetida")) {
        toast.error("Competencia repetida", erroresNuevaCompletos.competencia);
      } else if (erroresNuevaCompletos.ponderacion?.startsWith("Ponderación fuera de rango")) {
        toast.error("Ponderaciones fuera de rango", erroresNuevaCompletos.ponderacion);
      } else {
        toast.error(
          "Omisión de campos obligatorios",
          erroresNuevaCompletos.competencia ?? erroresNuevaCompletos.ponderacion ?? "Completá la competencia y su ponderación.",
        );
      }
      return;
    }

    const competencia = catalogo.find((c) => String(c.id) === nueva.competenciaId);
    const ponderacion = parsearPonderacion(nueva.ponderacion);
    if (!competencia || ponderacion === null) return;

    setAgregadas((prev) => [
      ...prev,
      { competenciaId: competencia.id, nombre: competencia.nombre, ponderacionMinima: ponderacion },
    ]);
    setNueva(NUEVA_INICIAL);
    setIntentoAgregar(false);
    setErrorGrillaServidor(undefined);
  }

  function agregarConEnter(event: KeyboardEvent) {
    // Enter dentro de la fila de carga agrega la competencia en vez de enviar el formulario.
    if (event.key === "Enter") {
      event.preventDefault();
      agregarCompetencia();
    }
  }

  function alternarSeleccion(competenciaId: number) {
    setSeleccionadas((prev) => {
      const siguiente = new Set(prev);
      if (siguiente.has(competenciaId)) siguiente.delete(competenciaId);
      else siguiente.add(competenciaId);
      return siguiente;
    });
  }

  function alternarTodas() {
    setSeleccionadas((prev) =>
      prev.size === agregadas.length ? new Set() : new Set(agregadas.map((c) => c.competenciaId)),
    );
  }

  function quitarSeleccionadas() {
    setAgregadas((prev) => prev.filter((c) => !seleccionadas.has(c.competenciaId)));
    setSeleccionadas(new Set());
    setErrorGrillaServidor(undefined);
  }

  // --- Aceptar / Cancelar -----------------------------------------------------------------

  function reiniciar() {
    setDatos(DATOS_INICIALES);
    setTocados({});
    setIntentoAceptar(false);
    setErroresServidor({});
    setNueva(NUEVA_INICIAL);
    setIntentoAgregar(false);
    setAgregadas([]);
    setSeleccionadas(new Set());
    setErrorGrillaServidor(undefined);
    setPuestoCreado(null);
  }

  function cerrar() {
    if (guardando) return;
    reiniciar();
    clearError();
    // Al volver a abrir se pide de nuevo el catálogo: arranca mostrando que está cargando.
    setCargandoCatalogo(true);
    onOpenChange(false);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (guardando) return;

    setIntentoAceptar(true);
    if (!sinErrores(erroresLocales) || validarCompetenciasPuesto(agregadas)) {
      toast.error("Omisión de campos obligatorios", "Revisá los campos marcados antes de continuar.");
      return;
    }

    setGuardando(true);
    try {
      const creado = await crearPuesto({
        ...datos,
        competencias: agregadas.map(({ competenciaId, ponderacionMinima }) => ({
          competenciaId,
          ponderacionMinima,
        })),
      });
      setPuestoCreado(`${creado.codigo} - ${creado.nombre}`);
      onCreado();
    } catch (error) {
      if (!(error instanceof ApiError)) {
        reportError(error, {
          title: "Error inesperado",
          fallback: "Ocurrió un error inesperado al registrar el puesto.",
        });
        return;
      }

      const detalle = error.details as { erroresValidacion?: Record<string, string> } | undefined;
      const mapeados = mapearErroresBackendPuesto(detalle?.erroresValidacion, agregadas);
      if (mapeados) {
        setErroresServidor(mapeados.campos);
        setErrorGrillaServidor(mapeados.competencias);
      } else if (error.status === 404) {
        // Una competencia se dio de baja mientras se armaba el puesto: se refresca el combo.
        setErrorGrillaServidor(error.message);
        recargarCatalogo();
      }

      const titulo =
        error.status === 409
          ? "Código/nombre duplicado"
          : error.status === 400 || error.status === 404
            ? "Datos inválidos"
            : "Error al guardar el puesto";
      reportError(error, { title: titulo, fallback: error.message });
    } finally {
      setGuardando(false);
    }
  }

  const todasSeleccionadas = agregadas.length > 0 && seleccionadas.size === agregadas.length;

  return (
    <Modal
      open={open}
      onOpenChange={(abierto) => {
        if (abierto) onOpenChange(true);
        else cerrar();
      }}
      title={puestoCreado ? "Puesto creado" : "Dar de alta Puesto"}
      description={
        puestoCreado
          ? "El puesto se ha creado correctamente."
          : "Registrá un puesto con sus datos principales y las competencias que requiere, cada una con su ponderación mínima de 0 a 10."
      }
      size="lg"
      closeOnEscape={!guardando}
      closeOnOutsideClick={false}
      showCloseButton={!guardando}
      actions={
        puestoCreado ? (
          <>
            <Button key="no" type="button" variant="secondary" onClick={cerrar}>
              No
            </Button>
            <Button key="si" type="button" onClick={reiniciar}>
              Sí
            </Button>
          </>
        ) : hasRetryError ? (
          <Button key="cerrar" type="button" variant="secondary" onClick={cerrar}>
            Cerrar
          </Button>
        ) : (
          <>
            <Button key="cancelar" type="button" variant="secondary" onClick={cerrar} disabled={guardando}>
              Cancelar
            </Button>
            <Button
              key="aceptar"
              type="submit"
              form="form-alta-puesto"
              loading={guardando}
              disabled={guardando}
            >
              {guardando ? "Guardando…" : "Aceptar"}
            </Button>
          </>
        )
      }
    >
      {puestoCreado ? (
        <Surface bordered padding="md">
          <p className="text-base font-medium">
            Se registró el puesto <strong>{puestoCreado}</strong> con sus competencias.
          </p>
          <p className={`${styles.muted} mt-2`}>¿Desea cargar otro?</p>
        </Surface>
      ) : hasRetryError ? (
        feedback
      ) : (
        <form id="form-alta-puesto" className={styles.form} onSubmit={handleSubmit} noValidate>
          <section className={styles.seccion}>
            <h2 className={styles.seccionTitulo}>Datos principales</h2>
            <div className={styles.camposGrid}>
              <TextField
                label="Código *"
                name="codigo"
                uppercase
                value={datos.codigo}
                onChange={(valor) => cambiarDato("codigo", valor)}
                onBlur={() => tocar("codigo")}
                maxLength={LIMITES_PUESTO.codigo}
                error={erroresDatos.codigo}
                placeholder="Ej.: PUE-01"
                autoComplete="off"
                disabled={guardando}
              />
              <TextField
                label="Nombre del puesto *"
                name="nombre"
                value={datos.nombre}
                onChange={(valor) => cambiarDato("nombre", valor)}
                onBlur={() => tocar("nombre")}
                maxLength={LIMITES_PUESTO.nombre}
                error={erroresDatos.nombre}
                placeholder="Ej.: Desarrollador Java Senior"
                autoComplete="off"
                disabled={guardando}
              />
              <TextField
                className={styles.campoAncho}
                label="Empresa *"
                name="empresa"
                value={datos.empresa}
                onChange={(valor) => cambiarDato("empresa", valor)}
                onBlur={() => tocar("empresa")}
                maxLength={LIMITES_PUESTO.empresa}
                error={erroresDatos.empresa}
                placeholder="Empresa a la que pertenece el puesto"
                autoComplete="organization"
                disabled={guardando}
              />
              <div className={`${styles.fieldGroup} ${styles.campoAncho}`}>
                <label htmlFor="puesto-descripcion" className={styles.label}>
                  Descripción *
                </label>
                <textarea
                  id="puesto-descripcion"
                  name="descripcion"
                  className={styles.textarea}
                  placeholder="Responsabilidades y alcance del puesto…"
                  value={datos.descripcion}
                  maxLength={LIMITES_PUESTO.descripcion}
                  aria-invalid={Boolean(erroresDatos.descripcion)}
                  aria-describedby="puesto-descripcion-ayuda"
                  onChange={(e) => cambiarDato("descripcion", e.target.value)}
                  onBlur={() => tocar("descripcion")}
                  disabled={guardando}
                />
                <div id="puesto-descripcion-ayuda" className={styles.charCount}>
                  {datos.descripcion.length} / {LIMITES_PUESTO.descripcion} caracteres
                </div>
                {erroresDatos.descripcion && (
                  <span className={styles.fieldError} role="alert">
                    {erroresDatos.descripcion}
                  </span>
                )}
              </div>
            </div>
          </section>

          <section className={styles.seccion}>
            <div>
              <h2 className={styles.seccionTitulo}>Características del puesto</h2>
              <p className={styles.seccionAyuda}>
                Elegí cada competencia requerida y la ponderación mínima que debe alcanzar el candidato.
              </p>
            </div>

            <div className={styles.agregarFila}>
              <Select
                label="Competencia"
                name="competenciaId"
                value={nueva.competenciaId}
                onChange={(competenciaId) => setNueva((prev) => ({ ...prev, competenciaId }))}
                onKeyDown={agregarConEnter}
                placeholder={
                  cargandoCatalogo
                    ? "Cargando competencias…"
                    : catalogo.length === 0
                      ? "No hay competencias dadas de alta"
                      : "Seleccionar competencia…"
                }
                options={catalogo.map((comp) => ({
                  value: String(comp.id),
                  label: `${comp.codigo} - ${comp.nombre}`,
                }))}
                error={erroresNueva.competencia}
                disabled={guardando || cargandoCatalogo}
              />

              <TextField
                label="Ponderación"
                name="ponderacion"
                inputMode="decimal"
                value={nueva.ponderacion}
                onChange={(ponderacion) => setNueva((prev) => ({ ...prev, ponderacion }))}
                onKeyDown={agregarConEnter}
                error={erroresNueva.ponderacion}
                placeholder="0 a 10"
                autoComplete="off"
                disabled={guardando}
              />
            </div>

            {/* Acciones de la grilla, como en el diseño del CU 009: [Agregar] toma lo cargado
                arriba y [Quitar] saca las filas marcadas. */}
            <div className={styles.grillaAcciones}>
              <span className={styles.muted} aria-live="polite">
                {agregadas.length === 0
                  ? "Sin competencias agregadas"
                  : `${agregadas.length} ${agregadas.length === 1 ? "competencia" : "competencias"}`}
                {seleccionadas.size > 0 && ` · ${seleccionadas.size} seleccionada${seleccionadas.size === 1 ? "" : "s"}`}
              </span>
              <div className={styles.grillaBotones}>
                <Button
                  type="button"
                  variant="secondary"
                  onClick={quitarSeleccionadas}
                  disabled={guardando || seleccionadas.size === 0}
                >
                  Quitar
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  onClick={agregarCompetencia}
                  disabled={guardando || cargandoCatalogo}
                >
                  Agregar
                </Button>
              </div>
            </div>

            {cargandoCatalogo && catalogo.length === 0 ? (
              <Stack direction="row" align="center" gap="sm">
                <Spinner size="sm" />
                <span className={styles.muted}>Cargando catálogo de competencias…</span>
              </Stack>
            ) : agregadas.length === 0 ? (
              <div className={styles.grillaVacia} data-error={Boolean(errorGrilla)}>
                Todavía no agregaste competencias al puesto.
              </div>
            ) : (
              <div className={styles.tableScroll}>
                <table className={styles.table}>
                  <thead>
                    <tr>
                      <th className={styles.celdaSel}>
                        <input
                          type="checkbox"
                          className={styles.checkbox}
                          checked={todasSeleccionadas}
                          onChange={alternarTodas}
                          aria-label="Seleccionar todas las competencias"
                          disabled={guardando}
                        />
                      </th>
                      <th>Competencia</th>
                      <th className={styles.celdaNumero}>Ponderación</th>
                    </tr>
                  </thead>
                  <tbody>
                    {agregadas.map((comp) => {
                      const seleccionada = seleccionadas.has(comp.competenciaId);
                      return (
                        <tr key={comp.competenciaId} data-seleccionada={seleccionada}>
                          <td className={styles.celdaSel}>
                            <input
                              type="checkbox"
                              className={styles.checkbox}
                              checked={seleccionada}
                              onChange={() => alternarSeleccion(comp.competenciaId)}
                              aria-label={`Seleccionar ${comp.nombre}`}
                              disabled={guardando}
                            />
                          </td>
                          <td className={styles.nombre}>{comp.nombre}</td>
                          <td className={styles.celdaNumero}>{formatearPonderacion(comp.ponderacionMinima)}</td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}

            {errorGrilla && (
              <span className={styles.fieldError} role="alert">
                {errorGrilla}
              </span>
            )}
          </section>
        </form>
      )}
    </Modal>
  );
}
