import { useState } from "react";
import { Button, Stack, Surface, Tabs } from "react-ui-lib";
import { Tabla, TablaVacia } from "@/components/ui/tabla/tabla";
import type { ColumnaTabla } from "@/components/ui/tabla/tabla";
import { COLUMNAS_CSV } from "@/service/candidatos";
import type {
  AccionImportacion, ErrorFila, FilaPrevisualizacion, Previsualizacion, ResumenErrores,
} from "@/service/candidatos";
import styles from "./candidatos.module.css";
import layout from "./importacion-layout.module.css";

const TAMANO_PAGINA = 25;

const ACCIONES: { accion: AccionImportacion; etiqueta: string }[] = [
  { accion: "CREAR", etiqueta: "Alta" },
  { accion: "ACTUALIZAR", etiqueta: "Actualización" },
  { accion: "ELIMINAR", etiqueta: "Baja" },
  { accion: "RECHAZAR", etiqueta: "Rechazada" },
];

/** Tabla no admite atributos data-* en la fila: el color de cada acción va por clase. */
const CLASE_FILA_ACCION: Record<AccionImportacion, string> = {
  CREAR: styles.filaCrear,
  ACTUALIZAR: styles.filaActualizar,
  ELIMINAR: styles.filaEliminar,
  RECHAZAR: styles.filaRechazar,
};

const COLUMNAS_PREVIEW: ColumnaTabla<FilaPrevisualizacion>[] = [
  { id: "fila", encabezado: "Fila", tipo: "numero", celda: (fila) => fila.fila },
  {
    id: "accion",
    encabezado: "Acción",
    tipo: "estado",
    celda: (fila) => (
      <span className={styles.badge} data-action={fila.accion}>
        {ACCIONES.find(({ accion }) => accion === fila.accion)?.etiqueta}
      </span>
    ),
  },
  {
    id: "candidato",
    encabezado: "Candidato",
    tipo: "principal",
    celda: (fila) => (
      <>
        <span className="block">
          {[fila.valores.Apellido, fila.valores.Nombre].filter(Boolean).join(", ") || "Sin nombre"}
        </span>
        <span className={`${styles.muted} font-normal`}>N.º {fila.valores["Nro candidato"] || "—"}</span>
      </>
    ),
  },
  {
    id: "documento",
    encabezado: "Documento",
    tipo: "codigo",
    celda: (fila) => `${fila.valores["Tipo documento"]} ${fila.valores["Nro documento"] || "—"}`,
  },
  { id: "email", encabezado: "Email", className: styles.email, celda: (fila) => fila.valores.Email || "—" },
  {
    id: "detalle",
    encabezado: "Detalle",
    celda: (fila) => (
      <details className={styles.details}>
        <summary>
          {fila.errores.length
            ? `${fila.errores.length} ${fila.errores.length === 1 ? "problema" : "problemas"}`
            : "Ver datos"}
        </summary>
        {fila.errores.length > 0 && (
          <ul aria-label={`Errores en fila ${fila.fila}`}>
            {fila.errores.map((error, index) => (
              <li key={index}><strong>{error.campo}:</strong> {error.mensaje}</li>
            ))}
          </ul>
        )}
        <dl>
          {COLUMNAS_CSV.map((columna) => (
            <div key={columna}>
              <dt>{columna}</dt>
              <dd>{fila.valores[columna] || "Sin valor"}</dd>
            </div>
          ))}
        </dl>
      </details>
    ),
  },
];

type ErrorNumerado = ErrorFila & { indice: number };

const COLUMNAS_ERRORES: ColumnaTabla<ErrorNumerado>[] = [
  { id: "fila", encabezado: "Fila", tipo: "numero", celda: (error) => error.fila },
  { id: "campo", encabezado: "Campo", celda: (error) => error.campo },
  { id: "problema", encabezado: "Problema", tipo: "largo", celda: (error) => error.mensaje },
];

export function ResumenOperaciones({
  crear, actualizar, eliminar, rechazar,
}: { crear: number; actualizar: number; eliminar: number; rechazar: number }) {
  const cantidades = [crear, actualizar, eliminar, rechazar];
  const etiquetas = ["Altas", "Actualizaciones", "Bajas", "Rechazadas"];

  return (
    <div className={styles.summary} role="group" aria-label="Resumen de operaciones">
      {ACCIONES.map(({ accion }, index) => (
        <Surface key={accion} bordered padding="sm" className={styles.summaryCard} data-action={accion}>
          <span className={styles.summaryNumber}>{cantidades[index]}</span>
          <span className={styles.muted}>{etiquetas[index]}</span>
        </Surface>
      ))}
    </div>
  );
}

