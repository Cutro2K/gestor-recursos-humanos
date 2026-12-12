"use client";

import { Fragment } from "react";
import type { Key, ReactNode } from "react";
import { RadioButton, Spinner } from "react-ui-lib";
import { Icon } from "../icon";
import type { IconName } from "../icon";
import styles from "./tabla.module.css";

/**
 * Tipo de dato de una columna; define ancho mínimo, peso y alineación:
 * - `texto`: valor corto (por defecto).
 * - `principal`: nombre que identifica la fila, en negrita.
 * - `codigo`: código o identificador, sin cortar y con números tabulares.
 * - `numero`: cantidad, puntaje o porcentaje, con números tabulares.
 * - `fecha`: fecha u hora, sin cortar.
 * - `largo`: descripción o enunciado; corta en varias líneas con ancho acotado.
 * - `estado`: insignia o estado corto, sin cortar.
 * - `control`: campo editable dentro de la celda (por ejemplo, una ponderación).
 * - `accion`: botones de la fila; ocupa lo mínimo y se alinea a la derecha.
 * - `seleccion`: casilla de verificación propia (selección múltiple); columna angosta.
 */
export type TipoColumna =
  | "texto"
  | "principal"
  | "codigo"
  | "numero"
  | "fecha"
  | "largo"
  | "estado"
  | "control"
  | "accion"
  | "seleccion";

export type ColumnaTabla<T> = {
  id: string;
  encabezado: ReactNode;
  celda: (fila: T, indice: number) => ReactNode;
  tipo?: TipoColumna;
  alinear?: "inicio" | "centro" | "fin";
  /** El encabezado solo lo leen los lectores de pantalla (por ejemplo, una columna de acciones). */
  encabezadoOculto?: boolean;
  className?: string;
};

/** Selección de una fila con radio button; un segundo clic sobre la seleccionada la quita. */
export type SeleccionTabla<T> = {
  seleccionada: Key | null;
  onSeleccionar: (clave: Key | null) => void;
  /** Texto para lectores de pantalla, por ejemplo "Seleccionar WBS y Alcance". */
  etiqueta: (fila: T) => string;
  /** Si es false, un clic sobre la fila seleccionada no la deselecciona. Por defecto, true. */
  permitirDeseleccionar?: boolean;
  /** Encabezado visible de la columna de selección (por ejemplo "Sel"). Por defecto, solo para lectores. */
  encabezado?: ReactNode;
};

type TablaProps<T> = {
  filas: readonly T[];
  columnas: readonly ColumnaTabla<T>[];
  claveFila: (fila: T) => Key;
  /** Nombre accesible de la región que se desplaza (por ejemplo, "Listado de factores"). */
  etiqueta: string;
  /** Descripción para lectores de pantalla (caption). */
  descripcion?: string;
  seleccion?: SeleccionTabla<T>;
  /** Resalta filas elegidas por otros medios (por ejemplo, casillas de verificación propias). */
  filaResaltada?: (fila: T) => boolean;
  claseFila?: (fila: T) => string | undefined;
  /** Contenido de una fila extra debajo de la fila, a todo el ancho (por ejemplo, un detalle). */
  detalle?: (fila: T) => ReactNode | null;
  /** Atenúa la tabla mientras llega otra página o búsqueda, sin desmontarla. */
  cargando?: boolean;
  /** Alto máximo en px: la tabla se desplaza verticalmente con el encabezado fijo. */
  alturaMaxima?: number;
  className?: string;
};

const CLASE_TIPO: Record<TipoColumna, string | undefined> = {
  texto: undefined,
  principal: styles.principal,
  codigo: styles.codigo,
  numero: styles.numero,
  fecha: styles.fecha,
  largo: styles.largo,
  estado: styles.estado,
  control: styles.control,
  accion: styles.accion,
  seleccion: styles.celdaSeleccion,
};

const CLASE_ALINEACION = {
  inicio: undefined,
  centro: styles.centro,
  fin: styles.fin,
} as const;

function claseColumna<T>(columna: ColumnaTabla<T>) {
  const tipo = columna.tipo ?? "texto";
  const alinear = columna.alinear ?? (tipo === "accion" ? "fin" : "inicio");
  return [CLASE_TIPO[tipo], CLASE_ALINEACION[alinear], columna.className].filter(Boolean).join(" ");
}

/**
 * Listado tabular común de la aplicación: borde redondeado, encabezado atenuado, filas con hover
 * y, opcionalmente, selección de una fila con radio button (como en las pantallas de gestión).
 * Los estados sin datos se muestran con {@link TablaCargando} y {@link TablaVacia}.
 */
