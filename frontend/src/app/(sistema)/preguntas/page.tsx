"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Modal, Spinner, Stack, Surface, TextField, useToast } from "react-ui-lib";
import { NuevaPreguntaModal } from "@/components/preguntas/nueva-pregunta-modal";
import { BarraSeleccion } from "@/components/ui/barra-seleccion";
import { ApiError } from "@/service/api";
import {
  Competencia,
  Factor,
  FiltrosPreguntas,
  ListadoPregunta,
  listarCompetencias,
  listarFactoresPorCompetencia,
  listarPreguntas,
} from "@/service/preguntas";

const TAMANO_PAGINA = 10;

/** CU 20: aviso cuando BUSCAR no devuelve resultados (texto literal del TP1). */
const MENSAJE_SIN_RESULTADOS = "No se encontraron preguntas para los criterios ingresados.";

export default function PreguntasPage() {
  const { toast } = useToast();
  const router = useRouter();

  // Selección por radio button (Sel) para MODIFICAR (CU 22) / ELIMINAR (CU 23), según CU 20.
  const [seleccionadaId, setSeleccionadaId] = useState<number | null>(null);
  const [confirmarSalirAbierto, setConfirmarSalirAbierto] = useState(false);

  const [competencias, setCompetencias] = useState<Competencia[]>([]);
  const [factores, setFactores] = useState<Factor[]>([]);
  const [preguntas, setPreguntas] = useState<ListadoPregunta[]>([]);

  const [competenciaId, setCompetenciaId] = useState<string>("");
  const [factorId, setFactorId] = useState<string>("");
  const [nombre, setNombre] = useState<string>("");
  const [activa, setActiva] = useState<string>("");

  const [pagina, setPagina] = useState<number>(0);
  const [cargando, setCargando] = useState<boolean>(true);
  const [hayMas, setHayMas] = useState<boolean>(false);

  // Cargar competencias al montar
  useEffect(() => {
    let activo = true;
    listarCompetencias()
      .then((datos) => {
        if (activo) setCompetencias(datos);
      })
      .catch(() => {
        if (activo) {
          toast({ title: "No se pudieron cargar las competencias"});
        }
      });
    return () => {
      activo = false;
    };
  }, [toast]);

  // Carga inicial de preguntas
  useEffect(() => {
    let activo = true;
    listarPreguntas({ offset: 0, cantidad: TAMANO_PAGINA + 1 })
      .then((resultado) => {
        if (!activo) return;
        setHayMas(resultado.length > TAMANO_PAGINA);
        setPreguntas(resultado.slice(0, TAMANO_PAGINA));
      })
      .catch((error) => {
        if (!activo) return;
        const mensaje = error instanceof ApiError ? error.message : "Error al consultar preguntas.";
        toast({ title: mensaje });
      })
      .finally(() => {
        if (activo) setCargando(false);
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

  const cargarPreguntas = async (
    nuevaPagina: number,
    filtrosPersonalizados?: FiltrosPreguntas,
    avisarSiVacio = false,
  ) => {
    setCargando(true);
    try {
      const filtros: FiltrosPreguntas = filtrosPersonalizados ?? {
        competenciaId: competenciaId ? Number(competenciaId) : undefined,
        factorId: factorId ? Number(factorId) : undefined,
        nombre: nombre || undefined,
        activa: activa === "" ? undefined : activa === "true",
      };

      const resultado = await listarPreguntas({
        ...filtros,
        offset: nuevaPagina * TAMANO_PAGINA,
        cantidad: TAMANO_PAGINA + 1,
      });

      setHayMas(resultado.length > TAMANO_PAGINA);
      setPreguntas(resultado.slice(0, TAMANO_PAGINA));
      setPagina(nuevaPagina);
      setSeleccionadaId(null);
      if (avisarSiVacio && resultado.length === 0) {
        toast({ title: MENSAJE_SIN_RESULTADOS });
      }
    } catch (error) {
      const mensaje = error instanceof ApiError ? error.message : "Error al consultar preguntas.";
      toast({ title: mensaje});
    } finally {
      setCargando(false);
    }
  };

  const handleBuscar = (e: React.FormEvent) => {
    e.preventDefault();
    cargarPreguntas(0, undefined, true);
  };

  const handleLimpiar = () => {
    setCompetenciaId("");
    setFactorId("");
    setFactores([]);
    setNombre("");
    setActiva("");
    cargarPreguntas(0, {});
  };

  const preguntaSeleccionada = preguntas.find((p) => p.id === seleccionadaId) ?? null;

  // MODIFICAR / ELIMINAR solo se muestran con una pregunta seleccionada (barra de selección),
  // así que no hace falta el aviso de "debe seleccionar una pregunta" del CU 20.
  const handleModificar = () => {
    if (preguntaSeleccionada) router.push(`/preguntas/${preguntaSeleccionada.id}/editar`);
  };

  /** CU 23: la baja se confirma en su propia pantalla. */
  const handleEliminar = () => {
    if (preguntaSeleccionada) router.push(`/preguntas/${preguntaSeleccionada.id}/baja`);
  };

  return (
    <Stack gap="lg">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Gestión de Preguntas</h1>
          <p className="text-sm opacity-75">Consultá, filtrá y administrá el banco de preguntas por factor.</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <NuevaPreguntaModal onCreada={() => cargarPreguntas(pagina)} />
          <Button type="button" variant="secondary" onClick={() => setConfirmarSalirAbierto(true)}>
            Salir
          </Button>
        </div>
      </div>

      {/* Filtros */}
      <Surface className="p-4">
        <form onSubmit={handleBuscar} className="grid grid-cols-1 gap-4 md:grid-cols-4">
          <div className="flex flex-col gap-1">
            <label htmlFor="filtro-competencia" className="text-sm font-medium">
              Competencia
            </label>
            <select
              id="filtro-competencia"
              value={competenciaId}
              onChange={(e) => handleCompetenciaChange(e.target.value)}
              className="rounded-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-3 py-2 text-sm"
            >
              <option value="">Todas</option>
              {competencias.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nombre}
                </option>
              ))}
            </select>
          </div>

          <div className="flex flex-col gap-1">
            <label htmlFor="filtro-factor" className="text-sm font-medium">
              Factor
            </label>
            <select
              id="filtro-factor"
              value={factorId}
              onChange={(e) => setFactorId(e.target.value)}
              disabled={!competenciaId}
              className="rounded-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-3 py-2 text-sm disabled:opacity-50"
            >
              <option value="">Todos</option>
              {factores.map((f) => (
                <option key={f.id} value={f.id}>
                  {f.nombre}
                </option>
              ))}
            </select>
          </div>

          <TextField
            label="Nombre"
            placeholder="Buscar por nombre..."
            value={nombre}
            onChange={setNombre}
          />

          <div className="flex flex-col gap-1">
            <label htmlFor="filtro-estado" className="text-sm font-medium">
              Estado
            </label>
            <select
              id="filtro-estado"
              value={activa}
              onChange={(e) => setActiva(e.target.value)}
              className="rounded-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-3 py-2 text-sm"
            >
              <option value="">Todos</option>
              <option value="true">Activas</option>
              <option value="false">Inactivas</option>
            </select>
          </div>

          <div className="flex items-end gap-2 md:col-span-4">
            <Button type="submit">Buscar</Button>
            <Button type="button" variant="secondary" onClick={handleLimpiar}>
              Limpiar
            </Button>
          </div>
        </form>
      </Surface>

      {/* Tabla paginada */}
      {/* padding="none": la barra de selección va pegada al borde inferior del Surface. */}
      <Surface padding="none">
        <div className="overflow-x-auto p-4">
          {cargando ? (
            <div className="flex justify-center py-8">
              <Spinner />
            </div>
          ) : preguntas.length === 0 ? (
            <p className="py-8 text-center text-sm opacity-75">
              {MENSAJE_SIN_RESULTADOS}
            </p>
          ) : (
            <table className="w-full border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-[var(--ui-border)]">
                  <th className="px-3 py-2 font-semibold">Sel</th>
                  <th className="px-3 py-2 font-semibold">Competencia</th>
                  <th className="px-3 py-2 font-semibold">Factor</th>
                  <th className="px-3 py-2 font-semibold">Pregunta</th>
                  <th className="px-3 py-2 font-semibold">Enunciado</th>
                  <th className="px-3 py-2 font-semibold">Opción de Respuesta</th>
                  <th className="px-3 py-2 font-semibold">Estado</th>
                </tr>
              </thead>
              <tbody>
                {preguntas.map((p) => (
                  <tr
                    key={p.id}
                    onClick={() => setSeleccionadaId(p.id)}
                    className={`cursor-pointer border-b border-[var(--ui-border)] last:border-b-0 ${
                      seleccionadaId === p.id ? "bg-[var(--ui-surface-muted,rgba(59,130,246,0.08))]" : ""
                    }`}
                  >
                    <td className="px-3 py-2">
                      <input
                        type="radio"
                        name="pregunta-seleccionada"
                        aria-label={`Seleccionar ${p.nombre}`}
                        checked={seleccionadaId === p.id}
                        onChange={() => setSeleccionadaId(p.id)}
                      />
                    </td>
                    <td className="px-3 py-2">{p.nombreCompetencia}</td>
                    <td className="px-3 py-2">{p.nombreFactor}</td>
                    <td className="px-3 py-2 font-medium">{p.nombre}</td>
                    <td className="px-3 py-2">{p.enunciado}</td>
                    <td className="px-3 py-2">{p.nombreOpcionRespuesta}</td>
                    <td className="px-3 py-2">{p.activa ? "Activa" : "Inactiva"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <div className="mt-4 flex items-center justify-between border-t border-[var(--ui-border)] pt-3 text-sm">
            <span>Página {pagina + 1}</span>
            <div className="flex gap-2">
              <Button
                variant="secondary"
                disabled={pagina === 0 || cargando}
                onClick={() => cargarPreguntas(pagina - 1)}
              >
                Anterior
              </Button>
              <Button
                variant="secondary"
                disabled={!hayMas || cargando}
                onClick={() => cargarPreguntas(pagina + 1)}
              >
                Siguiente
              </Button>
            </div>
          </div>
        </div>

        <BarraSeleccion
          visible={preguntaSeleccionada !== null && !cargando}
          etiqueta="Acciones sobre la pregunta seleccionada"
          onLimpiar={() => setSeleccionadaId(null)}
        >
          <Button type="button" variant="secondary" onClick={handleModificar}>
            Modificar
          </Button>
          <Button type="button" variant="destructive" onClick={handleEliminar}>
            Eliminar
          </Button>
        </BarraSeleccion>
      </Surface>

      <Modal
        open={confirmarSalirAbierto}
        onOpenChange={setConfirmarSalirAbierto}
        title="Salir"
        actions={
          <>
            <Button type="button" variant="secondary" onClick={() => setConfirmarSalirAbierto(false)}>
              No
            </Button>
            <Button type="button" onClick={() => router.push("/")}>
              Sí
            </Button>
          </>
        }
      >
        <p className="text-sm">¿Desea salir de la gestión de preguntas?</p>
      </Modal>
    </Stack>
  );
}