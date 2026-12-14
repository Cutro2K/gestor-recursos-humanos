/** Cantidad fija de números que muestra la paginación (o menos, si hay menos páginas). */
export const PAGINAS_VISIBLES = 4;

/** Páginas que se prefieren antes de la actual; el resto se muestra después. */
const PAGINAS_ANTES = 1;

/**
 * Números de página (desde 0) que muestra la paginación: siempre
 * min(páginas totales, {@link PAGINAS_VISIBLES}) páginas consecutivas que incluyen la actual,
 * para que el selector no cambie de tamaño mientras se usa. Se muestra una página antes de la
 * actual y el resto después; cerca del final se corren hacia atrás.
 *
 * @param actual página actual, desde 0
 * @param paginasSiguientes cuántas páginas hay después de la actual (alcanza con saber hasta
 *   PAGINAS_VISIBLES - 1; un valor mayor se recorta)
 */
export function paginasVisibles(actual: number, paginasSiguientes: number): number[] {
  const siguientes = Math.min(Math.max(0, paginasSiguientes), PAGINAS_VISIBLES - 1);
  const despuesPreferidas = PAGINAS_VISIBLES - 1 - PAGINAS_ANTES;
  const antes = Math.min(actual, PAGINAS_ANTES + Math.max(0, despuesPreferidas - siguientes));
  const despues = Math.min(siguientes, PAGINAS_VISIBLES - 1 - antes);

  const paginas: number[] = [];
  for (let pagina = actual - antes; pagina <= actual + despues; pagina++) {
    paginas.push(pagina);
  }
  return paginas;
}

/**
 * Cuántas páginas hay después de la actual (hasta PAGINAS_VISIBLES - 1), a partir de la
 * cantidad de filas que devolvió una consulta que pidió {@link filasAConsultar} filas desde el
 * inicio de la actual.
 */
export function contarPaginasSiguientes(filasRecibidas: number, tamanoPagina: number): number {
  if (filasRecibidas <= tamanoPagina) return 0;
  return Math.min(PAGINAS_VISIBLES - 1, Math.ceil((filasRecibidas - tamanoPagina) / tamanoPagina));
}

/** Filas a pedir para saber si existen las PAGINAS_VISIBLES - 1 páginas siguientes. */
export function filasAConsultar(tamanoPagina: number): number {
  return tamanoPagina * PAGINAS_VISIBLES;
}
