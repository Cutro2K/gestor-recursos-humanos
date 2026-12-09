import { apiRequest } from "./api";

// Contratos de CuestionarioController (CU 26 - Completar cuestionario).

export type EstadoCuestionario = "ACTIVO" | "EN_PROCESO" | "COMPLETO" | "INCOMPLETO" | "SIN_CONTESTAR";

export type Cuestionario = {
  id: number;
  estado: EstadoCuestionario;
  puesto: string;
  instrucciones: string;
  bloqueActual: number | null;
  totalBloques: number;
  cantidadAccesos: number;
  cantidadMaximaAccesos: number;
  tiempoMaximoMinutos: number;
  /** Aviso de los flujos 1.A / 1.B o de finalización. */
  mensaje: string | null;
};

export type OpcionCuestionario = { opcionCuestionarioId: number; orden: number; descripcion: string };

export type PreguntaCuestionario = {
  preguntaCuestionarioId: number;
  orden: number;
  enunciado: string;
  opciones: OpcionCuestionario[];
};

export type Bloque = {
  id: number;
  numero: number;
  totalBloques: number;
  ultimo: boolean;
  preguntas: PreguntaCuestionario[];
};

/** Opción elegida por cada pregunta del bloque: preguntaCuestionarioId → opcionCuestionarioId. */
export type Respuestas = Record<number, number>;

/**
 * Estado e instrucciones del cuestionario de la sesión; aplica los plazos 1.A / 1.B.
 * Endpoint: GET /api/cuestionarios/actual (CU 26, paso 1)
 */
export async function obtenerCuestionarioActual(signal?: AbortSignal) {
  return (await apiRequest<Cuestionario>("cuestionarios/actual", { signal })) as Cuestionario;
}

/**
 * Acepta las instrucciones: sortea las preguntas y arma los bloques.
 * Endpoint: POST /api/cuestionarios/{id}/iniciar (CU 26, pasos 2 y 3)
 */
export async function iniciarCuestionario(id: number) {
  return (await apiRequest<Cuestionario>(`cuestionarios/${id}/iniciar`, { method: "POST" })) as Cuestionario;
}

/**
 * Bloque pendiente del wizard.
 * Endpoint: GET /api/cuestionarios/{id}/bloque-actual (CU 26, paso 4)
 */
export async function obtenerBloqueActual(id: number, signal?: AbortSignal) {
  return (await apiRequest<Bloque>(`cuestionarios/${id}/bloque-actual`, { signal })) as Bloque;
}

/**
 * Guarda el bloque respondido; si es el último, el backend finaliza el cuestionario.
 * Endpoint: POST /api/cuestionarios/{id}/bloque (CU 26, pasos 5 a 8)
 */
export async function guardarBloque(id: number, bloqueId: number, respuestas: Respuestas) {
  return (await apiRequest<Cuestionario>(`cuestionarios/${id}/bloque`, {
    method: "POST",
    json: {
      bloqueId,
      respuestas: Object.entries(respuestas).map(([preguntaCuestionarioId, opcionCuestionarioId]) => ({
        preguntaCuestionarioId: Number(preguntaCuestionarioId),
        opcionCuestionarioId,
      })),
    },
  })) as Cuestionario;
}

/**
 * Calcula los puntajes si ya no quedan bloques; es idempotente.
 * Endpoint: POST /api/cuestionarios/{id}/finalizar (CU 26, paso 8)
 */
export async function finalizarCuestionario(id: number) {
  return (await apiRequest<Cuestionario>(`cuestionarios/${id}/finalizar`, { method: "POST" })) as Cuestionario;
}
