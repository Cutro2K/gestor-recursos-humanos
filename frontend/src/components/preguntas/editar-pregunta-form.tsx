"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Spinner, Stack, Surface, useToast } from "react-ui-lib";
import { apiRequest, ApiError } from "@/service/api";

type PonderacionItemDTO = {
  itemOpcionId: number;
  ponderacion: number;
};

type PreguntaDTO = {
  id: number;
  competenciaId: number;
  factorId: number;
  opcionRespuestaId: number;
  nombre: string;
  enunciado: string;
  descripcion: string | null;
  activa: boolean;
  ponderaciones: PonderacionItemDTO[];
};

type CompetenciaDTO = { id: number; nombre: string };
type FactorDTO = { id: number; nombre: string };
type ListadoOpcionRespuestaDTO = { id: number; nombre: string; descripcion: string };
type ItemOpcionDTO = { id: number; orden: number; descripcion: string };
type OpcionRespuestaDetalleDTO = {
  id: number;
  nombre: string;
  descripcion: string;
  items: ItemOpcionDTO[];
};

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
  const [competenciaId, setCompetenciaId] = useState<number>(0);
  const [factorId, setFactorId] = useState<number>(0);

  // Campos editables
  const [nombre, setNombre] = useState("");
  const [enunciado, setEnunciado] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [opcionRespuestaId, setOpcionRespuestaId] = useState<number>(0);

  // Opciones de respuesta e ítems con ponderación
  const [opcionesDisponibles, setOpcionesDisponibles] = useState<ListadoOpcionRespuestaDTO[]>([]);
  const [itemsOpcion, setItemsOpcion] = useState<ItemOpcionDTO[]>([]);
  const [ponderaciones, setPonderaciones] = useState<Record<number, string>>({});

  useEffect(() => {
    let cancelado = false;

    async function cargarDatos() {
      try {
        setCargando(true);
        setErrorCarga(null);

        const [pregunta, opciones] = await Promise.all([
          apiRequest<PreguntaDTO>(`/preguntas/${preguntaId}`),
          apiRequest<ListadoOpcionRespuestaDTO[]>("/opciones-respuesta?cantidad=100"),
        ]);

        if (!pregunta) {
          throw new Error("No se encontró la pregunta.");
        }

        const [competencia, factor, opcionDetalle] = await Promise.all([
          apiRequest<CompetenciaDTO>(`/competencias/${pregunta.competenciaId}`),
          apiRequest<FactorDTO>(`/factores/${pregunta.factorId}`),
          apiRequest<OpcionRespuestaDetalleDTO>(`/opciones-respuesta/${pregunta.opcionRespuestaId}`),
        ]);

        if (cancelado) return;

        setCompetenciaId(pregunta.competenciaId);
        setFactorId(pregunta.factorId);
        setCompetenciaNombre(competencia?.nombre ?? "");
        setFactorNombre(factor?.nombre ?? "");
        setNombre(pregunta.nombre);
        setEnunciado(pregunta.enunciado);
        setDescripcion(pregunta.descripcion ?? "");
        setOpcionRespuestaId(pregunta.opcionRespuestaId);
        setOpcionesDisponibles(opciones ?? []);

        const ordenados = [...(opcionDetalle?.items ?? [])].sort((a, b) => a.orden - b.orden);
        setItemsOpcion(ordenados);

        const mapaInicial: Record<number, string> = {};
        for (const item of ordenados) {
          const encontrada = pregunta.ponderaciones.find((p) => p.itemOpcionId === item.id);
          mapaInicial[item.id] = encontrada ? String(encontrada.ponderacion) : "0";
        }
        setPonderaciones(mapaInicial);
      } catch (err) {
        if (cancelado) return;
        const msg = err instanceof ApiError ? err.message : "No se pudo cargar la pregunta.";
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
      const detalle = await apiRequest<OpcionRespuestaDetalleDTO>(`/opciones-respuesta/${nuevoId}`);
      const ordenados = [...(detalle?.items ?? [])].sort((a, b) => a.orden - b.orden);
      setItemsOpcion(ordenados);
      const mapaNuevo: Record<number, string> = {};
      for (const item of ordenados) {
        mapaNuevo[item.id] = "0";
      }
      setPonderaciones(mapaNuevo);
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : "No se pudieron cargar los ítems de la opción.";
      setErrores([msg]);
    }
  }

  const sumaPonderaciones = useMemo(() => {
    return itemsOpcion.reduce((acc, item) => {
      const val = Number(ponderaciones[item.id] ?? 0);
      return acc + (Number.isFinite(val) ? val : 0);
    }, 0);
  }, [itemsOpcion, ponderaciones]);

  function validarFormulario(): string[] {
    const lista: string[] = [];

    if (!nombre.trim()) lista.push("El nombre de la pregunta es obligatorio.");
    else if (nombre.trim().length > 50) lista.push("El nombre no puede superar los 50 caracteres.");

    if (!enunciado.trim()) lista.push("La pregunta (enunciado) es obligatoria.");
    else if (enunciado.trim().length > 255) lista.push("La pregunta no puede superar los 255 caracteres.");

    if (!opcionRespuestaId) lista.push("Debe seleccionar una opción de respuesta.");

    for (const item of itemsOpcion) {
      const raw = ponderaciones[item.id];
      const num = Number(raw);
      if (raw === undefined || raw.trim() === "" || Number.isNaN(num) || num < 0) {
        lista.push(`La ponderación de "${item.descripcion}" debe ser un número mayor o igual a 0.`);
      }
    }

    if (itemsOpcion.length > 0 && Math.abs(sumaPonderaciones - 10) > 0.001) {
      lista.push(`Las ponderaciones deben sumar exactamente 10 puntos (actual: ${sumaPonderaciones}).`);
    }

    return lista;
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    const erroresValidacion = validarFormulario();
    if (erroresValidacion.length > 0) {
      setErrores(erroresValidacion);
      return;
    }

    try {
      setGuardando(true);
      setErrores([]);

      await apiRequest<PreguntaDTO>(`/preguntas/${preguntaId}`, {
        method: "PUT",
        json: {
          id: preguntaId,
          competenciaId,
          factorId,
          opcionRespuestaId,
          nombre: nombre.trim().toUpperCase(),
          enunciado: enunciado.trim().toUpperCase(),
          descripcion: descripcion.trim() ? descripcion.trim().toUpperCase() : null,
          ponderaciones: itemsOpcion.map((item) => ({
            itemOpcionId: item.id,
            ponderacion: Number(ponderaciones[item.id]),
          })),
        },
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
      <Surface>
        <Stack direction="row" gap="sm" align="center">
          <Spinner />
          <span>Cargando pregunta...</span>
        </Stack>
      </Surface>
    );
  }

  if (errorCarga) {
    return (
      <Surface>
        <Stack gap="md">
          <p>{errorCarga}</p>
          <Button variant="secondary" onClick={() => router.push("/preguntas")}>
            Volver al listado
          </Button>
        </Stack>
      </Surface>
    );
  }

  return (
    <form onSubmit={handleSubmit}>
      <Stack gap="md">
        {errores.length > 0 && (
          <Surface>
            <ul className="list-disc pl-5 text-sm text-red-600">
              {errores.map((err, idx) => (
                <li key={idx}>{err}</li>
              ))}
            </ul>
          </Surface>
        )}

        <Surface>
          <Stack gap="md">
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <label className="flex flex-col gap-1 text-sm">
                <span>Competencia (solo lectura)</span>
                <input
                  type="text"
                  value={competenciaNombre}
                  readOnly
                  disabled
                  className="rounded border px-3 py-2 opacity-70"
                />
              </label>

              <label className="flex flex-col gap-1 text-sm">
                <span>Factor (solo lectura)</span>
                <input
                  type="text"
                  value={factorNombre}
                  readOnly
                  disabled
                  className="rounded border px-3 py-2 opacity-70"
                />
              </label>
            </div>

            <label className="flex flex-col gap-1 text-sm">
              <span>Nombre de Pregunta *</span>
              <input
                type="text"
                maxLength={50}
                value={nombre}
                onChange={(e) => setNombre(e.target.value.toUpperCase())}
                className="rounded border px-3 py-2 uppercase"
              />
            </label>

            <label className="flex flex-col gap-1 text-sm">
              <span>Pregunta *</span>
              <textarea
                rows={3}
                maxLength={255}
                value={enunciado}
                onChange={(e) => setEnunciado(e.target.value.toUpperCase())}
                className="rounded border px-3 py-2 uppercase"
              />
            </label>

            <label className="flex flex-col gap-1 text-sm">
              <span>Descripción (opcional)</span>
              <textarea
                rows={2}
                value={descripcion}
                onChange={(e) => setDescripcion(e.target.value.toUpperCase())}
                className="rounded border px-3 py-2 uppercase"
              />
            </label>

            <label className="flex flex-col gap-1 text-sm">
              <span>Opción de Respuesta *</span>
              <select
                value={opcionRespuestaId}
                onChange={(e) => handleCambiarOpcion(Number(e.target.value))}
                className="rounded border px-3 py-2"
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
              <div className="overflow-x-auto">
                <table className="w-full border-collapse text-sm">
                  <thead>
                    <tr className="border-b text-left">
                      <th className="py-2 pr-4">Orden</th>
                      <th className="py-2 pr-4">Descripción</th>
                      <th className="py-2">Ponderación</th>
                    </tr>
                  </thead>
                  <tbody>
                    {itemsOpcion.map((item) => (
                      <tr key={item.id} className="border-b">
                        <td className="py-2 pr-4">{item.orden}</td>
                        <td className="py-2 pr-4">{item.descripcion}</td>
                        <td className="py-2">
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
                            className="w-28 rounded border px-2 py-1"
                          />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <p className="mt-2 text-xs">
                  Suma actual: <strong>{sumaPonderaciones}</strong> / 10
                </p>
              </div>
            )}
          </Stack>
        </Surface>

        <Stack direction="row" gap="sm" justify="end">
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
      </Stack>
    </form>
  );
}