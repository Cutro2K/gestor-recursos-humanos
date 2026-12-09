"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Spinner, Stack, useToast } from "react-ui-lib";
import { ApiError } from "@/service/api";
import { obtenerCompetencia } from "@/service/competencias";
import { obtenerFactorPorId } from "@/service/factores";
import {
  listarOpcionesRespuesta,
  modificarPregunta,
  obtenerOpcionRespuesta,
  obtenerPregunta,
} from "@/service/preguntas";
import type { ItemOpcion, OpcionRespuestaResumen } from "@/service/preguntas";
import { EliminarPreguntaModal } from "./eliminar-pregunta-modal";
import {
  aPonderaciones,
  sumaPonderacionesValida,
  sumarPonderaciones,
  validarPregunta,
} from "./pregunta-validation";

const inputBaseClass =
  "w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm text-slate-900 shadow-2xs transition placeholder:text-slate-400 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20";

const inputReadOnlyClass =
  "w-full rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-sm text-slate-500 cursor-not-allowed";

/** CU 22: modificar pregunta. La competencia y el factor se muestran de solo lectura. */
export function EditarPreguntaForm({ preguntaId }: { preguntaId: number }) {
  const router = useRouter();
  const { toast } = useToast();

  const [cargando, setCargando] = useState(true);
  const [guardando, setGuardando] = useState(false);
  const [errorCarga, setErrorCarga] = useState<string | null>(null);
  const [errores, setErrores] = useState<string[]>([]);
  const [modalEliminarAbierto, setModalEliminarAbierto] = useState(false);

  // Campos de solo lectura
  const [competenciaNombre, setCompetenciaNombre] = useState("");
  const [factorNombre, setFactorNombre] = useState("");

  // Campos editables
  const [nombre, setNombre] = useState("");
  const [enunciado, setEnunciado] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [opcionRespuestaId, setOpcionRespuestaId] = useState<number>(0);

  // Opciones de respuesta e ítems con ponderación
  const [opcionesDisponibles, setOpcionesDisponibles] = useState<OpcionRespuestaResumen[]>([]);
  const [itemsOpcion, setItemsOpcion] = useState<ItemOpcion[]>([]);
  const [ponderaciones, setPonderaciones] = useState<Record<number, string>>({});

  useEffect(() => {
    let cancelado = false;

    async function cargarDatos() {
      try {
        setCargando(true);
        setErrorCarga(null);

        const [pregunta, opciones] = await Promise.all([
          obtenerPregunta(preguntaId),
          listarOpcionesRespuesta(),
        ]);

        const [competencia, factor, opcionDetalle] = await Promise.all([
          obtenerCompetencia(pregunta.competenciaId),
          obtenerFactorPorId(pregunta.factorId),
          obtenerOpcionRespuesta(pregunta.opcionRespuestaId),
        ]);

        if (cancelado) return;

        setCompetenciaNombre(competencia.nombre ?? "");
        setFactorNombre(factor.nombre ?? "");
        setNombre(pregunta.nombre);
        setEnunciado(pregunta.enunciado);
        setDescripcion(pregunta.descripcion ?? "");
        setOpcionRespuestaId(pregunta.opcionRespuestaId);
        setOpcionesDisponibles(opciones);
        setItemsOpcion(opcionDetalle.items);

        const mapaInicial: Record<number, string> = {};
        for (const item of opcionDetalle.items) {
          const encontrada = pregunta.ponderaciones.find((p) => p.itemOpcionId === item.id);
          mapaInicial[item.id] = encontrada ? String(encontrada.ponderacion) : "0";
        }
        setPonderaciones(mapaInicial);
      } catch (err) {
        if (cancelado) return;
        const msg = err instanceof Error ? err.message : "No se pudo cargar la pregunta.";
        setErrorCarga(msg);
      } finally {
        if (!cancelado) setCargando(false);
      }
    }

    cargarDatos();
    return () => {
      cancelado = true;
    };
  }, [preguntaId]);

  async function handleCambiarOpcion(nuevoId: number) {
    setOpcionRespuestaId(nuevoId);
    if (!nuevoId) {
      setItemsOpcion([]);
      setPonderaciones({});
      return;
    }
    try {
      const detalle = await obtenerOpcionRespuesta(nuevoId);
      setItemsOpcion(detalle.items);
      const mapaNuevo: Record<number, string> = {};
      for (const item of detalle.items) {
        mapaNuevo[item.id] = "0";
      }
      setPonderaciones(mapaNuevo);
    } catch (err) {
      const msg =
        err instanceof Error ? err.message : "No se pudieron cargar los ítems de la opción.";
      setErrores([msg]);
    }
  }

  const sumaPonderaciones = useMemo(
    () => sumarPonderaciones(itemsOpcion, ponderaciones),
    [itemsOpcion, ponderaciones],
  );

  const sumaValida = sumaPonderacionesValida(itemsOpcion, ponderaciones);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    const erroresValidacion = validarPregunta(
      { nombre, enunciado, opcionRespuestaId, requiereFactor: false },
      itemsOpcion,
      ponderaciones,
    );
    if (erroresValidacion.length > 0) {
      setErrores(erroresValidacion);
      return;
    }

    try {
      setGuardando(true);
      setErrores([]);

      // El backend también normaliza a mayúsculas en la modificación (CU 22).
      await modificarPregunta(preguntaId, {
        opcionRespuestaId,
        nombre: nombre.trim().toUpperCase(),
        enunciado: enunciado.trim().toUpperCase(),
        descripcion: descripcion.trim() ? descripcion.trim().toUpperCase() : undefined,
        ponderaciones: aPonderaciones(itemsOpcion, ponderaciones),
      });

      toast({ title: "La operación ha culminado con éxito" });
      router.push("/preguntas");
      router.refresh();
    } catch (err) {
      if (err instanceof ApiError) {
        setErrores([err.message]);
      } else {
        setErrores(["Ocurrió un error inesperado al actualizar la pregunta."]);
      }
    } finally {
      setGuardando(false);
    }
  }

  if (cargando) {
    return (
      <div className="rounded-2xl border border-slate-200 bg-white p-8">
        <Stack direction="row" gap="sm" align="center">
          <Spinner />
          <span className="text-sm text-slate-500">Cargando pregunta...</span>
        </Stack>
      </div>
    );
  }

  if (errorCarga) {
    return (
      <div className="rounded-2xl border border-slate-200 bg-white p-8">
        <Stack gap="md">
          <p className="text-sm text-slate-700">{errorCarga}</p>
          <div>
            <Button variant="secondary" onClick={() => router.push("/preguntas")}>
              Volver al listado
            </Button>
          </div>
        </Stack>
      </div>
    );
  }

  return (
    <>
      <form onSubmit={handleSubmit} className="space-y-6">
        {errores.length > 0 && (
          <div className="rounded-2xl border border-red-200 bg-red-50/80 p-4">
            <p className="mb-1.5 text-sm font-medium text-red-800">
              Revisá los siguientes campos antes de guardar:
            </p>
            <ul className="list-disc space-y-1 pl-5 text-sm text-red-700">
              {errores.map((err, idx) => (
                <li key={idx}>{err}</li>
              ))}
            </ul>
          </div>
        )}

        {/* Tarjeta 1: Datos de la pregunta */}
        <section className="rounded-2xl border border-slate-200 bg-white p-6">
          <div className="mb-5 border-b border-slate-100 pb-4">
            <h2 className="text-base font-semibold text-slate-900">Datos generales</h2>
            <p className="text-sm text-slate-500">
              La competencia y el factor asociados no se pueden modificar.
            </p>
          </div>

          <div className="space-y-5">
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <label className="flex flex-col gap-1.5">
                <span className="text-xs font-medium text-slate-500">
                  Competencia (solo lectura)
                </span>
                <input
                  type="text"
                  value={competenciaNombre}
                  readOnly
                  disabled
                  className={inputReadOnlyClass}
                />
              </label>

              <label className="flex flex-col gap-1.5">
                <span className="text-xs font-medium text-slate-500">
                  Factor (solo lectura)
                </span>
                <input
                  type="text"
                  value={factorNombre}
                  readOnly
                  disabled
                  className={inputReadOnlyClass}
                />
              </label>
            </div>

            <label className="flex flex-col gap-1.5">
              <span className="text-sm font-medium text-slate-700">
                Nombre de pregunta <span className="text-red-500">*</span>
              </span>
              <input
                type="text"
                maxLength={50}
                value={nombre}
                onChange={(e) => setNombre(e.target.value.toUpperCase())}
                className={`${inputBaseClass} uppercase`}
              />
            </label>

            <label className="flex flex-col gap-1.5">
              <span className="text-sm font-medium text-slate-700">
                Pregunta <span className="text-red-500">*</span>
              </span>
              <textarea
                rows={3}
                maxLength={255}
                value={enunciado}
                onChange={(e) => setEnunciado(e.target.value.toUpperCase())}
                className={`${inputBaseClass} uppercase`}
              />
            </label>

            <label className="flex flex-col gap-1.5">
              <span className="text-sm font-medium text-slate-700">
                Descripción <span className="font-normal text-slate-400">(opcional)</span>
              </span>
              <textarea
                rows={2}
                value={descripcion}
                onChange={(e) => setDescripcion(e.target.value.toUpperCase())}
                className={`${inputBaseClass} uppercase`}
              />
            </label>
          </div>
        </section>

        {/* Tarjeta 2: Opción de respuesta y ponderaciones */}
        <section className="rounded-2xl border border-slate-200 bg-white p-6">
          <div className="mb-5 border-b border-slate-100 pb-4">
            <h2 className="text-base font-semibold text-slate-900">
              Opción de respuesta y ponderaciones
            </h2>
            <p className="text-sm text-slate-500">
              Distribuí los puntajes de cada alternativa hasta sumar exactamente 10 puntos.
            </p>
          </div>

          <div className="space-y-5">
            <label className="flex flex-col gap-1.5">
              <span className="text-sm font-medium text-slate-700">
                Opción de respuesta <span className="text-red-500">*</span>
              </span>
              <select
                value={opcionRespuestaId}
                onChange={(e) => handleCambiarOpcion(Number(e.target.value))}
                className={inputBaseClass}
              >
                <option value={0}>Seleccionar...</option>
                {opcionesDisponibles.map((op) => (
                  <option key={op.id} value={op.id}>
                    {op.nombre}
                  </option>
                ))}
              </select>
            </label>

            {itemsOpcion.length > 0 && (
              <div className="overflow-hidden rounded-xl border border-slate-200">
                <table className="w-full border-collapse text-sm">
                  <thead>
                    <tr className="border-b border-slate-200 bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                      <th className="px-4 py-3">Orden</th>
                      <th className="px-4 py-3">Descripción</th>
                      <th className="px-4 py-3">Ponderación</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {itemsOpcion.map((item) => (
                      <tr key={item.id} className="hover:bg-slate-50/60">
                        <td className="px-4 py-3 font-medium text-slate-500">{item.orden}</td>
                        <td className="px-4 py-3 text-slate-800">{item.descripcion}</td>
                        <td className="px-4 py-3">
                          <input
                            type="number"
                            min={0}
                            max={10}
                            step="0.01"
                            value={ponderaciones[item.id] ?? "0"}
                            onChange={(e) =>
                              setPonderaciones((prev) => ({
                                ...prev,
                                [item.id]: e.target.value,
                              }))
                            }
                            className="w-28 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-sm text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                          />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>

                <div className="flex items-center justify-between border-t border-slate-200 bg-slate-50/70 px-4 py-3 text-xs">
                  <span className="text-slate-500">Total de ponderaciones</span>
                  <span
                    className={`rounded-full px-2.5 py-0.5 font-semibold ${
                      sumaValida
                        ? "bg-emerald-100 text-emerald-700"
                        : "bg-amber-100 text-amber-800"
                    }`}
                  >
                    {sumaPonderaciones} / 10
                  </span>
                </div>
              </div>
            )}
          </div>
        </section>

        {/* Barra de acciones */}
        <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
          <Button
            type="button"
            variant="destructive"
            disabled={guardando}
            onClick={() => setModalEliminarAbierto(true)}
          >
            Eliminar pregunta
          </Button>

          <Stack direction="row" gap="sm">
            <Button
              type="button"
              variant="secondary"
              disabled={guardando}
              onClick={() => router.push("/preguntas")}
            >
              Cancelar
            </Button>
            <Button type="submit" disabled={guardando}>
              {guardando ? "Guardando..." : "Aceptar"}
            </Button>
          </Stack>
        </div>
      </form>

      <EliminarPreguntaModal
        open={modalEliminarAbierto}
        pregunta={{ id: preguntaId, nombre }}
        onClose={() => setModalEliminarAbierto(false)}
        onEliminada={() => {
          router.push("/preguntas");
          router.refresh();
        }}
      />
    </>
  );
}