export function Tabla<T>({
  filas,
  columnas,
  claveFila,
  etiqueta,
  descripcion,
  seleccion,
  filaResaltada,
  claseFila,
  detalle,
  cargando = false,
  alturaMaxima,
  className,
}: TablaProps<T>) {
  const totalColumnas = columnas.length + (seleccion ? 1 : 0);

  const alternar = (clave: Key) => {
    if (!seleccion) return;
    if (seleccion.seleccionada === clave) {
      if (seleccion.permitirDeseleccionar !== false) seleccion.onSeleccionar(null);
    } else {
      seleccion.onSeleccionar(clave);
    }
  };

  return (
    <div
      className={[styles.scroll, className].filter(Boolean).join(" ")}
      tabIndex={0}
      role="region"
      aria-label={etiqueta}
      aria-busy={cargando}
      data-cargando={cargando}
      data-encabezado-fijo={alturaMaxima !== undefined || undefined}
      style={alturaMaxima !== undefined ? { maxHeight: alturaMaxima } : undefined}
    >
      <table className={styles.tabla}>
        {descripcion && <caption className="sr-only">{descripcion}</caption>}
        <thead>
          <tr>
            {seleccion && (
              <th scope="col" className={styles.celdaSeleccion}>
                {seleccion.encabezado ?? <span className="sr-only">Seleccionar</span>}
              </th>
            )}
            {columnas.map((columna) => (
              <th key={columna.id} scope="col" className={claseColumna(columna)}>
                {columna.encabezadoOculto ? <span className="sr-only">{columna.encabezado}</span> : columna.encabezado}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {filas.map((fila, indice) => {
            const clave = claveFila(fila);
            const seleccionada = seleccion ? seleccion.seleccionada === clave : false;
            const resaltada = seleccionada || (filaResaltada?.(fila) ?? false);
            const contenidoDetalle = detalle?.(fila) ?? null;
            const clases = [
              seleccion ? styles.seleccionable : undefined,
              resaltada ? styles.seleccionada : undefined,
              claseFila?.(fila),
            ]
              .filter(Boolean)
              .join(" ");

            return (
              <Fragment key={clave}>
                <tr
                  className={clases || undefined}
                  data-seleccionada={resaltada || undefined}
                  onClick={seleccion ? () => alternar(clave) : undefined}
                >
                  {seleccion && (
                    <td className={styles.celdaSeleccion} onClick={(event) => event.stopPropagation()}>
                      <RadioButton
                        label={<span className="sr-only">{seleccion.etiqueta(fila)}</span>}
                        value={String(clave)}
                        checked={seleccionada}
                        onCheckedChange={() => {
                          if (!seleccionada) alternar(clave);
                        }}
                        onClick={() => {
                          if (seleccionada) alternar(clave);
                        }}
                        size="sm"
                      />
                    </td>
                  )}
                  {columnas.map((columna) => (
                    <td key={columna.id} className={claseColumna(columna) || undefined}>
                      {columna.celda(fila, indice)}
                    </td>
                  ))}
                </tr>
                {contenidoDetalle !== null && (
                  <tr className={styles.filaDetalle}>
                    <td colSpan={totalColumnas}>{contenidoDetalle}</td>
                  </tr>
                )}
              </Fragment>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

/** Estado de carga inicial de un listado (todavía no hay filas para mostrar atenuadas). */
export function TablaCargando({ texto }: { texto: string }) {
  return (
    <div className={styles.cargandoFilas} role="status">
      <Spinner size="sm" aria-hidden="true" />
      <span>{texto}</span>
    </div>
  );
}

/**
 * Listado sin resultados: ícono, título y una indicación de qué hacer. `compacta` muestra solo
 * el texto, para grillas chicas dentro de formularios o modales.
 */
export function TablaVacia({
  icono = "list",
  titulo,
  descripcion,
  compacta = false,
  children,
}: {
  icono?: IconName;
  titulo: ReactNode;
  descripcion?: ReactNode;
  compacta?: boolean;
  children?: ReactNode;
}) {
  if (compacta) {
    return (
      <div className={styles.vaciaCompacta}>
        <p>{titulo}</p>
        {descripcion && <p>{descripcion}</p>}
        {children}
      </div>
    );
  }
  return (
    <div className={styles.vacia}>
      <span className={styles.iconoVacia}>
        <Icon name={icono} width="26" height="26" />
      </span>
      <h3 className="text-lg font-semibold">{titulo}</h3>
      {descripcion && <p className={styles.textoVacia}>{descripcion}</p>}
      {children}
    </div>
  );
}
