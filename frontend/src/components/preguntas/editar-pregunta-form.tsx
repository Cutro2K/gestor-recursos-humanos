"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Spinner, Stack, Surface, TextField, useToast } from "react-ui-lib";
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
import {
  aPonderaciones,
  sumaPonderacionesValida,
  sumarPonderaciones,
  validarPregunta,
} from "./pregunta-validation";

const controlClass =
  "rounded-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-3 py-2 text-sm";

/** CU 22: modificar pregunta. La competencia y el factor se muestran de solo lectura. */
export function EditarPreguntaForm({ preguntaId }: { preguntaId: number }) {
  const router = useRouter();
  const { toast } = useToast();

  const [cargando, setCargando] = useState(true);
  const [guardando, setGuardando] = useState(false);
  const [errorCarga, setErrorCarga] = useState<string | null>(null);
  const [errores, setErrores] = useState<string[]>([]);

  // Campos de solo lectura
  const [competenciaNombre, setCompetenciaNombre] = useState("");
  const [factorNombre, setFactorNombre] = useState("");

  // Campos editables
  const [nombre, setNombre] = useState("");
  const [enunciado, setEnunciado] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [activa, setActiva] = useState(true);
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
        setActiva(pregunta.activa);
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

      // Se respetan mayúsculas y minúsculas tal como se escriben (igual que el alta, CU 21).
      await modificarPregunta(preguntaId, {
        opcionRespuestaId,
        nombre: nombre.trim(),
        enunciado: enunciado.trim(),
        descripcion: descripcion.trim() || undefined,
        ponderaciones: aPonderaciones(itemsOpcion, ponderaciones),
        activa,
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
      <div className="flex justify-center py-12">
        <Spinner />
      </div>
    );
  }

  if (errorCarga) {
    return (
      <Surface className="p-6">
        <Stack gap="md">
          <p className="text-sm">{errorCarga}</p>
          <div>
            <Button variant="secondary" onClick={() => router.push("/preguntas")}>
              Volver al listado
            </Button>
          </div>
        </Stack>
      </Surface>
    );
  }

  return (
    <Surface className="p-6">
      <form onSubmit={handleSubmit}>
        <Stack gap="md">
          {errores.length > 0 && (
            <div className="rounded-md border border-red-200 bg-red-50 p-4">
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

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <div className="flex flex-col gap-1">
              <label htmlFor="competencia" className="text-sm font-medium">
                Competencia (solo lectura)
              </label>
              <input
                id="competencia"
                type="text"
                value={competenciaNombre}
                readOnly
                disabled
                className={`${controlClass} disabled:opacity-50`}
              />
            </div>

            <div className="flex flex-col gap-1">
              <label htmlFor="factor" className="text-sm font-medium">
                Factor (solo lectura)
              </label>
              <input
                id="factor"
                type="text"
                value={factorNombre}
                readOnly
                disabled
                className={`${controlClass} disabled:opacity-50`}
              />
            </div>
          </div>

          <TextField
            label="Nombre *"
            maxLength={50}
            required
            value={nombre}
            onChange={setNombre}
          />

          <TextField
            label="Enunciado *"
            maxLength={255}
            required
            value={enunciado}
            onChange={setEnunciado}
          />

          <div className="flex flex-col gap-1">
            <label htmlFor="descripcion" className="text-sm font-medium">
              Descripción
            </label>
            <textarea
              id="descripcion"
              rows={3}
              maxLength={200}
              value={descripcion}
              onChange={(e) => setDescripcion(e.target.value)}
              placeholder="Descripción opcional para uso interno del consultor..."
              className={controlClass}
            />
          </div>

          <div className="flex flex-col gap-1">
            <label htmlFor="estado" className="text-sm font-medium">
              Estado *
            </label>
            <select
              id="estado"
              value={activa ? "true" : "false"}
              onChange={(e) => setActiva(e.target.value === "true")}
              className={controlClass}
            >
              <option value="true">Activa</option>
              <option value="false">Inactiva</option>
            </select>
          </div>

          <div className="flex flex-col gap-1">
            <label htmlFor="opcion-respuesta" className="text-sm font-medium">
              Opción de Respuesta *
            </label>
            <select
              id="opcion-respuesta"
              required
              value={opcionRespuestaId}
              onChange={(e) => handleCambiarOpcion(Number(e.target.value))}
              className={controlClass}
            >
              <option value={0}>Seleccioná una plantilla de respuestas...</option>
              {opcionesDisponibles.map((op) => (
                <option key={op.id} value={op.id}>
                  {op.nombre}
                </option>
              ))}
            </select>
          </div>

          {itemsOpcion.length > 0 && (
            <div className="rounded-md border border-[var(--ui-border)] p-4">
              <h2 className="mb-1 text-sm font-semibold">Ponderación por ítem *</h2>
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
                          max="10"
                          required
                          value={ponderaciones[item.id] ?? "0"}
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

          <div className="flex flex-wrap items-center justify-between gap-2 pt-2">
            <Button
              type="button"
              variant="destructive"
              disabled={guardando}
              onClick={() => router.push(`/preguntas/${preguntaId}/baja`)}
            >
              Eliminar pregunta
            </Button>

            <div className="flex gap-2">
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
            </div>
          </div>
        </Stack>
      </form>
    </Surface>
  );
}
