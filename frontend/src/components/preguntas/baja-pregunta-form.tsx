"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import {
  Button,
  Modal,
  Spinner,
  Stack,
  Surface,
  TextArea,
  TextField,
  useToast,
} from "react-ui-lib";
import { ApiError } from "@/service/api";
import { Tabla } from "@/components/ui/tabla/tabla";
import { obtenerCompetencia } from "@/service/competencias";
import { obtenerFactorPorId } from "@/service/factores";
import { eliminarPregunta, obtenerOpcionRespuesta, obtenerPregunta } from "@/service/preguntas";
import type { ItemOpcion } from "@/service/preguntas";

const MENSAJE_CONFIRMAR_BAJA = "¿Está seguro que desea dar de baja esta pregunta?";
const MENSAJE_CONFIRMAR_CANCELAR =
  "¿Desea cancelar la operación y regresar a la pantalla anterior?";
const MENSAJE_BAJA_EXITOSA = "La pregunta ha sido dada de baja exitosamente.";

type DatosBaja = {
  competencia: string;
  factor: string;
  nombre: string;
  enunciado: string;
  descripcion: string;
  activa: boolean;
  opcionRespuesta: string;
  items: (ItemOpcion & { puntaje: number })[];
};

type Confirmacion = "baja" | "cancelar";

function sinCambios() {}

