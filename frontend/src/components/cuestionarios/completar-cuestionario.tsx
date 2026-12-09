"use client";

import { useEffect, useState } from "react";
import { Button, RadioGroup, Spinner, Stack, Surface, useToast } from "react-ui-lib";
import { ApiError } from "@/service/api";
import {
  guardarBloque,
  iniciarCuestionario,
  obtenerBloqueActual,
  obtenerCuestionarioActual,
} from "@/service/cuestionarios";
import type { Bloque, Cuestionario, Respuestas } from "@/service/cuestionarios";
import { Feedback } from "@/components/ui/feedback";
import { Icon } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";
import { RequestError } from "@/components/ui/request-error";
import {
  faltantesDelServidor,
  preguntasSinResponder,
  progreso,
  tituloDeEstadoCerrado,
} from "./cuestionario-validation";
import type { Faltantes } from "./cuestionario-validation";
import styles from "./cuestionarios.module.css";

const mensajeDeError = (error: unknown, porDefecto: string) =>
  error instanceof Error && error.message ? error.message : porDefecto;

/**
 * CU 26 - Completar cuestionario. El candidato entra con su documento y clave (CU 01) y el
 * backend identifica el cuestionario por la sesión.
 * 1. Instrucciones (Aceptar / Cancelar), con los plazos 1.A y 1.B aplicados al cargar.
 * 2. Wizard por bloques con indicador de progreso; no se puede volver a un bloque ya enviado.
 * 3. Validación 6.A: todas las preguntas del bloque deben tener respuesta.
 * 4. Confirmación final cuando el cuestionario queda Completo.
 */
