/**
 * Reglas puras de validación del alta de Puesto (CU 09), alineadas con las restricciones de
 * Bean Validation de PuestoDetalleDTO y CompetenciaRequeridaDTO en el backend.
 */
export const LIMITES_PUESTO = {
  codigo: 20,
  nombre: 75,
  empresa: 100,
  descripcion: 1000,
  ponderacionMinima: 0,
  ponderacionMaxima: 10,
} as const;

export type DatosPuestoForm = {
  codigo: string;
  nombre: string;
  empresa: string;
  descripcion: string;
};

export type CampoPuesto = keyof DatosPuestoForm;

export type ErroresDatosPuesto = Partial<Record<CampoPuesto, string>>;

export type CompetenciaAgregada = {
  competenciaId: number;
  nombre: string;
  ponderacionMinima: number;
};

export type ErroresCompetenciaNueva = {
  competencia?: string;
  ponderacion?: string;
};

const OBLIGATORIOS: Record<CampoPuesto, string> = {
  codigo: "El código es obligatorio.",
  nombre: "El nombre del puesto es obligatorio.",
  empresa: "La empresa es obligatoria.",
  descripcion: "La descripción es obligatoria.",
};

const NOMBRES_CAMPO: Record<CampoPuesto, string> = {
  codigo: "El código",
  nombre: "El nombre",
  empresa: "La empresa",
  descripcion: "La descripción",
};

/** Valida los datos principales: todos son obligatorios y tienen un largo máximo. */
export function validarDatosPuesto(datos: DatosPuestoForm): ErroresDatosPuesto {
  const errores: ErroresDatosPuesto = {};

  for (const campo of Object.keys(OBLIGATORIOS) as CampoPuesto[]) {
    const valor = datos[campo].trim();
    if (!valor) {
      errores[campo] = OBLIGATORIOS[campo];
    } else if (valor.length > LIMITES_PUESTO[campo]) {
      errores[campo] = `${NOMBRES_CAMPO[campo]} no puede superar los ${LIMITES_PUESTO[campo]} caracteres.`;
    }
  }

  return errores;
}

/**
 * Convierte la ponderación escrita (acepta signo opcional, coma o punto decimal) en número.
 * Devuelve null si no es un número con hasta 2 decimales.
 */
export function parsearPonderacion(texto: string): number | null {
  const limpio = texto.trim().replace(",", ".");
  if (!/^-?\d+(\.\d{1,2})?$/.test(limpio)) {
    return null;
  }
  return Number(limpio);
}

/** Formatea una ponderación numérica en español (hasta 2 decimales). */
export function formatearPonderacion(valor: number): string {
  return valor.toLocaleString("es-AR", { maximumFractionDigits: 2 });
}

/**
 * Valida la competencia que se quiere [AGREGAR] a la grilla: seleccionada, no repetida y con
 * una ponderación numérica entre 0 y 10.
 */
export function validarCompetenciaNueva(
  competenciaId: string,
  ponderacion: string,
  agregadas: CompetenciaAgregada[],
): ErroresCompetenciaNueva {
  const errores: ErroresCompetenciaNueva = {};

  if (!competenciaId) {
    errores.competencia = "Seleccioná una competencia.";
  } else if (agregadas.some((c) => String(c.competenciaId) === competenciaId)) {
    errores.competencia = "Competencia repetida: ya figura en la grilla.";
  }

  if (!ponderacion.trim()) {
    errores.ponderacion = "La ponderación es obligatoria.";
  } else {
    const valor = parsearPonderacion(ponderacion);
    if (valor === null) {
      errores.ponderacion = "Ingresá un número de hasta 2 decimales.";
    } else if (valor < LIMITES_PUESTO.ponderacionMinima || valor > LIMITES_PUESTO.ponderacionMaxima) {
      errores.ponderacion = "Ponderación fuera de rango: debe estar entre 0 y 10.";
    }
  }

  return errores;
}

/** Valida que el puesto tenga al menos una competencia antes de [ACEPTAR]. */
export function validarCompetenciasPuesto(agregadas: CompetenciaAgregada[]): string | undefined {
  return agregadas.length === 0 ? "El puesto debe tener al menos una competencia." : undefined;
}

export function sinErrores(errores: object): boolean {
  return Object.values(errores).every((valor) => !valor);
}

export type ErroresBackendPuesto = {
  campos: ErroresDatosPuesto;
  competencias?: string;
};

/**
 * Reparte el mapa `erroresValidacion` de la API (400 / 409) entre los campos del formulario
 * y la grilla de competencias. Devuelve null si no hay nada que mostrar en línea.
 */
export function mapearErroresBackendPuesto(
  erroresValidacion: Record<string, string> | undefined,
  agregadas: CompetenciaAgregada[],
): ErroresBackendPuesto | null {
  if (!erroresValidacion) return null;

  const resultado: ErroresBackendPuesto = { campos: {} };
  const mensajesCompetencias: string[] = [];

  for (const [campo, mensaje] of Object.entries(erroresValidacion)) {
    if (!mensaje) continue;

    if (campo in OBLIGATORIOS) {
      resultado.campos[campo as CampoPuesto] = mensaje;
      continue;
    }

    const fila = /^competencias\[(\d+)\]/.exec(campo);
    if (fila) {
      const nombre = agregadas[Number(fila[1])]?.nombre;
      mensajesCompetencias.push(nombre ? `${nombre}: ${mensaje}` : mensaje);
    } else if (campo === "competencias") {
      mensajesCompetencias.push(mensaje);
    }
  }

  if (mensajesCompetencias.length > 0) {
    resultado.competencias = mensajesCompetencias.join(" ");
  }

  return sinErrores(resultado.campos) && !resultado.competencias ? null : resultado;
}
