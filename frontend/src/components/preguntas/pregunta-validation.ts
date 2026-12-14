/**
 * Validaciones de cliente compartidas por el alta (CU 21) y la modificación (CU 22) de preguntas.
 * Reflejan las del backend (GestorPreguntas): el backend sigue siendo la fuente de verdad.
 */

export const LIMITES_PREGUNTA = { nombre: 50, enunciado: 255, descripcion: 200 } as const;

/** CU 21 (TP1, pág. 9): "La sumatoria de puntajes no es exactamente 10". */
export const SUMA_PONDERACIONES = 10;
export const MENSAJE_SUMA_PONDERACIONES = "La sumatoria de puntajes no es exactamente 10.";

/** Títulos de los mensajes de error de CU 21 (TP1). */
export const TITULO_CAMPOS_VACIOS = "Campos vacíos";
export const TITULO_PREGUNTA_DUPLICADA = "Pregunta duplicada";
export const TITULO_SUMA_PONDERACIONES = "La sumatoria de puntajes no es exactamente 10";
export const TITULO_DATOS_INVALIDOS = "Revisá los datos de la pregunta";

export const MENSAJES_CAMPO_VACIO = {
  competencia: "Debe seleccionar una competencia.",
  factor: "Debe seleccionar un factor.",
  nombre: "El nombre es obligatorio.",
  enunciado: "El enunciado es obligatorio.",
  opcionRespuesta: "Debe seleccionar una opción de respuesta.",
} as const;

const PREFIJO_PUNTAJE_VACIO = "Falta el puntaje de";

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
  /** Opcional: si no se informa, no se controla su longitud. */
  descripcion?: string;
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
    const valor = valores[item.id];
    if (valor === undefined || valor.trim() === "") {
      errores.push(`${PREFIJO_PUNTAJE_VACIO} "${item.descripcion}".`);
      continue;
    }
    const numero = aNumero(valor);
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

  if (datos.requiereFactor && !datos.factorId) errores.push(MENSAJES_CAMPO_VACIO.factor);

  if (!nombre) errores.push(MENSAJES_CAMPO_VACIO.nombre);
  else if (nombre.length > LIMITES_PREGUNTA.nombre)
    errores.push(`El nombre no puede superar los ${LIMITES_PREGUNTA.nombre} caracteres.`);

  if (!enunciado) errores.push(MENSAJES_CAMPO_VACIO.enunciado);
  else if (enunciado.length > LIMITES_PREGUNTA.enunciado)
    errores.push(`El enunciado no puede superar los ${LIMITES_PREGUNTA.enunciado} caracteres.`);

  const descripcion = datos.descripcion?.trim() ?? "";
  if (descripcion.length > LIMITES_PREGUNTA.descripcion)
    errores.push(`La descripción no puede superar los ${LIMITES_PREGUNTA.descripcion} caracteres.`);

  if (!datos.opcionRespuestaId) errores.push(MENSAJES_CAMPO_VACIO.opcionRespuesta);
  else errores.push(...validarPonderaciones(items, valores));

  return errores;
}

function esErrorCampoVacio(error: string): boolean {
  return (
    (Object.values(MENSAJES_CAMPO_VACIO) as string[]).includes(error) ||
    error.startsWith(PREFIJO_PUNTAJE_VACIO)
  );
}

/**
 * Título del mensaje de error según TP1 (CU 21): "Campos vacíos" si falta algún obligatorio,
 * el de la sumatoria si ese es el problema, o uno genérico para el resto (p. ej. longitudes).
 */
export function tituloErroresPregunta(errores: string[]): string {
  if (errores.some(esErrorCampoVacio)) return TITULO_CAMPOS_VACIOS;
  if (errores.some((e) => e.startsWith(MENSAJE_SUMA_PONDERACIONES))) return TITULO_SUMA_PONDERACIONES;
  return TITULO_DATOS_INVALIDOS;
}

export function aPonderaciones(items: ItemPonderable[], valores: ValoresPonderacion) {
  return items.map((item) => ({ itemOpcionId: item.id, ponderacion: Number(valores[item.id]) }));
}