export function CompletarCuestionario() {
  const toast = useToast();
  const [cuestionario, setCuestionario] = useState<Cuestionario | null>(null);
  const [bloque, setBloque] = useState<Bloque | null>(null);
  const [respuestas, setRespuestas] = useState<Respuestas>({});
  const [faltantes, setFaltantes] = useState<Faltantes>({});
  const [cargando, setCargando] = useState(true);
  const [errorCarga, setErrorCarga] = useState<string | null>(null);
  const [errorAccion, setErrorAccion] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const [cancelado, setCancelado] = useState(false);
  const [intento, setIntento] = useState(0);

  function mostrarBloque(siguiente: Bloque | null) {
    setBloque(siguiente);
    setRespuestas({});
    setFaltantes({});
  }

  // Paso 1 (y flujo 1.C): estado actual; si está en proceso, retoma el bloque pendiente.
  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    void obtenerCuestionarioActual(signal)
      .then(async (actual) => {
        const pendiente = actual.estado === "EN_PROCESO" ? await obtenerBloqueActual(actual.id, signal) : null;
        if (signal.aborted) return;
        setErrorCarga(null);
        setCuestionario(actual);
        setBloque(pendiente);
        setRespuestas({});
        setFaltantes({});
      })
      .catch((error) => {
        if (!signal.aborted) setErrorCarga(mensajeDeError(error, "No se pudo cargar el cuestionario."));
      })
      .finally(() => {
        if (!signal.aborted) setCargando(false);
      });
    return () => controller.abort();
  }, [intento]);

  /** Un 422 por plazo vencido cambia el estado en el servidor: se recarga para mostrarlo. */
  async function informarError(error: unknown, porDefecto: string) {
    setErrorAccion(mensajeDeError(error, porDefecto));
    if (error instanceof ApiError && error.status === 422) {
      const actual = await obtenerCuestionarioActual().catch(() => null);
      if (actual && actual.estado !== cuestionario?.estado) {
        setCuestionario(actual);
        setBloque(null);
      }
    }
  }

  async function aceptarInstrucciones() {
    if (!cuestionario) return;
    setEnviando(true);
    setErrorAccion(null);
    try {
      const iniciado = await iniciarCuestionario(cuestionario.id);
      setCuestionario(iniciado);
      mostrarBloque(await obtenerBloqueActual(iniciado.id));
    } catch (error) {
      await informarError(error, "No se pudo iniciar el cuestionario.");
    } finally {
      setEnviando(false);
    }
  }

  async function enviarBloque() {
    if (!cuestionario || !bloque) return;
    const sinResponder = preguntasSinResponder(bloque, respuestas);
    if (Object.keys(sinResponder).length > 0) {
      setFaltantes(sinResponder);
      return;
    }
    setEnviando(true);
    setErrorAccion(null);
    try {
      const actualizado = await guardarBloque(cuestionario.id, bloque.id, respuestas);
      setCuestionario(actualizado);
      if (actualizado.estado === "COMPLETO") {
        setBloque(null);
        toast.success("Cuestionario completo", actualizado.mensaje ?? "El Cuestionario ha sido completado con éxito.");
      } else {
        mostrarBloque(await obtenerBloqueActual(actualizado.id));
      }
    } catch (error) {
      const delServidor = faltantesDelServidor(error);
      if (Object.keys(delServidor).length > 0) setFaltantes(delServidor);
      else await informarError(error, "No se pudo guardar el bloque.");
    } finally {
      setEnviando(false);
    }
  }

  const encabezado = (
    <PageHeader
      eyebrow="Evaluación"
      title="Cuestionario"
      description={cuestionario ? `Puesto: ${cuestionario.puesto}` : "Completá el cuestionario asignado."}
    />
  );

  if (cargando) {
    return (
      <Stack gap="lg">
        {encabezado}
        <div role="status">
          <Stack direction="row" align="center" gap="sm">
            <Spinner size="sm" />
            <span className="text-sm text-[var(--ui-muted)]">Cargando el cuestionario…</span>
          </Stack>
        </div>
      </Stack>
    );
  }

  if (errorCarga || !cuestionario) {
    return (
      <Stack gap="lg">
        {encabezado}
        <RequestError
          title="No pudimos cargar tu cuestionario"
          description={errorCarga ?? "Intentá nuevamente."}
          onRetry={() => {
            setCargando(true);
            setErrorCarga(null);
            setIntento((n) => n + 1);
          }}
        />
      </Stack>
    );
  }

  const cerrado = cuestionario.estado === "SIN_CONTESTAR" || cuestionario.estado === "INCOMPLETO";

  return (
    <Stack gap="lg">
      {encabezado}

      {errorAccion && !cerrado && <Feedback title="No se pudo continuar" variant="error">{errorAccion}</Feedback>}

      {cerrado && (
        <Feedback title={tituloDeEstadoCerrado(cuestionario.estado)} variant="error">
          {cuestionario.mensaje ?? errorAccion ?? "El cuestionario ya no se puede completar."}
        </Feedback>
      )}

      {cuestionario.estado === "ACTIVO" && cancelado && (
        <Surface bordered padding="md" layout={false}>
          <Stack gap="md">
            <Feedback title="Cancelaste el inicio del cuestionario">
              Podés volver a ingresar más tarde, mientras te queden accesos y no venza el plazo.
            </Feedback>
            <div className={styles.acciones}>
              <Button variant="secondary" onClick={() => setCancelado(false)}>
                Ver instrucciones
              </Button>
            </div>
          </Stack>
        </Surface>
      )}

      {cuestionario.estado === "ACTIVO" && !cancelado && (
        <Surface bordered padding="md" layout={false}>
          <Stack gap="md">
            <h2 className="text-lg font-semibold">Instrucciones</h2>
            <p className={styles.instrucciones}>{cuestionario.instrucciones}</p>
            <dl className={styles.datos}>
              <div>
                <dt>Tiempo máximo:</dt>
                <dd>{cuestionario.tiempoMaximoMinutos} minutos</dd>
              </div>
              <div>
                <dt>Accesos:</dt>
                <dd>
                  {cuestionario.cantidadAccesos} de {cuestionario.cantidadMaximaAccesos}
                </dd>
              </div>
            </dl>
            <p className={styles.aviso}>
              Al aceptar empieza a correr el tiempo. Una vez enviado un bloque no podrás volver a verlo ni modificarlo.
            </p>
            <div className={styles.acciones}>
              <Button variant="secondary" disabled={enviando} onClick={() => setCancelado(true)}>
                Cancelar
              </Button>
              <Button loading={enviando} onClick={() => void aceptarInstrucciones()}>
                Aceptar
              </Button>
            </div>
          </Stack>
        </Surface>
      )}

      {cuestionario.estado === "EN_PROCESO" && bloque && (
        <Surface bordered padding="md" layout={false}>
          <Stack gap="md">
            <div className={styles.progreso}>
              <div className={styles.progresoTexto}>
                <span>
                  Bloque <strong>{bloque.numero}</strong> de <strong>{bloque.totalBloques}</strong>
                </span>
                <span>{progreso(bloque.numero, bloque.totalBloques)}% completado</span>
              </div>
              <div
                className={styles.barra}
                role="progressbar"
                aria-label="Progreso del cuestionario"
                aria-valuemin={0}
                aria-valuemax={bloque.totalBloques}
                aria-valuenow={bloque.numero - 1}
              >
                <div
                  className={styles.barraRelleno}
                  style={{ width: `${progreso(bloque.numero, bloque.totalBloques)}%` }}
                />
              </div>
            </div>

            {bloque.preguntas.map((pregunta) => {
              const clave = String(pregunta.preguntaCuestionarioId);
              const elegida = respuestas[pregunta.preguntaCuestionarioId];
              return (
                <div key={clave} className={styles.pregunta} data-error={Boolean(faltantes[clave])}>
                  <RadioGroup
                    label={`${pregunta.orden}. ${pregunta.enunciado}`}
                    name={`pregunta-${clave}`}
                    orientation="vertical"
                    value={elegida == null ? "" : String(elegida)}
                    error={faltantes[clave]}
                    disabled={enviando}
                    options={pregunta.opciones.map((opcion) => ({
                      value: String(opcion.opcionCuestionarioId),
                      label: opcion.descripcion,
                    }))}
                    onValueChange={(valor) => {
                      setRespuestas((actuales) => ({ ...actuales, [pregunta.preguntaCuestionarioId]: Number(valor) }));
                      setFaltantes((actuales) => {
                        const resto = { ...actuales };
                        delete resto[clave];
                        return resto;
                      });
                    }}
                  />
                </div>
              );
            })}

            <div className={styles.acciones}>
              <Button loading={enviando} onClick={() => void enviarBloque()}>
                {bloque.ultimo ? "Finalizar" : "Siguiente"}
              </Button>
            </div>
          </Stack>
        </Surface>
      )}

      {cuestionario.estado === "COMPLETO" && (
        <Surface bordered padding="md" layout={false}>
          <div className={styles.final} role="status">
            <Icon name="check" className={styles.finalIcono} />
            <h2 className="text-xl font-semibold">El Cuestionario ha sido completado con éxito.</h2>
            <p className="text-sm text-[var(--ui-muted)]">
              Gracias por responder. Ya podés cerrar la sesión; la consultora se va a comunicar con vos.
            </p>
          </div>
        </Surface>
      )}
    </Stack>
  );
}
