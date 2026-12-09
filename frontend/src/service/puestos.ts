import { apiRequest } from "./api";

/** Competencia que requiere un puesto, con la ponderación mínima exigida (0 a 10). */
export type CompetenciaRequerida = {
  competenciaId: number;
  nombre?: string;
  ponderacionMinima: number;
};

export type Puesto = {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string;
  empresa: string;
  competencias: CompetenciaRequerida[];
};

export type CrearPuestoInput = {
  codigo: string;
  nombre: string;
  descripcion: string;
  empresa: string;
  competencias: { competenciaId: number; ponderacionMinima: number }[];
};

export type FiltrosPuestos = {
  codigo?: string;
  nombre?: string;
  empresa?: string;
};

/**
 * Consulta los puestos activos con sus competencias, con filtros opcionales (criterio contiene).
 */
export async function listarPuestosCatalogo(
  filtros?: FiltrosPuestos,
  signal?: AbortSignal,
): Promise<Puesto[]> {
  const query = new URLSearchParams();

  if (filtros?.codigo?.trim()) query.set("codigo", filtros.codigo.trim());
  if (filtros?.nombre?.trim()) query.set("nombre", filtros.nombre.trim());
  if (filtros?.empresa?.trim()) query.set("empresa", filtros.empresa.trim());

  const queryString = query.toString();
  const ruta = queryString ? `puestos?${queryString}` : "puestos";

  return (await apiRequest<Puesto[]>(ruta, { signal })) ?? [];
}

/**
 * Da de alta un puesto con sus competencias requeridas (CU 09).
 */
export async function crearPuesto(datos: CrearPuestoInput, signal?: AbortSignal): Promise<Puesto> {
  const payload = {
    codigo: datos.codigo.trim(),
    nombre: datos.nombre.trim(),
    descripcion: datos.descripcion.trim(),
    empresa: datos.empresa.trim(),
    competencias: datos.competencias.map(({ competenciaId, ponderacionMinima }) => ({
      competenciaId,
      ponderacionMinima,
    })),
  };

  const resultado = await apiRequest<Puesto>("puestos", { method: "POST", json: payload, signal });
  if (!resultado) {
    throw new Error("No se recibió la confirmación del puesto creado.");
  }
  return resultado;
}
