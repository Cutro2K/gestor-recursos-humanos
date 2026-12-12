"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  Button,
  Modal,
  Select,
  Spinner,
  Stack,
  Surface,
  TextArea,
  TextField,
  useToast,
} from "react-ui-lib";
import { PageHeader } from "@/components/ui/page-header";
import { ApiError } from "@/service/api";
import { Tabla } from "@/components/ui/tabla/tabla";
import {
  Competencia,
  Factor,
  OpcionRespuesta,
  OpcionRespuestaResumen,
  crearPregunta,
  listarCompetencias,
  listarFactoresPorCompetencia,
  listarOpcionesRespuesta,
  obtenerOpcionRespuesta,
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
} from "@/components/preguntas/pregunta-validation";

export default function NuevaPreguntaPage() {
  const router = useRouter();
  const { toast } = useToast();

  const [competencias, setCompetencias] = useState<Competencia[]>([]);
  const [factores, setFactores] = useState<Factor[]>([]);
  const [opciones, setOpciones] = useState<OpcionRespuestaResumen[]>([]);
  const [opcionSeleccionada, setOpcionSeleccionada] = useState<OpcionRespuesta | null>(null);

  const [competenciaId, setCompetenciaId] = useState<string>("");
  const [factorId, setFactorId] = useState<string>("");
  const [opcionRespuestaId, setOpcionRespuestaId] = useState<string>("");
  const [nombre, setNombre] = useState<string>("");
  const [enunciado, setEnunciado] = useState<string>("");
  const [descripcion, setDescripcion] = useState<string>("");
  const [activa, setActiva] = useState<boolean>(true);
  const [ponderaciones, setPonderaciones] = useState<Record<number, string>>({});

  const [cargandoCatalogos, setCargandoCatalogos] = useState<boolean>(true);
  const [guardando, setGuardando] = useState<boolean>(false);
  const [confirmacionAbierta, setConfirmacionAbierta] = useState<boolean>(false);

  const limpiarFormulario = () => {
    setCompetenciaId("");
    setFactorId("");
    setFactores([]);
    setOpcionRespuestaId("");
    setOpcionSeleccionada(null);
    setNombre("");
    setEnunciado("");
    setDescripcion("");
    setActiva(true);
    setPonderaciones({});
  };

  useEffect(() => {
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
  }, [toast]);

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

  const handleSubmit = async (e: React.FormEvent) => {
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

      setConfirmacionAbierta(true);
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

  if (cargandoCatalogos) {
    return (
      <div className="flex justify-center py-12">
        <Spinner />
      </div>
    );
  }

  return (
    <Stack gap="lg">
      <PageHeader
        eyebrow="Catálogos"
        title="Nueva Pregunta"
        description="Seleccioná la competencia, el factor, la opción de respuesta y asigná un puntaje a cada ítem."
        actions={
          <>
            <Link href="/preguntas">
              <Button variant="secondary">Volver al listado</Button>
            </Link>
          </>
        }
      />

      <Surface bordered className="p-6">
        <form onSubmit={handleSubmit}>
          <Stack gap="md">
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <Select
                label="Competencia *"
                name="competencia"
                required
                value={competenciaId}
                onChange={handleCompetenciaChange}
                placeholder="Seleccioná una competencia..."
                options={competencias.map((c) => ({ value: String(c.id), label: c.nombre }))}
              />

              <Select
                label="Factor *"
                name="factor"
                required
                value={factorId}
                onChange={setFactorId}
                disabled={!competenciaId}
                placeholder={competenciaId ? "Seleccioná un factor..." : "Elegí primero una competencia"}
                options={factores.map((f) => ({ value: String(f.id), label: f.nombre }))}
              />
            </div>

            <TextField
              label="Nombre *"
              placeholder="Ej: WBS y Alcance"
              maxLength={50}
              required
              value={nombre}
              onChange={setNombre}
            />

            <TextField
              label="Enunciado *"
              placeholder="Escribí la pregunta que verá el candidato..."
              maxLength={255}
              required
              value={enunciado}
              onChange={setEnunciado}
            />

            <TextArea
              label="Descripción"
              name="descripcion"
              rows={3}
              maxLength={LIMITES_PREGUNTA.descripcion}
              showCount
              value={descripcion}
              onChange={setDescripcion}
              placeholder="Descripción opcional para uso interno del consultor..."
            />

            <Select
              label="Estado *"
              name="estado"
              required
              value={activa ? "activa" : "inactiva"}
              onChange={(valor) => setActiva(valor === "activa")}
              options={[
                { value: "activa", label: "Activa" },
                { value: "inactiva", label: "Inactiva" },
              ]}
            />

            <Select
              label="Opción de respuesta *"
              name="opcionRespuesta"
              required
              value={opcionRespuestaId}
              onChange={handleOpcionRespuestaChange}
              placeholder="Seleccioná una plantilla de respuestas..."
              options={opciones.map((o) => ({ value: String(o.id), label: o.nombre }))}
            />

            {opcionSeleccionada && (
              <div className="rounded-md border border-[var(--ui-border)] p-4">
                <h2 className="mb-1 text-sm font-semibold">Ponderación por ítem *</h2>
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
                          value={ponderaciones[item.id] ?? ""}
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

            <div className="flex justify-end gap-2 pt-2">
              <Link href="/preguntas">
                <Button type="button" variant="secondary" disabled={guardando}>
                  Cancelar
                </Button>
              </Link>
              <Button type="submit" disabled={guardando}>
                {guardando ? "Guardando..." : "Guardar pregunta"}
              </Button>
            </div>
          </Stack>
        </form>
      </Surface>

      <Modal
        open={confirmacionAbierta}
        onOpenChange={(abierto) => {
          if (!abierto) {
            setConfirmacionAbierta(false);
            router.push("/preguntas");
          }
        }}
        title="Pregunta creada"
      >
        <Stack gap="md">
          <p className="text-sm">La pregunta se ha creado correctamente. ¿Desea cargar otra?</p>
          <Stack direction="row" gap="sm" justify="end">
            <Button
              variant="secondary"
              onClick={() => {
                setConfirmacionAbierta(false);
                router.push("/preguntas");
              }}
            >
              No
            </Button>
            <Button
              onClick={() => {
                limpiarFormulario();
                setConfirmacionAbierta(false);
              }}
            >
              Sí
            </Button>
          </Stack>
        </Stack>
      </Modal>
    </Stack>
  );
}