export function ResumenProblemas({ resumen }: { resumen: ResumenErrores }) {
  if (!resumen.filasConErrores) return null;

  return (
    <section className={styles.errorSummary} aria-label="Resumen de errores por campo">
      <p className="text-sm font-semibold">
        {resumen.filasConErrores} {resumen.filasConErrores === 1 ? "fila con problemas" : "filas con problemas"}
      </p>
      <ul className={styles.errorFields}>
        {Object.entries(resumen.filasPorCampo).map(([campo, cantidad]) => (
          <li key={campo}><strong>{campo}:</strong> {cantidad}</li>
        ))}
      </ul>
      <p className={`${styles.muted} mt-2`}>Una fila puede tener problemas en varios campos.</p>
    </section>
  );
}

export function PreviewImportacion({ preview }: { preview: Previsualizacion }) {
  const cantidades = [preview.aCrear, preview.aActualizar, preview.aEliminar, preview.rechazadas];
  const etiquetas = ["Altas", "Actualizaciones", "Bajas", "Rechazadas"];

  return (
    <div className={layout.preview}>
      <Stack gap="lg">
        <ResumenOperaciones
          crear={preview.aCrear}
          actualizar={preview.aActualizar}
          eliminar={preview.aEliminar}
          rechazar={preview.rechazadas}
        />
        <ResumenProblemas resumen={preview.resumenErrores} />
      </Stack>
      <Tabs
        aria-label="Filtrar filas por acción"
        className={layout.previewTabs}
        listClassName={`${styles.tabsList} ${layout.tabsList}`}
        contentClassName={layout.previewPanel}
        tabs={[
          {
            value: "todas",
            label: `Todas (${preview.filas.length})`,
            content: <TablaPreview filas={preview.filas} />,
          },
          ...ACCIONES.map(({ accion }, index) => ({
            value: accion,
            label: `${etiquetas[index]} (${cantidades[index]})`,
            content: <TablaPreview filas={preview.filas.filter((fila) => fila.accion === accion)} />,
          })),
        ]}
      />
    </div>
  );
}

function TablaPreview({ filas }: { filas: FilaPrevisualizacion[] }) {
  const [pagina, setPagina] = useState(0);
  const visibles = filas.slice(pagina * TAMANO_PAGINA, (pagina + 1) * TAMANO_PAGINA);

  return (
    <div className={layout.previewRows}>
      {!filas.length ? (
        <div className={layout.previewEmpty} role="status">
          <TablaVacia compacta titulo="No hay filas en esta categoría." />
        </div>
      ) : (
        <Tabla
          className={layout.previewTableScroll}
          etiqueta="Previsualización de candidatos"
          descripcion="Filas del archivo y acciones previstas. Abrí el detalle para ver los 11 campos."
          filas={visibles}
          claveFila={(fila) => fila.fila}
          claseFila={(fila) => `${styles.previewRow} ${CLASE_FILA_ACCION[fila.accion]}`}
          columnas={COLUMNAS_PREVIEW}
        />
      )}
      <Paginacion pagina={pagina} total={filas.length} onChange={setPagina} unidad="filas" />
    </div>
  );
}

export function ReporteErrores({ errores }: { errores: ErrorFila[] }) {
  const [pagina, setPagina] = useState(0);

  if (!errores.length) return null;

  return (
    <Stack gap="md">
      <h3 className="text-sm font-semibold">Errores por fila</h3>
      <Tabla
        etiqueta="Reporte de filas rechazadas"
        descripcion="Motivos por los que se rechazaron filas durante la importación."
        filas={errores
          .slice(pagina * TAMANO_PAGINA, (pagina + 1) * TAMANO_PAGINA)
          .map((error, index) => ({ ...error, indice: pagina * TAMANO_PAGINA + index }))}
        claveFila={(error) => error.indice}
        columnas={COLUMNAS_ERRORES}
      />
      <Paginacion pagina={pagina} total={errores.length} onChange={setPagina} unidad="errores" />
    </Stack>
  );
}

function Paginacion({
  pagina, total, onChange, unidad,
}: { pagina: number; total: number; onChange: (pagina: number) => void; unidad: string }) {
  return (
    <Stack direction="row" align="center" justify="between" gap="md" wrap className={layout.pagination}>
      <p className={styles.muted} aria-live="polite">
        {total ? `${pagina * TAMANO_PAGINA + 1}–${Math.min((pagina + 1) * TAMANO_PAGINA, total)} de ${total}` : "0"} {unidad}
      </p>
      {total > TAMANO_PAGINA && (
        <Stack direction="row" gap="sm">
          <Button size="sm" variant="secondary" disabled={pagina === 0} onClick={() => onChange(pagina - 1)}>
            Anterior
          </Button>
          <Button
            size="sm" variant="secondary"
            disabled={(pagina + 1) * TAMANO_PAGINA >= total}
            onClick={() => onChange(pagina + 1)}
          >
            Siguiente
          </Button>
        </Stack>
      )}
    </Stack>
  );
}
