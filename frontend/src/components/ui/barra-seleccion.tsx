"use client";

import type { ReactNode } from "react";
import { AnimatePresence, motion, useReducedMotion } from "motion/react";
import type { Variants } from "motion/react";
import { Button } from "react-ui-lib";
import styles from "./barra-seleccion.module.css";

const EASE = [0.4, 0, 0.2, 1] as const;

/**
 * La barra entra con altura 0 y crece animando height: así el Surface que la contiene se
 * agranda de a poco y no dispara su animación de layout, que escala y deforma la tabla. Al
 * abrir, primero crece el contenedor y después aparecen los botones; al cerrar, al revés.
 */
const barraVariants: Variants = {
  oculta: { height: 0, transition: { duration: 0.2, ease: EASE, when: "afterChildren" } },
  visible: {
    height: "auto",
    transition: { duration: 0.22, ease: EASE, when: "beforeChildren", staggerChildren: 0.06 },
  },
};

const accionesVariants: Variants = {
  oculta: { opacity: 0, y: 6, transition: { duration: 0.12, ease: EASE } },
  visible: { opacity: 1, y: 0, transition: { duration: 0.18, ease: EASE } },
};

/** Con "reducir movimiento" activado en el sistema, la barra aparece y desaparece sin animar. */
function sinAnimacion(variants: Variants): Variants {
  return Object.fromEntries(
    Object.entries(variants).map(([nombre, variante]) => [
      nombre,
      { ...variante, transition: { duration: 0 } },
    ])
  ) as Variants;
}

const barraVariantsReducidas = sinAnimacion(barraVariants);
const accionesVariantsReducidas = sinAnimacion(accionesVariants);

type BarraSeleccionProps = {
  /** La barra se muestra solo mientras esto es true. */
  visible: boolean;
  /** Nombre accesible de la región, p. ej. "Acciones sobre la pregunta seleccionada". */
  etiqueta: string;
  onLimpiar: () => void;
  /** Los botones de acción (modificar, eliminar…), alineados a la derecha. */
  children: ReactNode;
};

/**
 * Barra de acciones que aparece al pie de una grilla cuando hay una fila seleccionada.
 * Va como último hijo de un Surface con padding="none".
 */
export function BarraSeleccion({ visible, etiqueta, onLimpiar, children }: BarraSeleccionProps) {
  const reducirMovimiento = useReducedMotion();
  const variantesAcciones = reducirMovimiento ? accionesVariantsReducidas : accionesVariants;

  return (
    <AnimatePresence initial={false}>
      {visible && (
        <motion.div
          key="barra-seleccion"
          className={styles.clip}
          variants={reducirMovimiento ? barraVariantsReducidas : barraVariants}
          initial="oculta"
          animate="visible"
          exit="oculta"
        >
          <div className={styles.barra} role="region" aria-label={etiqueta}>
            <motion.div variants={variantesAcciones}>
              <Button type="button" variant="secondary" size="sm" onClick={onLimpiar}>
                Limpiar selección
              </Button>
            </motion.div>

            <motion.div className={styles.acciones} variants={variantesAcciones}>
              {children}
            </motion.div>
          </div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
