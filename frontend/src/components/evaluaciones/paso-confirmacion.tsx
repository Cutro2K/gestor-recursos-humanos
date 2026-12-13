"use client";

import type { ReactNode } from "react";
import { useEffect, useMemo, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { Button, Modal, Stack, Surface, useToast } from "react-ui-lib";
import { Tabla } from "@/components/ui/tabla/tabla";
import { useErrorFeedback } from "@/components/ui/use-error-feedback";
import { ApiError } from "@/service/api";
import type { Candidato } from "@/service/candidatos";
import { descargarClavesExcel, evaluarCandidatos, generarClaves } from "@/service/evaluaciones";
import type { ClaveIngreso, EvaluacionResultado, Puesto } from "@/service/evaluaciones";
import styles from "./evaluaciones.module.css";

/** Selector nativo de "Guardar como" (Chrome y Edge); Firefox y Safari no lo tienen. */
type SelectorGuardado = (opciones: {
  suggestedName: string;
  types: { description: string; accept: Record<string, string[]> }[];
}) => Promise<{
  createWritable: () => Promise<{ write: (datos: Blob) => Promise<void>; close: () => Promise<void> }>;
}>;

function selectorGuardado(): SelectorGuardado | null {
  const candidato = (window as unknown as { showSaveFilePicker?: SelectorGuardado }).showSaveFilePicker;
  return typeof candidato === "function" ? candidato.bind(window) : null;
}

function descargar(archivo: Blob, nombre: string) {
  const url = URL.createObjectURL(archivo);
  const enlace = document.createElement("a");
  enlace.href = url;
  enlace.download = nombre;
  document.body.appendChild(enlace);
  enlace.click();
  enlace.remove();
  // Se libera después: Safari cancela la descarga si la URL se revoca en el mismo tick.
  window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
}

type PasoConfirmacionProps = {
  encabezado: ReactNode;
  puesto: Puesto;
  candidatos: Candidato[];
  onVolver: () => void;
};

/**
 * Pasos 11 a 18 del CU 25: lista final de candidatos con su clave de ingreso (paso 11),
 * [Finalizar] guarda la evaluación con esas claves y el sistema ofrece exportarlas a un archivo
 * Excel en la carpeta que elija el actor. Responder que no (14.A) finaliza el caso de uso.
 */
export function PasoConfirmacion({ encabezado, puesto, candidatos, onVolver }: PasoConfirmacionProps) {
  const router = useRouter();
  const toast = useToast();
  const [claves, setClaves] = useState<ClaveIngreso[] | null>(null);
  const [cargandoClaves, setCargandoClaves] = useState(true);
  const [revision, setRevision] = useState(0);
  const [generando, setGenerando] = useState(false);
  const [resultado, setResultado] = useState<EvaluacionResultado | null>(null);
  const [exportando, setExportando] = useState(false);
  const archivo = useRef<Promise<Blob> | null>(null);
  const { reportError, feedback, hasRetryError, clearError } = useErrorFeedback({ retrying: cargandoClaves });
  const candidatoIds = useMemo(() => candidatos.map((c) => c.id), [candidatos]);

  // Paso 11: las claves se generan al llegar a este paso para mostrarlas antes de Finalizar.
  // No se guardan hasta Finalizar: si el actor cancela (12.A) o vuelve atrás, se descartan.
  useEffect(() => {
    const controller = new AbortController();
    void generarClaves(candidatoIds, controller.signal)
      .then((generadas) => {
        if (controller.signal.aborted) return;
        setClaves(generadas);
        clearError();
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        reportError(error, {
          title: "No pudimos generar las claves de ingreso",
          fallback: "No pudimos generar las claves de ingreso de los candidatos.",
          retry: () => {
            setCargandoClaves(true);
            setRevision((r) => r + 1);
          },
        });
      })
      .finally(() => {
        if (!controller.signal.aborted) setCargandoClaves(false);
      });
    return () => controller.abort();
  }, [candidatoIds, revision, reportError, clearError]);

  const ordenados = useMemo(
    () =>
      [...candidatos].sort(
        (a, b) =>
          a.apellido.localeCompare(b.apellido, "es") || a.nombre.localeCompare(b.nombre, "es") || a.id - b.id,
      ),
    [candidatos],
  );
  const clavePorCandidato = useMemo(
    () => new Map(claves?.map((c) => [c.candidatoId, c.claveIngreso]) ?? []),
    [claves],
  );

  // Pide el Excel apenas se genera la evaluación: así, al elegir exportarlo, la descarga sale
  // dentro del mismo clic, que es lo que los navegadores exigen para guardar un archivo.
  useEffect(() => {
    if (!resultado) return;
    const pedido = descargarClavesExcel(resultado.evaluacionId);
    pedido.catch(() => undefined);
    archivo.current = pedido;
  }, [resultado]);

  /** Pasos 12 y 13. */
  async function finalizar() {
    if (!claves) return;
    setGenerando(true);
    try {
      setResultado(await evaluarCandidatos(puesto.id, claves));
    } catch (error) {
      const mensaje = error instanceof Error ? error.message : "No se pudo generar la evaluación.";
      toast.error(
        error instanceof ApiError && error.status === 409
          ? "No se pueden evaluar los candidatos"
          : "No se pudo generar la evaluación",
        mensaje,
      );
    } finally {
      setGenerando(false);
    }
  }

  const cantidad = resultado?.credenciales.length ?? 0;
  const cuestionariosGenerados =
    cantidad === 1 ? "Se generó 1 cuestionario" : `Se generaron ${cantidad} cuestionarios`;

  /** Flujo 14.A: no exporta y el caso de uso finaliza (14.A.1), volviendo a la pantalla principal. */
  function noExportar() {
    toast.success("Evaluación generada", `${cuestionariosGenerados} para ${puesto.nombre}.`);
    router.push("/");
  }

  /** Pasos 14 a 17; cancelar el selector de carpeta vuelve a la pregunta (16.A). */
  async function exportar() {
    if (!resultado) return;
    const nombre = resultado.nombreArchivoExcel;
    const guardar = selectorGuardado();
    setExportando(true);
    try {
      if (guardar) {
        const destino = await guardar({
          suggestedName: nombre,
          types: [{ description: "Libro de Excel 97-2003", accept: { "application/vnd.ms-excel": [".xls"] } }],
        });
        const datos = await (archivo.current ?? descargarClavesExcel(resultado.evaluacionId));
        const escritura = await destino.createWritable();
        await escritura.write(datos);
        await escritura.close();
      } else {
        descargar(await (archivo.current ?? descargarClavesExcel(resultado.evaluacionId)), nombre);
      }
      // Paso 18: el caso de uso finaliza y vuelve a la pantalla principal.
      toast.success("Cuestionarios generados correctamente", `Las claves se guardaron en el archivo ${nombre}.`);
      router.push("/");
    } catch (error) {
      if (error instanceof DOMException && error.name === "AbortError") return;
      archivo.current = null;
      toast.error(
        "No se pudo exportar el archivo",
        error instanceof Error ? error.message : "No pudimos guardar el archivo Excel.",
      );
    } finally {
      setExportando(false);
    }
  }

  if (hasRetryError) return feedback;

  return (
    <Stack gap="lg" layout={false}>
      {encabezado}
      <Surface as="section" bordered padding="none" layout={false} aria-labelledby="titulo-confirmacion">
        <div className={styles.encabezadoGrilla}>
          <div>
            <h2 id="titulo-confirmacion" className="font-semibold">Candidatos a evaluar</h2>
            <p className={styles.muted}>
              {puesto.nombre} — {puesto.empresa}
            </p>
          </div>
          <span className={styles.muted}>
            {candidatos.length} {candidatos.length === 1 ? "candidato" : "candidatos"}
          </span>
        </div>

        <Tabla
          className="mx-4 mb-4"
          alturaMaxima={340}
          etiqueta="Lista final de candidatos a evaluar"
          filas={ordenados}
          claveFila={(candidato) => candidato.id}
          columnas={[
            { id: "apellido", encabezado: "Apellido", tipo: "principal", celda: (candidato) => candidato.apellido },
            { id: "nombre", encabezado: "Nombre", celda: (candidato) => candidato.nombre },
            { id: "tipoDocumento", encabezado: "Tipo de documento", celda: (candidato) => candidato.tipoDocumento },
            {
              id: "nroDocumento",
              encabezado: "N.º de documento",
              tipo: "codigo",
              celda: (candidato) => candidato.nroDocumento,
            },
            {
              id: "clave",
              encabezado: "Clave de ingreso",
              tipo: "codigo",
              celda: (candidato) => {
                const clave = clavePorCandidato.get(candidato.id);
                return clave ? (
                  <span className={styles.clave}>{clave}</span>
                ) : (
                  <span className={styles.pendiente}>{cargandoClaves ? "Generando…" : "Sin clave"}</span>
                );
              },
            },
          ]}
        />
      </Surface>

      {!resultado && (
        <div className={styles.accionesPaso}>
          <Button variant="secondary" onClick={onVolver} disabled={generando}>
            Volver
          </Button>
          <Button variant="secondary" onClick={() => router.push("/")} disabled={generando}>
            Cancelar
          </Button>
          <Button
            onClick={() => void finalizar()}
            loading={generando}
            disabled={generando || cargandoClaves || claves === null}
          >
            {generando ? "Generando cuestionarios…" : "Finalizar"}
          </Button>
        </div>
      )}

      <Modal
        open={resultado !== null}
        // Cerrar (clic afuera o Escape) equivale a responder "No"; mientras exporta no se cierra.
        onOpenChange={(abierto) => {
          if (!abierto && !exportando) noExportar();
        }}
        showCloseButton={false}
        title="Evaluación generada"
        description={`${cuestionariosGenerados} en estado activo. ¿Desea exportar la lista de candidatos con sus claves a un archivo Excel?`}
        actions={
          <>
            <Button variant="secondary" disabled={exportando} onClick={noExportar}>
              No
            </Button>
            <Button loading={exportando} disabled={exportando} onClick={() => void exportar()}>
              {exportando ? "Exportando…" : "Sí, exportar"}
            </Button>
          </>
        }
      >
        <p className={styles.muted}>
          El archivo se llamará <strong>{resultado?.nombreArchivoExcel}</strong>.
        </p>
      </Modal>
    </Stack>
  );
}
