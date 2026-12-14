// Imports relativos: los tests de node (tests/*.test.mjs) no resuelven el alias "@/".
import { ApiError } from "../../service/api";
import type { Bloque, EstadoCuestionario, Respuestas } from "../../service/cuestionarios";

/** Errores por pregunta: preguntaCuestionarioId (como texto) → mensaje. */
export type Faltantes = Record<string, string>;

/** Flujo 6.A: preguntas del bloque que todavía no tienen una opción elegida. */
export function preguntasSinResponder(bloque: Bloque, respuestas: Respuestas): Faltantes {
  return Object.fromEntries(
    bloque.preguntas
      .filter((pregunta) => respuestas[pregunta.preguntaCuestionarioId] == null)
      .map((pregunta) => [
        String(pregunta.preguntaCuestionarioId),
        `La pregunta ${pregunta.orden} no ha sido respondida.`,
      ]),
  );
}

/** Errores por pregunta que devuelve la API (422 con erroresValidacion), o {} si no hay. */
export function faltantesDelServidor(error: unknown): Faltantes {
  if (!(error instanceof ApiError)) return {};
  const detalle = error.details as { erroresValidacion?: Faltantes | null } | undefined;
  return detalle?.erroresValidacion ?? {};
}

/** Porcentaje de bloques ya respondidos, para el indicador de progreso del wizard. */
export function progreso(numeroBloque: number, totalBloques: number) {
  if (totalBloques <= 0) return 0;
  return Math.round(((numeroBloque - 1) / totalBloques) * 100);
}

/** Título del aviso para un cuestionario que ya no se puede completar. */
export function tituloDeEstadoCerrado(estado: EstadoCuestionario) {
  switch (estado) {
    case "SIN_CONTESTAR":
      return "El cuestionario quedó Sin Contestar";
    case "INCOMPLETO":
      return "El cuestionario quedó Incompleto";
    default:
      return "El cuestionario no está disponible";
  }
}
