import { useId } from "react";
import type { SVGProps } from "react";

/**
 * Estrella de cuatro puntas con degradé, la convención visual de "generado con IA". Se usa en los
 * botones que piden un borrador al modelo de lenguaje.
 */
export function IconoIa(props: SVGProps<SVGSVGElement>) {
  const degrade = useId();
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true" {...props}>
      <defs>
        <linearGradient id={degrade} x1="3" y1="3" x2="21" y2="21" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#4f8cff" />
          <stop offset="0.55" stopColor="#9b72f2" />
          <stop offset="1" stopColor="#d96fa8" />
        </linearGradient>
      </defs>
      <path
        fill={`url(#${degrade})`}
        d="M12 2c.6 5.3 4.7 9.4 10 10-5.3.6-9.4 4.7-10 10-.6-5.3-4.7-9.4-10-10 5.3-.6 9.4-4.7 10-10Z"
      />
    </svg>
  );
}
