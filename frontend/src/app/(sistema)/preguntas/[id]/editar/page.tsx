import { notFound } from "next/navigation";
import { EditarPreguntaForm } from "@/components/preguntas/editar-pregunta-form";

type PageProps = {
  params: Promise<{ id: string }>;
};

export default async function EditarPreguntaPage({ params }: PageProps) {
  const { id } = await params;
  const preguntaId = Number(id);

  if (!Number.isInteger(preguntaId) || preguntaId <= 0) {
    notFound();
  }

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-semibold">Modificar Pregunta</h1>
      <EditarPreguntaForm preguntaId={preguntaId} />
    </div>
  );
}