"use client";

import { Icon } from "./icon";
import { paginasVisibles } from "./paginas-visibles";

type PaginacionProps = {
  /** Página actual, desde 0. */
  pagina: number;
  /** Cuántas páginas hay después de la actual (alcanza con saber hasta 3). */
  paginasSiguientes: number;
  onCambiar: (pagina: number) => void;
  disabled?: boolean;
};

const BOTON =
  "inline-flex h-8 min-w-8 items-center justify-center rounded-md px-2 text-sm transition-colors " +
  "hover:bg-[var(--ui-border)] disabled:pointer-events-none disabled:opacity-40";

/**
 * Paginación numerada: chevrons a los costados y siempre min(páginas, 4) números, así el
 * selector no cambia de tamaño al usarlo. La actual se muestra con el color de texto y las
 * demás atenuadas. Si hay una sola página no se muestra nada.
 */
export function Paginacion({ pagina, paginasSiguientes, onCambiar, disabled = false }: PaginacionProps) {
  if (pagina === 0 && paginasSiguientes === 0) return null;

  return (
    <nav aria-label="Paginación" className="flex items-center gap-1">
      <button
        type="button"
        className={BOTON}
        aria-label="Página anterior"
        disabled={disabled || pagina === 0}
        onClick={() => onCambiar(pagina - 1)}
      >
        <Icon name="chevron" width={18} height={18} className="rotate-180" />
      </button>
      {paginasVisibles(pagina, paginasSiguientes).map((numero) => {
        const actual = numero === pagina;
        return (
          <button
            key={numero}
            type="button"
            className={`${BOTON} ${actual ? "font-semibold text-[var(--ui-text)]" : "text-[var(--ui-muted)]"}`}
            aria-current={actual ? "page" : undefined}
            aria-label={`Página ${numero + 1}`}
            disabled={disabled}
            onClick={() => {
              if (!actual) onCambiar(numero);
            }}
          >
            {numero + 1}
          </button>
        );
      })}
      <button
        type="button"
        className={BOTON}
        aria-label="Página siguiente"
        disabled={disabled || paginasSiguientes === 0}
        onClick={() => onCambiar(pagina + 1)}
      >
        <Icon name="chevron" width={18} height={18} />
      </button>
    </nav>
  );
}