/** CU 23: muestra la pregunta en solo lectura y confirma su baja lógica. */
export function BajaPreguntaForm({ preguntaId }: { preguntaId: number }) {
  const router = useRouter();
  const { toast } = useToast();

  const [datos, setDatos] = useState<DatosBaja | null>(null);
  const [cargando, setCargando] = useState(true);
  const [errorCarga, setErrorCarga] = useState<string | null>(null);
  const [errorBaja, setErrorBaja] = useState<string | null>(null);
  const [eliminando, setEliminando] = useState(false);
  const [confirmacion, setConfirmacion] = useState<Confirmacion>("baja");
  const [confirmacionAbierta, setConfirmacionAbierta] = useState(false);

  useEffect(() => {
    let cancelado = false;

    async function cargar() {
      try {
        setCargando(true);
        setErrorCarga(null);

        const pregunta = await obtenerPregunta(preguntaId);
        const [competencia, factor, opcion] = await Promise.all([
          obtenerCompetencia(pregunta.competenciaId),
          obtenerFactorPorId(pregunta.factorId),
          obtenerOpcionRespuesta(pregunta.opcionRespuestaId),
        ]);
        if (cancelado) return;

        setDatos({
          competencia: competencia.nombre ?? "",
          factor: factor.nombre ?? "",
          nombre: pregunta.nombre,
          enunciado: pregunta.enunciado,
          descripcion: pregunta.descripcion ?? "",
          activa: pregunta.activa,
          opcionRespuesta: opcion.nombre,
          items: opcion.items.map((item) => ({
            ...item,
            puntaje:
              pregunta.ponderaciones.find((p) => p.itemOpcionId === item.id)?.ponderacion ?? 0,
          })),
        });
      } catch (err) {
        if (cancelado) return;
        setErrorCarga(err instanceof Error ? err.message : "No se pudo cargar la pregunta.");
      } finally {
        if (!cancelado) setCargando(false);
      }
    }

    cargar();
    return () => {
      cancelado = true;
    };
  }, [preguntaId]);

  function volverAlListado() {
    router.push("/preguntas");
  }

  async function confirmarBaja() {
    try {
      setEliminando(true);
      setErrorBaja(null);
      await eliminarPregunta(preguntaId);
      setConfirmacionAbierta(false);
      toast({ title: MENSAJE_BAJA_EXITOSA });
      router.push("/preguntas");
      router.refresh();
    } catch (err) {
      setConfirmacionAbierta(false);
      setErrorBaja(
        err instanceof ApiError ? err.message : "No se pudo dar de baja la pregunta.",
      );
    } finally {
      setEliminando(false);
    }
  }

  function abrirConfirmacion(tipo: Confirmacion) {
    setConfirmacion(tipo);
    setConfirmacionAbierta(true);
  }

  function confirmarSi() {
    if (confirmacion === "baja") {
      void confirmarBaja();
    } else {
      setConfirmacionAbierta(false);
      volverAlListado();
    }
  }

  if (cargando) {
    return (
      <div className="flex justify-center py-12">
        <Spinner />
      </div>
    );
  }

  if (errorCarga || !datos) {
    return (
      <Surface bordered className="p-6">
        <Stack gap="md">
          <p className="text-sm text-red-600">{errorCarga ?? "No se pudo cargar la pregunta."}</p>
          <div>
            <Button variant="secondary" onClick={volverAlListado}>
              Volver al listado
            </Button>
          </div>
        </Stack>
      </Surface>
    );
  }

  return (
    <>
      <Surface bordered className="p-6">
        <Stack gap="md">
          {errorBaja && (
            <div className="rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-700">
              {errorBaja}
            </div>
          )}

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <TextField label="Competencia" value={datos.competencia} onChange={sinCambios} readOnly disabled />
            <TextField label="Factor" value={datos.factor} onChange={sinCambios} readOnly disabled />
          </div>

          <TextField label="Nombre" value={datos.nombre} onChange={sinCambios} readOnly disabled />
          <TextField label="Enunciado" value={datos.enunciado} onChange={sinCambios} readOnly disabled />

          <TextArea
            label="Descripción"
            rows={3}
            value={datos.descripcion}
            onChange={sinCambios}
            readOnly
            disabled
          />

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <TextField
              label="Estado"
              value={datos.activa ? "Activa" : "Inactiva"}
              onChange={sinCambios}
              readOnly
              disabled
            />
            <TextField
              label="Opción de Respuesta"
              value={datos.opcionRespuesta}
              onChange={sinCambios}
              readOnly
              disabled
            />
          </div>

          <div className="rounded-md border border-[var(--ui-border)] p-4">
            <h2 className="mb-3 text-sm font-semibold">Ponderación por ítem</h2>
            <Tabla
              filas={datos.items}
              claveFila={(item) => item.id}
              etiqueta="Ponderación por ítem"
              columnas={[
                { id: "orden", encabezado: "Orden", tipo: "numero", alinear: "inicio", celda: (item) => item.orden },
                { id: "opcion", encabezado: "Opción", tipo: "principal", celda: (item) => item.descripcion },
                {
                  id: "puntaje",
                  encabezado: "Puntaje",
                  tipo: "numero",
                  alinear: "inicio",
                  celda: (item) => item.puntaje,
                },
              ]}
            />
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="secondary"
              disabled={eliminando}
              onClick={() => abrirConfirmacion("cancelar")}
            >
              Cancelar
            </Button>
            <Button
              type="button"
              variant="destructive"
              disabled={eliminando}
              onClick={() => abrirConfirmacion("baja")}
            >
              Confirmar baja
            </Button>
          </div>
        </Stack>
      </Surface>

      <Modal
        open={confirmacionAbierta}
        onOpenChange={(abierto) => {
          if (!abierto && !eliminando) setConfirmacionAbierta(false);
        }}
        title={confirmacion === "baja" ? "Dar de baja pregunta" : "Cancelar operación"}
      >
        <Stack gap="md">
          <p className="text-sm">
            {confirmacion === "baja" ? MENSAJE_CONFIRMAR_BAJA : MENSAJE_CONFIRMAR_CANCELAR}
          </p>
          <Stack direction="row" gap="sm" justify="end">
            <Button variant="secondary" disabled={eliminando} onClick={() => setConfirmacionAbierta(false)}>
              No
            </Button>
            <Button
              variant={confirmacion === "baja" ? "destructive" : "primary"}
              disabled={eliminando}
              onClick={confirmarSi}
            >
              {eliminando ? "Dando de baja..." : "Sí"}
            </Button>
          </Stack>
        </Stack>
      </Modal>
    </>
  );
}
