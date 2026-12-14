"use client";

import { useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import { Button, Modal, Select, Spinner, Stack, TextArea, TextField, useToast } from "react-ui-lib";
import { IconoIa } from "@/components/ui/icono-ia";
import { Tabla } from "@/components/ui/tabla/tabla";
import { ApiError } from "@/service/api";
import {
  crearPregunta,
  generarBorradorPregunta,
  listarCompetencias,
  listarFactoresPorCompetencia,
  listarOpcionesRespuesta,
  obtenerOpcionRespuesta,
} from "@/service/preguntas";
import type {
  Competencia,
  Factor,
  OpcionRespuesta,
  OpcionRespuestaResumen,
} from "@/service/preguntas";
import {
  LIMITES_PREGUNTA,
  MENSAJES_CAMPO_VACIO,
  TITULO_PREGUNTA_DUPLICADA,
  aPonderaciones,
  sumaPonderacionesValida,
  sumarPonderaciones,
  tituloErroresPregunta,
  validarPregunta,
} from "./pregunta-validation";

/** CU 21: alta de una pregunta, con su factor, su opción de respuesta y el puntaje de cada ítem. */
export function NuevaPreguntaModal({ onCreada }: { onCreada: () => void }) {
  const { toast } = useToast();
  const [abierto, setAbierto] = useState(false);

  const [competencias, setCompetencias] = useState<Competencia[]>([]);
  const [factores, setFactores] = useState<Factor[]>([]);
  const [opciones, setOpciones] = useState<OpcionRespuestaResumen[]>([]);
  const [opcionSeleccionada, setOpcionSeleccionada] = useState<OpcionRespuesta | null>(null);

  const [competenciaId, setCompetenciaId] = useState("");
  const [factorId, setFactorId] = useState("");
  const [opcionRespuestaId, setOpcionRespuestaId] = useState("");
  const [nombre, setNombre] = useState("");
  const [enunciado, setEnunciado] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [activa, setActiva] = useState(true);
  const [ponderaciones, setPonderaciones] = useState<Record<number, string>>({});

  const [cargandoCatalogos, setCargandoCatalogos] = useState(false);
  const [guardando, setGuardando] = useState(false);
  /** [GENERAR CON IA]: la generación tarda varios segundos; al cerrar el modal se cancela. */
  const [generando, setGenerando] = useState(false);
  const generacion = useRef<AbortController | null>(null);
  const ocupado = guardando || generando;
  /** CU 21: tras registrar la pregunta, el modal pregunta si se desea cargar otra. */
  const [creada, setCreada] = useState(false);

  // Los catálogos se piden cada vez que se abre el modal, así incluyen lo recién creado.
  useEffect(() => {
    if (!abierto) return;
    let activo = true;

    Promise.all([listarCompetencias(), listarOpcionesRespuesta()])
      .then(([comps, opcs]) => {
        if (!activo) return;
        setCompetencias(comps);
        setOpciones(opcs);
      })
      .catch(() => {
        if (!activo) return;
        toast({
          title: "Error al cargar catálogos",
          description: "Verificá que el backend esté activo y exponga competencias y opciones de respuesta.",
        });
      })
      .finally(() => {
        if (activo) setCargandoCatalogos(false);
      });

    return () => {
      activo = false;
    };
  }, [abierto, toast]);

  function cancelarGeneracion() {
    generacion.current?.abort();
    generacion.current = null;
    setGenerando(false);
  }

  function limpiarFormulario() {
    cancelarGeneracion();
    setFactores([]);
    setOpcionSeleccionada(null);
    setCompetenciaId("");
    setFactorId("");
    setOpcionRespuestaId("");
    setNombre("");
    setEnunciado("");
    setDescripcion("");
    setActiva(true);
    setPonderaciones({});
    setGuardando(false);
    setCreada(false);
  }

  function limpiarYcerrar() {
    limpiarFormulario();
    setAbierto(false);
  }

  const handleCompetenciaChange = (nuevoId: string) => {
    setCompetenciaId(nuevoId);
    setFactorId("");
    if (!nuevoId) {
      setFactores([]);
      return;
    }
    listarFactoresPorCompetencia(Number(nuevoId))
      .then(setFactores)
      .catch(() => setFactores([]));
  };

  // El listado de opciones no trae los ítems: se piden al elegir una opción.
  const handleOpcionRespuestaChange = (nuevoId: string) => {
    setOpcionRespuestaId(nuevoId);
    setOpcionSeleccionada(null);
    setPonderaciones({});
    if (!nuevoId) return;
    obtenerOpcionRespuesta(Number(nuevoId))
      .then((opcion) => {
        const iniciales: Record<number, string> = {};
        for (const item of opcion.items) {
          iniciales[item.id] = "";
        }
        setOpcionSeleccionada(opcion);
        setPonderaciones(iniciales);
      })
      .catch((error) => {
        const mensaje =
          error instanceof Error ? error.message : "No se pudieron cargar los ítems de la opción.";
        toast({ title: mensaje });
      });
  };

  const itemsOpcion = opcionSeleccionada?.items ?? [];
  const sumaPonderaciones = sumarPonderaciones(itemsOpcion, ponderaciones);
  const sumaValida = sumaPonderacionesValida(itemsOpcion, ponderaciones);

  const puedeGenerar = Boolean(factorId && opcionSeleccionada) && !ocupado;

  // El borrador reemplaza nombre, enunciado, descripción y puntajes; el consultor lo revisa y lo
  // guarda con el alta normal, que vuelve a validar todo. El estado queda como lo eligió.
  const handleGenerarConIa = async () => {
    if (!factorId || !opcionSeleccionada) return;
    const controller = new AbortController();
    generacion.current = controller;
    setGenerando(true);
    try {
      const borrador = await generarBorradorPregunta(
        Number(factorId),
        opcionSeleccionada.id,
        controller.signal,
      );
      if (controller.signal.aborted) return;
      setNombre(borrador.nombre);
      setEnunciado(borrador.enunciado);
      setDescripcion(borrador.descripcion ?? "");
      const generadas: Record<number, string> = {};
      for (const item of opcionSeleccionada.items) {
        const ponderacion = borrador.ponderaciones.find((p) => p.itemOpcionId === item.id);
        generadas[item.id] = ponderacion ? String(ponderacion.ponderacion) : "";
      }
      setPonderaciones(generadas);
      toast({
        title: "Borrador generado",
        description: "Revisá el nombre, el enunciado y los puntajes antes de guardar la pregunta.",
      });
    } catch (error) {
      if (controller.signal.aborted) return;
      if (error instanceof ApiError && error.status === 503) {
        toast({ title: "Generación con IA no disponible", description: error.message });
      } else if (error instanceof ApiError && error.status === 422) {
        toast({ title: "No se pudo generar la pregunta", description: `${error.message} Intentá de nuevo.` });
      } else {
        const mensaje = error instanceof Error ? error.message : "No se pudo generar la pregunta.";
        toast({ title: "No se pudo generar la pregunta", description: mensaje });
      }
    } finally {
      if (generacion.current === controller) {
        generacion.current = null;
        setGenerando(false);
      }
    }
  };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (generando) return;

    const errores = [
      ...(competenciaId ? [] : [MENSAJES_CAMPO_VACIO.competencia]),
      ...validarPregunta(
        {
          nombre,
          enunciado,
          descripcion,
          factorId: factorId ? Number(factorId) : null,
          opcionRespuestaId: opcionSeleccionada?.id ?? null,
          requiereFactor: true,
        },
        itemsOpcion,
        ponderaciones,
      ),
    ];
    if (errores.length > 0 || !opcionSeleccionada) {
      toast({ title: tituloErroresPregunta(errores), description: errores.join(" ") });
      return;
    }

    setGuardando(true);
    try {
      await crearPregunta({
        factorId: Number(factorId),
        opcionRespuestaId: opcionSeleccionada.id,
        nombre: nombre.trim(),
        enunciado: enunciado.trim(),
        descripcion: descripcion.trim() || undefined,
        ponderaciones: aPonderaciones(itemsOpcion, ponderaciones),
        activa,
      });

      setCreada(true);
      onCreada();
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        toast({ title: TITULO_PREGUNTA_DUPLICADA, description: error.message });
      } else {
        const mensaje = error instanceof ApiError ? error.message : "No se pudo guardar la pregunta.";
        toast({ title: mensaje });
      }
    } finally {
      setGuardando(false);
    }
  };

  return (
    <Modal
      open={abierto}
      onOpenChange={(open) => {
        if (guardando) return;
        if (!open) limpiarYcerrar();
        else {
          setCargandoCatalogos(true);
          setAbierto(true);
        }
      }}
      title={creada ? "Pregunta creada" : "Dar de alta Pregunta"}
      description={
        creada
          ? undefined
          : "Seleccioná la competencia, el factor y la opción de respuesta, y completá la pregunta o generá un borrador con IA."
      }
      trigger={
        <Button type="button" variant="primary">
          Nueva pregunta
        </Button>
      }
      size="lg"
      closeOnEscape={!guardando}
      showCloseButton={!guardando}
      actions={
        creada ? (
          <>
            <Button type="button" variant="secondary" onClick={limpiarYcerrar}>
              No
            </Button>
            <Button type="button" onClick={limpiarFormulario}>
              Sí
            </Button>
          </>
        ) : (
          <>
            <Button type="button" variant="secondary" disabled={guardando} onClick={limpiarYcerrar}>
              Cancelar
            </Button>
            <Button
              type="submit"
              form="form-alta-pregunta"
              loading={guardando}
              disabled={ocupado || cargandoCatalogos}
            >
              {guardando ? "Guardando…" : "Guardar"}
            </Button>
          </>
        )
      }
    >
      {creada ? (
        <p className="text-sm">La pregunta se ha creado correctamente. ¿Desea cargar otra?</p>
      ) : cargandoCatalogos ? (
        <div className="flex justify-center py-12">
          <Spinner />
        </div>
      ) : (
        <form id="form-alta-pregunta" onSubmit={handleSubmit}>
          <Stack gap="md">
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <Select
                label="Competencia *"
                name="competencia"
                required
                value={competenciaId}
                disabled={ocupado}
                onChange={handleCompetenciaChange}
                placeholder="Seleccioná una competencia..."
                options={competencias.map((c) => ({ value: String(c.id), label: c.nombre }))}
              />

              <Select
                label="Factor *"
                name="factor"
                required
                value={factorId}
                disabled={!competenciaId || ocupado}
                onChange={setFactorId}
                placeholder={competenciaId ? "Seleccioná un factor..." : "Elegí primero una competencia"}
                options={factores.map((f) => ({ value: String(f.id), label: f.nombre }))}
              />
            </div>


            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <Select
                label="Opción de respuesta *"
                name="opcionRespuesta"
                required
                value={opcionRespuestaId}
                disabled={ocupado}
                onChange={handleOpcionRespuestaChange}
                placeholder="Seleccioná una plantilla de respuestas..."
                options={opciones.map((o) => ({ value: String(o.id), label: o.nombre }))}
              />

              <Select
                label="Estado *"
                name="estado"
                required
                value={activa ? "activa" : "inactiva"}
                disabled={ocupado}
                onChange={(valor) => setActiva(valor === "activa")}
                options={[
                  { value: "activa", label: "Activa" },
                  { value: "inactiva", label: "Inactiva" },
                ]}
              />
            </div>

            {/* TP1, CU 021: [GENERAR CON IA] completa los datos de la pregunta con un borrador para revisar. */}
            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--ui-border)] pt-4">
              <div>
                <h3 className="text-sm font-semibold">Pregunta</h3>
                <p className="text-xs opacity-75">
                  {factorId && opcionSeleccionada
                    ? "Escribila o generá un borrador con IA para revisarlo antes de guardar."
                    : "Elegí el factor y la opción de respuesta para poder generarla con IA."}
                </p>
              </div>
              <Button
                type="button"
                variant="secondary"
                size="sm"
                loading={generando}
                disabled={!puedeGenerar}
                onClick={handleGenerarConIa}
                leadingIcon={generando ? undefined : <IconoIa />}
              >
                {generando ? "Generando…" : "Generar con IA"}
              </Button>
            </div>

            <TextField
              label="Nombre *"
              placeholder="Ej: WBS y Alcance"
              maxLength={50}
              required
              value={nombre}
              onChange={setNombre}
              disabled={ocupado}
            />

            <TextField
              label="Enunciado *"
              placeholder="Escribí la pregunta que verá el candidato..."
              maxLength={255}
              required
              value={enunciado}
              onChange={setEnunciado}
              disabled={ocupado}
            />

            <TextArea
              label="Descripción"
              name="descripcion"
              rows={3}
              maxLength={LIMITES_PREGUNTA.descripcion}
              showCount
              value={descripcion}
              disabled={ocupado}
              onChange={setDescripcion}
              placeholder="Descripción opcional para uso interno del consultor..."
            />

            {opcionSeleccionada && (
              <div className="rounded-md border border-[var(--ui-border)] p-4">
                <h3 className="mb-1 text-sm font-semibold">Ponderación por ítem *</h3>
                <p className="mb-3 text-xs opacity-75">
                  Los puntajes deben ser mayores o iguales a 0 y sumar exactamente 10.
                </p>
                <Tabla
                  filas={itemsOpcion}
                  claveFila={(item) => item.id}
                  etiqueta="Ponderación por ítem"
                  columnas={[
                    { id: "orden", encabezado: "Orden", tipo: "numero", alinear: "inicio", celda: (item) => item.orden },
                    { id: "opcion", encabezado: "Opción", tipo: "principal", celda: (item) => item.descripcion },
                    {
                      id: "puntaje",
                      encabezado: "Puntaje (≥ 0)",
                      tipo: "control",
                      alinear: "inicio",
                      celda: (item) => (
                        <input
                          type="number"
                          step="0.01"
                          min="0"
                          required
                          aria-label={`Puntaje de ${item.descripcion}`}
                          value={ponderaciones[item.id] ?? ""}
                          disabled={ocupado}
                          onChange={(e) =>
                            setPonderaciones((prev) => ({ ...prev, [item.id]: e.target.value }))
                          }
                          className="w-28 rounded-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-2 py-1 text-sm"
                        />
                      ),
                    },
                  ]}
                />
                <div className="mt-3 flex items-center justify-between text-xs">
                  <span className="opacity-75">Total de puntajes</span>
                  <span
                    className={`rounded-full px-2.5 py-0.5 font-semibold ${
                      sumaValida ? "bg-emerald-100 text-emerald-700" : "bg-amber-100 text-amber-800"
                    }`}
                  >
                    {sumaPonderaciones} / 10
                  </span>
                </div>
              </div>
            )}
          </Stack>
        </form>
      )}
    </Modal>
  );
}
