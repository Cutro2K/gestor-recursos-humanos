import type {
  EvaluacionResumen,
  LineaOrdenMerito,
  PuntajeCompetencia,
} from "../../service/evaluaciones";

export type EstadoCuestionario = LineaOrdenMerito["estado"];

/** Orden de los grupos del reporte impreso (CU 28, TP1). */
export const ORDEN_ESTADOS: readonly EstadoCuestionario[] = [
  "COMPLETO",
  "EN_PROCESO",
  "ACTIVO",
  "INCOMPLETO",
  "SIN_CONTESTAR",
];

export const ETIQUETAS_ESTADO: Record<EstadoCuestionario, string> = {
  COMPLETO: "Completo",
  EN_PROCESO: "En proceso",
  ACTIVO: "Activo",
  INCOMPLETO: "Incompleto",
  SIN_CONTESTAR: "Sin contestar",
};

function normalizar(texto: string): string {
  return texto
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .trim()
    .toLowerCase();
}

/** Nombres de puesto distintos para el combo Puesto, ordenados alfabéticamente. */
export function opcionesPuesto(evaluaciones: EvaluacionResumen[]): string[] {
  const unicos = new Set(evaluaciones.map((e) => e.puestoNombre));
  return [...unicos].sort((a, b) => a.localeCompare(b, "es"));
}

export type CriteriosBusquedaPuesto = {
  /** Nombre exacto del puesto; vacío = todos. */
  puesto: string;
  /** Texto libre: contiene, sin distinguir mayúsculas ni acentos; vacío = todas. */
  empresa: string;
};

/** Búsqueda de puesto: filtra en el cliente las evaluaciones por puesto y empresa. */
export function filtrarEvaluaciones(
  evaluaciones: EvaluacionResumen[],
  criterios: CriteriosBusquedaPuesto,
): EvaluacionResumen[] {
  const empresa = normalizar(criterios.empresa);
  return evaluaciones.filter(
    (e) =>
      (criterios.puesto === "" || e.puestoNombre === criterios.puesto) &&
      (empresa === "" || normalizar(e.empresa).includes(empresa)),
  );
}

export type ResultadoPonderacion =
  | { ok: true; valor: number | null }
  | { ok: false; error: string };

/**
 * Ponderación mínima del filtro de mérito: número de hasta 2 dígitos enteros
 * (admite hasta 2 decimales con coma o punto). Vacío = sin filtro.
 */
export function parsearPonderacionMinima(texto: string): ResultadoPonderacion {
  const limpio = texto.trim();
  if (limpio === "") return { ok: true, valor: null };
  if (!/^\d{1,2}([.,]\d{1,2})?$/.test(limpio)) {
    return {
      ok: false,
      error: "La ponderación mínima debe ser un número de hasta 2 dígitos.",
    };
  }
  return { ok: true, valor: Number(limpio.replace(",", ".")) };
}

export type FiltrosMerito = {
  /** modeloCompetenciaId elegido; null = se compara contra el puntaje total. */
  competenciaId: number | null;
  /** Valor mínimo; null = sin filtro. */
  minimo: number | null;
};

/** Puntaje del candidato que se compara con el filtro (competencia o total). */
export function puntajeFiltrado(
  candidato: LineaOrdenMerito,
  competenciaId: number | null,
): number | null {
  if (competenciaId === null) return candidato.puntajeObtenido;
  const comp = candidato.competencias.find((c) => c.modeloCompetenciaId === competenciaId);
  return comp?.puntajeObtenido ?? null;
}

/** Filtros de mérito: deja los candidatos con puntaje mayor o igual al mínimo. */
export function filtrarCandidatosPorMerito(
  candidatos: LineaOrdenMerito[],
  filtros: FiltrosMerito,
): LineaOrdenMerito[] {
  const { competenciaId, minimo } = filtros;
  if (minimo === null) return candidatos;
  return candidatos.filter((c) => {
    const puntaje = puntajeFiltrado(c, competenciaId);
    return puntaje !== null && puntaje >= minimo;
  });
}

/** Diferencia del detalle individual: obtenido − esperado (null si no hay puntaje). */
export function diferenciaCompetencia(comp: PuntajeCompetencia): number | null {
  if (comp.puntajeObtenido === null || comp.puntajeObtenido === undefined) return null;
  return Math.round((comp.puntajeObtenido - comp.ponderacionMinima) * 100) / 100;
}

/** Orden por puntaje total descendente (sin puntaje al final), desempate por apellido y nombre. */
export function ordenarPorPuntaje(candidatos: LineaOrdenMerito[]): LineaOrdenMerito[] {
  return [...candidatos].sort((a, b) => {
    const pa = a.puntajeObtenido;
    const pb = b.puntajeObtenido;
    if (pa !== pb) {
      if (pa === null) return 1;
      if (pb === null) return -1;
      return pb - pa;
    }
    return (
      a.apellido.localeCompare(b.apellido, "es") ||
      a.nombre.localeCompare(b.nombre, "es") ||
      a.candidatoId - b.candidatoId
    );
  });
}

export type GrupoEstado = {
  estado: EstadoCuestionario;
  etiqueta: string;
  candidatos: LineaOrdenMerito[];
};

/** Reporte impreso: agrupa por estado del cuestionario y ordena cada grupo por puntaje. */
export function agruparPorEstado(candidatos: LineaOrdenMerito[]): GrupoEstado[] {
  return ORDEN_ESTADOS.map((estado) => ({
    estado,
    etiqueta: ETIQUETAS_ESTADO[estado],
    candidatos: ordenarPorPuntaje(candidatos.filter((c) => c.estado === estado)),
  })).filter((g) => g.candidatos.length > 0);
}
