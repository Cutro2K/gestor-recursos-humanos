/**
 * Validaciones de cliente compartidas por el alta (CU 21) y la modificación (CU 22) de preguntas.
 * Reflejan las del backend (GestorPreguntas): el backend sigue siendo la fuente de verdad.
 */

export const LIMITES_PREGUNTA = { nombre: 50, enunciado: 255 } as const;

/** CU 21 (TP1, pág. 9): "La sumatoria de puntajes no es exactamente 10". */
export const SUMA_PONDERACIONES = 10;
export const MENSAJE_SUMA_PONDERACIONES = "La sumatoria de puntajes no es exactamente 10.";

export type ItemPonderable = { id: number; descripcion: string };

/** Valores ingresados por ítem, tal como los escribe el usuario (texto). */
export type ValoresPonderacion = Record<number, string | undefined>;

export type DatosPregunta = {
  nombre: string;
  enunciado: string;
  opcionRespuestaId: number | null;
  /** Solo se controla en el alta: en la modificación el factor queda fijo. */
  factorId?: number | null;
  requiereFactor: boolean;
};

function aNumero(valor: string | undefined): number | null {
  if (valor === undefined || valor.trim() === "") return null;
  const numero = Number(valor);
  return Number.isFinite(numero) ? numero : null;
}

/** Suma de los puntajes válidos, redondeada a centésimos para evitar errores de coma flotante. */
export function sumarPonderaciones(items: ItemPonderable[], valores: ValoresPonderacion): number {
  const suma = items.reduce((acc, item) => acc + (aNumero(valores[item.id]) ?? 0), 0);
  return Math.round(suma * 100) / 100;
}

export function sumaPonderacionesValida(items: ItemPonderable[], valores: ValoresPonderacion): boolean {
  return sumarPonderaciones(items, valores) === SUMA_PONDERACIONES;
}

/** Una ponderación numérica ≥ 0 por ítem y la suma exactamente 10. */
export function validarPonderaciones(items: ItemPonderable[], valores: ValoresPonderacion): string[] {
  const errores: string[] = [];
  for (const item of items) {
    const numero = aNumero(valores[item.id]);
    if (numero === null || numero < 0) {
      errores.push(`La ponderación de "${item.descripcion}" debe ser un número mayor o igual a 0.`);
    }
  }
  if (items.length > 0 && errores.length === 0 && !sumaPonderacionesValida(items, valores)) {
    errores.push(`${MENSAJE_SUMA_PONDERACIONES} (actual: ${sumarPonderaciones(items, valores)})`);
  }
  return errores;
}

export function validarPregunta(
  datos: DatosPregunta,
  items: ItemPonderable[],
  valores: ValoresPonderacion,
): string[] {
  const errores: string[] = [];
  const nombre = datos.nombre.trim();
  const enunciado = datos.enunciado.trim();

  if (datos.requiereFactor && !datos.factorId) errores.push("Debe seleccionar un factor.");

  if (!nombre) errores.push("El nombre es obligatorio.");
  else if (nombre.length > LIMITES_PREGUNTA.nombre)
    errores.push(`El nombre no puede superar los ${LIMITES_PREGUNTA.nombre} caracteres.`);

  if (!enunciado) errores.push("El enunciado es obligatorio.");
  else if (enunciado.length > LIMITES_PREGUNTA.enunciado)
    errores.push(`El enunciado no puede superar los ${LIMITES_PREGUNTA.enunciado} caracteres.`);

  if (!datos.opcionRespuestaId) errores.push("Debe seleccionar una opción de respuesta.");
  else errores.push(...validarPonderaciones(items, valores));

  return errores;
}

export function aPonderaciones(items: ItemPonderable[], valores: ValoresPonderacion) {
  return items.map((item) => ({ itemOpcionId: item.id, ponderacion: Number(valores[item.id]) }));
}
