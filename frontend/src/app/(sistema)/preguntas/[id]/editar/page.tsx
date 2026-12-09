import Link from "next/link";
import { Button, Stack, Surface } from "react-ui-lib";
import { EditarPreguntaForm } from "@/components/preguntas/editar-pregunta-form";

export default async function EditarPreguntaPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  const preguntaId = Number(id);

  return (
    <Stack gap="lg">
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Modificar Pregunta</h1>
          <p className="text-sm opacity-75">
            Actualizá los datos, el estado, la opción de respuesta y las ponderaciones de la
            pregunta.
          </p>
        </div>
        <Link href="/preguntas">
          <Button variant="secondary">Volver al listado</Button>
        </Link>
      </div>

      {Number.isNaN(preguntaId) || preguntaId <= 0 ? (
        <Surface className="p-6">
          <p className="text-sm text-red-700">El identificador de pregunta no es válido.</p>
        </Surface>
      ) : (
        <EditarPreguntaForm preguntaId={preguntaId} />
      )}
    </Stack>
  );
}
