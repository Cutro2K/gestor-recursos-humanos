import Link from "next/link";
import { EditarPreguntaForm } from "@/components/preguntas/editar-pregunta-form";

export default async function EditarPreguntaPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  const preguntaId = Number(id);

  return (
    <div className="mx-auto w-full max-w-5xl space-y-6 px-4 py-6 sm:px-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="space-y-1">
          <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Catálogos
          </p>
          <h1 className="text-3xl font-semibold tracking-tight text-slate-900">
            Modificar pregunta
          </h1>
          <p className="text-sm text-slate-500">
            Actualizá el enunciado, la opción de respuesta y las ponderaciones de la pregunta.
          </p>
        </div>

        <Link
          href="/preguntas"
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50"
        >
          ← Volver a preguntas
        </Link>
      </div>

      {Number.isNaN(preguntaId) || preguntaId <= 0 ? (
        <div className="rounded-2xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
          El identificador de pregunta no es válido.
        </div>
      ) : (
        <EditarPreguntaForm preguntaId={preguntaId} />
      )}
    </div>
  );
}