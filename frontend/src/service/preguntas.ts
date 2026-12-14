import { apiRequest } from "./api";

export type Competencia = {
  id: number;
  codigo: string;
  nombre: string;
  tipo: "TECNICA" | "ACTITUDINAL";
};

export type Factor = {
  id: number;
  competenciaId: number;
  codigo: string;
  nombre: string;
  orden: number;
};

export type ItemOpcion = {
  id: number;
  orden: number;
  descripcion: string;
};

/** Opción de respuesta del listado (GET /opciones-respuesta): no trae los ítems. */
export type OpcionRespuestaResumen = {
  id: number;
  nombre: string;
  descripcion?: string;
};

/** Opción de respuesta con sus ítems (GET /opciones-respuesta/{id}). */
export type OpcionRespuesta = OpcionRespuestaResumen & {
  items: ItemOpcion[];
};

export type ListadoPregunta = {
  id: number;
  nombre: string;
  enunciado: string;
  factorId: number;
  nombreFactor: string;
  competenciaId: number;
  nombreCompetencia: string;
  opcionRespuestaId: number;
  nombreOpcionRespuesta: string;
  activa: boolean;
};

export type FiltrosPreguntas = {
  competenciaId?: number;
  factorId?: number;
  nombre?: string;
  enunciado?: string;
  activa?: boolean;
  offset?: number;
  cantidad?: number;
};

/** PonderacionDTO: puntaje que otorga un ítem de la opción de respuesta. */
export type Ponderacion = { itemOpcionId: number; ponderacion: number };

/** PreguntaDTO devuelto por GET /preguntas/{id}, POST y PUT. */
export type PreguntaDetalle = {
  id: number;
  competenciaId: number;
  factorId: number;
  opcionRespuestaId: number;
  nombre: string;
  enunciado: string;
  descripcion: string | null;
  activa: boolean;
  ponderaciones: Ponderacion[];
};

export type NuevaPreguntaPayload = {
  factorId: number;
  opcionRespuestaId: number;
  nombre: string;
  enunciado: string;
  descripcion?: string;
  ponderaciones: Ponderacion[];
  activa?: boolean;
};

/** En la modificación (CU 22) la competencia y el factor quedan fijos: no se envían. */
export type ModificarPreguntaPayload = Omit<NuevaPreguntaPayload, "factorId">;

export async function listarCompetencias(): Promise<Competencia[]> {
  return (await apiRequest<Competencia[]>("/competencias")) ?? [];
}

export async function listarFactoresPorCompetencia(competenciaId: number): Promise<Factor[]> {
  return (await apiRequest<Factor[]>(`/factores/competencia/${competenciaId}`)) ?? [];
}

export async function listarOpcionesRespuesta(): Promise<OpcionRespuestaResumen[]> {
  return (await apiRequest<OpcionRespuestaResumen[]>("/opciones-respuesta?cantidad=100")) ?? [];
}

/** Detalle de la opción de respuesta con sus ítems ordenados por `orden`. */
export async function obtenerOpcionRespuesta(id: number): Promise<OpcionRespuesta> {
  const opcion = await apiRequest<OpcionRespuesta>(`/opciones-respuesta/${id}`);
  if (!opcion) throw new Error(`No se encontró la opción de respuesta #${id}.`);
  return { ...opcion, items: [...(opcion.items ?? [])].sort((a, b) => a.orden - b.orden) };
}

export async function listarPreguntas(filtros: FiltrosPreguntas = {}): Promise<ListadoPregunta[]> {
  const params = new URLSearchParams();
  if (filtros.competenciaId) params.set("competenciaId", String(filtros.competenciaId));
  if (filtros.factorId) params.set("factorId", String(filtros.factorId));
  if (filtros.nombre?.trim()) params.set("nombre", filtros.nombre.trim());
  if (filtros.enunciado?.trim()) params.set("enunciado", filtros.enunciado.trim());
  if (filtros.activa !== undefined) params.set("activa", String(filtros.activa));
  if (filtros.offset !== undefined) params.set("offset", String(filtros.offset));
  if (filtros.cantidad !== undefined) params.set("cantidad", String(filtros.cantidad));

  const query = params.toString();
  return (await apiRequest<ListadoPregunta[]>(`/preguntas${query ? `?${query}` : ""}`)) ?? [];
}

/** CU 22 / CU 23: detalle de la pregunta con sus ponderaciones. Endpoint: GET /api/preguntas/{id} */
export async function obtenerPregunta(id: number): Promise<PreguntaDetalle> {
  const pregunta = await apiRequest<PreguntaDetalle>(`/preguntas/${id}`);
  if (!pregunta) throw new Error(`No se encontró la pregunta #${id}.`);
  return pregunta;
}

/** CU 21. Endpoint: POST /api/preguntas */
export function crearPregunta(datos: NuevaPreguntaPayload) {
  return apiRequest<PreguntaDetalle>("/preguntas", { method: "POST", json: datos });
}

/** Borrador que devuelve la generación con IA: tiene la forma de la pregunta, pero sin ID. */
export type BorradorPregunta = Omit<PreguntaDetalle, "id"> & { id: null };

/**
 * CU 21, [GENERAR CON IA]: redacta con un modelo local el nombre, enunciado, descripción y
 * ponderaciones de una pregunta. No guarda nada. Endpoint: POST /api/preguntas/borrador
 */
export async function generarBorradorPregunta(
  factorId: number,
  opcionRespuestaId: number,
  signal?: AbortSignal,
): Promise<BorradorPregunta> {
  const borrador = await apiRequest<BorradorPregunta>("/preguntas/borrador", {
    method: "POST",
    json: { factorId, opcionRespuestaId },
    signal,
  });
  if (!borrador) throw new Error("El servidor no devolvió el borrador de la pregunta.");
  return borrador;
}

/** CU 22. Endpoint: PUT /api/preguntas/{id} */
export function modificarPregunta(id: number, datos: ModificarPreguntaPayload) {
  return apiRequest<PreguntaDetalle>(`/preguntas/${id}`, { method: "PUT", json: datos });
}

/** CU 23: baja lógica (el backend registra la auditoría). Endpoint: DELETE /api/preguntas/{id} */
export async function eliminarPregunta(id: number): Promise<void> {
  await apiRequest<void>(`/preguntas/${id}`, { method: "DELETE" });
}
