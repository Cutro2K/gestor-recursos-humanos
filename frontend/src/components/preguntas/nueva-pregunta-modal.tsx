"use client";

import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Button, Modal, Spinner, Stack, TextField, useToast } from "react-ui-lib";
import { ApiError } from "@/service/api";
import {
  crearPregunta,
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

const CONTROL =
  "rounded-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-3 py-2 text-sm disabled:opacity-50";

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

  function limpiarFormulario() {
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

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();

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
          : "Seleccioná la competencia, el factor, la opción de respuesta y asigná un puntaje a cada ítem."
      }
      trigger={
        <Button type="button" variant="primary">
          Nueva pregunta
        </Button>
      }
      size="lg"
      closeOnEscape={!guardando}
      closeOnOutsideClick={false}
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
              disabled={guardando || cargandoCatalogos}
            >
              {guardando ? "Guardando…" : "Aceptar"}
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
              <div className="flex flex-col gap-1">
                <label htmlFor="alta-pregunta-competencia" className="text-sm font-medium">
                  Competencia *
                </label>
                <select
                  id="alta-pregunta-competencia"
                  required
                  value={competenciaId}
                  disabled={guardando}
                  onChange={(e) => handleCompetenciaChange(e.target.value)}
                  className={CONTROL}
                >
                  <option value="">Seleccioná una competencia...</option>
                  {competencias.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.nombre}
                    </option>
                  ))}
                </select>
              </div>

              <div className="flex flex-col gap-1">
                <label htmlFor="alta-pregunta-factor" className="text-sm font-medium">
                  Factor *
                </label>
                <select
                  id="alta-pregunta-factor"
                  required
                  value={factorId}
                  onChange={(e) => setFactorId(e.target.value)}
                  disabled={!competenciaId || guardando}
                  className={CONTROL}
                >
                  <option value="">
                    {competenciaId ? "Seleccioná un factor..." : "Elegí primero una competencia"}
                  </option>
                  {factores.map((f) => (
                    <option key={f.id} value={f.id}>
                      {f.nombre}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <TextField
              label="Nombre *"
              placeholder="Ej: WBS y Alcance"
              maxLength={50}
              required
              value={nombre}
              onChange={setNombre}
              disabled={guardando}
            />

            <TextField
              label="Enunciado *"
              placeholder="Escribí la pregunta que verá el candidato..."
              maxLength={255}
              required
              value={enunciado}
              onChange={setEnunciado}
              disabled={guardando}
            />

            <div className="flex flex-col gap-1">
              <label htmlFor="alta-pregunta-descripcion" className="text-sm font-medium">
                Descripción
              </label>
              <textarea
                id="alta-pregunta-descripcion"
                rows={3}
                maxLength={LIMITES_PREGUNTA.descripcion}
                value={descripcion}
                disabled={guardando}
                onChange={(e) => setDescripcion(e.target.value)}
                placeholder="Descripción opcional para uso interno del consultor..."
                className={CONTROL}
              />
            </div>

            <div className="flex flex-col gap-1">
              <label htmlFor="alta-pregunta-estado" className="text-sm font-medium">
                Estado *
              </label>
              <select
                id="alta-pregunta-estado"
                required
                value={activa ? "activa" : "inactiva"}
                disabled={guardando}
                onChange={(e) => setActiva(e.target.value === "activa")}
                className={CONTROL}
              >
                <option value="activa">Activa</option>
                <option value="inactiva">Inactiva</option>
              </select>
            </div>

            <div className="flex flex-col gap-1">
              <label htmlFor="alta-pregunta-opcion" className="text-sm font-medium">
                Opción de Respuesta *
              </label>
              <select
                id="alta-pregunta-opcion"
                required
                value={opcionRespuestaId}
                disabled={guardando}
                onChange={(e) => handleOpcionRespuestaChange(e.target.value)}
                className={CONTROL}
              >
                <option value="">Seleccioná una plantilla de respuestas...</option>
                {opciones.map((o) => (
                  <option key={o.id} value={o.id}>
                    {o.nombre}
                  </option>
                ))}
              </select>
            </div>

            {opcionSeleccionada && (
              <div className="rounded-md border border-[var(--ui-border)] p-4">
                <h3 className="mb-1 text-sm font-semibold">Ponderación por ítem *</h3>
                <p className="mb-3 text-xs opacity-75">
                  Los puntajes deben ser mayores o iguales a 0 y sumar exactamente 10.
                </p>
                <table className="w-full border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-[var(--ui-border)]">
                      <th className="px-2 py-2 font-medium">Orden</th>
                      <th className="px-2 py-2 font-medium">Opción</th>
                      <th className="px-2 py-2 font-medium">Puntaje (≥ 0)</th>
                    </tr>
                  </thead>
                  <tbody>
                    {itemsOpcion.map((item) => (
                      <tr key={item.id} className="border-b border-[var(--ui-border)] last:border-b-0">
                        <td className="px-2 py-2">{item.orden}</td>
                        <td className="px-2 py-2">{item.descripcion}</td>
                        <td className="px-2 py-2">
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            required
                            aria-label={`Puntaje de ${item.descripcion}`}
                            value={ponderaciones[item.id] ?? ""}
                            disabled={guardando}
                            onChange={(e) =>
                              setPonderaciones((prev) => ({ ...prev, [item.id]: e.target.value }))
                            }
                            className="w-28 rounded-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-2 py-1 text-sm"
                          />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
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
