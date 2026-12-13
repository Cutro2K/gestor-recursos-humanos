"use client";

import { useEffect, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Modal, Select, Stack, Surface, TextField, useToast } from "react-ui-lib";
import { PageHeader } from "@/components/ui/page-header";
import { Paginacion } from "@/components/ui/paginacion";
import { Tabla, TablaCargando, TablaVacia } from "@/components/ui/tabla/tabla";
import { contarPaginasSiguientes, filasAConsultar } from "@/components/ui/paginas-visibles";
import { NuevaPreguntaModal } from "@/components/preguntas/nueva-pregunta-modal";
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

const OPCIONES_ESTADO = [
  { value: "true", label: "Activas" },
  { value: "false", label: "Inactivas" },
];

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
  // Páginas que hay después de la actual (se consultan hasta 3, para la paginación numerada).
  const [paginasSiguientes, setPaginasSiguientes] = useState<number>(0);
  // Filtros de la última búsqueda: al cambiar de página se reusan, aunque el formulario haya cambiado.
  const filtrosAplicados = useRef<FiltrosPreguntas>({});
  // Al cambiar de página la lista conserva al menos su alto anterior, para que la pantalla no
  // salte ni se mueva la paginación (por ejemplo, en la última página con pocas filas).
  const listaRef = useRef<HTMLDivElement>(null);
  const [altoMinimoLista, setAltoMinimoLista] = useState<number | undefined>(undefined);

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
    listarPreguntas({ offset: 0, cantidad: filasAConsultar(TAMANO_PAGINA) })
      .then((resultado) => {
        if (!activo) return;
        setPaginasSiguientes(contarPaginasSiguientes(resultado.length, TAMANO_PAGINA));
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

  const cargarPreguntas = async (nuevaPagina: number, filtros: FiltrosPreguntas, avisarSiVacio = false) => {
    setCargando(true);
    try {
      const resultado = await listarPreguntas({
        ...filtros,
        offset: nuevaPagina * TAMANO_PAGINA,
        cantidad: filasAConsultar(TAMANO_PAGINA),
      });

      setPaginasSiguientes(contarPaginasSiguientes(resultado.length, TAMANO_PAGINA));
      setPreguntas(resultado.slice(0, TAMANO_PAGINA));
      setPagina(nuevaPagina);
      filtrosAplicados.current = filtros;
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
    setAltoMinimoLista(undefined);
    cargarPreguntas(
      0,
      {
        competenciaId: competenciaId ? Number(competenciaId) : undefined,
        factorId: factorId ? Number(factorId) : undefined,
        nombre: nombre || undefined,
        activa: activa === "" ? undefined : activa === "true",
      },
      true,
    );
  };

  const handleLimpiar = () => {
    setCompetenciaId("");
    setFactorId("");
    setFactores([]);
    setNombre("");
    setActiva("");
    setAltoMinimoLista(undefined);
    cargarPreguntas(0, {});
  };

  /** Cambia de página sin desmontar la grilla ni achicarla. */
  const handleCambiarPagina = (nuevaPagina: number) => {
    const altoActual = listaRef.current?.offsetHeight;
    if (altoActual) setAltoMinimoLista((anterior) => Math.max(anterior ?? 0, altoActual));
    cargarPreguntas(nuevaPagina, filtrosAplicados.current);
  };

  const preguntaSeleccionada = preguntas.find((p) => p.id === seleccionadaId) ?? null;

  /** CU 20: MODIFICAR / ELIMINAR sin selección muestran el error de la especificación. */
  const exigirSeleccion = (): ListadoPregunta | null => {
    if (!preguntaSeleccionada) {
      toast({ title: "Debe seleccionar una pregunta de la grilla para continuar." });
      return null;
    }
    return preguntaSeleccionada;
  };

  const handleModificar = () => {
    const pregunta = exigirSeleccion();
    if (pregunta) router.push(`/preguntas/${pregunta.id}/editar`);
  };

  /** CU 23: la baja se confirma en su propia pantalla. */
  const handleEliminar = () => {
    const pregunta = exigirSeleccion();
    if (pregunta) router.push(`/preguntas/${pregunta.id}/baja`);
  };

  return (
    <Stack gap="lg">
      <PageHeader
        eyebrow="Catálogos"
        title="Gestión de Preguntas"
        description="Consultá, filtrá y administrá el banco de preguntas por factor."
        actions={
          <>
            <div className="flex flex-wrap gap-2">
              {/* CU 21: el alta se abre en un modal; al crear, la grilla se recarga con los filtros aplicados. */}
              <NuevaPreguntaModal onCreada={() => cargarPreguntas(pagina, filtrosAplicados.current)} />
              <Button type="button" variant="secondary" onClick={() => setConfirmarSalirAbierto(true)}>
                Salir
              </Button>
            </div>
          </>
        }
      />

      {/* Filtros */}
      <Surface bordered className="p-4">
        <form onSubmit={handleBuscar} className="grid grid-cols-1 gap-4 md:grid-cols-4">
          <Select
            label="Competencia"
            name="competenciaId"
            value={competenciaId}
            onChange={handleCompetenciaChange}
            placeholder="Todas"
            options={competencias.map((c) => ({ value: String(c.id), label: c.nombre }))}
          />

          <Select
            label="Factor"
            name="factorId"
            value={factorId}
            onChange={setFactorId}
            disabled={!competenciaId}
            placeholder="Todos"
            options={factores.map((f) => ({ value: String(f.id), label: f.nombre }))}
          />

          <TextField
            label="Nombre"
            placeholder="Buscar por nombre..."
            value={nombre}
            onChange={setNombre}
          />

          <Select
            label="Estado"
            name="activa"
            value={activa}
            onChange={setActiva}
            placeholder="Todos"
            options={OPCIONES_ESTADO}
          />

          <div className="flex items-end gap-2 md:col-span-4">
            <Button type="submit">Buscar</Button>
            <Button type="button" variant="secondary" onClick={handleLimpiar}>
              Limpiar
            </Button>
          </div>
        </form>
      </Surface>

      {/* Tabla paginada */}
      <Surface bordered layout={false} className="overflow-x-auto p-4">
        <div ref={listaRef} style={{ minHeight: altoMinimoLista }}>
          {cargando && preguntas.length === 0 ? (
            <TablaCargando texto="Cargando preguntas…" />
          ) : preguntas.length === 0 ? (
            <TablaVacia titulo="Sin resultados" descripcion={MENSAJE_SIN_RESULTADOS} />
          ) : (
            <Tabla
              etiqueta="Listado de preguntas"
              descripcion="Preguntas del banco."
              filas={preguntas}
              claveFila={(p) => p.id}
              cargando={cargando}
              seleccion={{
                encabezado: "Sel",
                seleccionada: seleccionadaId,
                onSeleccionar: (clave) => setSeleccionadaId(typeof clave === "number" ? clave : null),
                etiqueta: (p) => `Seleccionar ${p.nombre}`,
                permitirDeseleccionar: false,
              }}
              columnas={[
                { id: "competencia", encabezado: "Competencia", celda: (p) => p.nombreCompetencia },
                { id: "factor", encabezado: "Factor", celda: (p) => p.nombreFactor },
                { id: "pregunta", encabezado: "Pregunta", tipo: "principal", celda: (p) => p.nombre },
                { id: "enunciado", encabezado: "Enunciado", tipo: "largo", celda: (p) => p.enunciado },
                { id: "opcion", encabezado: "Opción de respuesta", celda: (p) => p.nombreOpcionRespuesta },
                { id: "estado", encabezado: "Estado", tipo: "estado", celda: (p) => (p.activa ? "Activa" : "Inactiva") },
              ]}
            />
          )}
        </div>

        {/* Paginación al centro; MODIFICAR y ELIMINAR debajo de la grilla, como en el diseño del CU 20. */}
        <div className="mt-4 grid grid-cols-[1fr_auto_1fr] items-center gap-2 border-t border-[var(--ui-border)] pt-3">
          <div />
          <Paginacion
            pagina={pagina}
            paginasSiguientes={paginasSiguientes}
            onCambiar={handleCambiarPagina}
            disabled={cargando}
          />
          <div className="flex flex-wrap justify-end gap-2">
            <Button type="button" variant="secondary" onClick={handleModificar}>
              Modificar
            </Button>
            <Button type="button" variant="destructive" onClick={handleEliminar}>
              Eliminar
            </Button>
          </div>
        </div>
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