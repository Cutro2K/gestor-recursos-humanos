import Link from "next/link";
import { Button, Stack, Surface } from "react-ui-lib";
import { PageHeader } from "@/components/ui/page-header";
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
      <PageHeader
        eyebrow="Catálogos"
        title="Modificar Pregunta"
        description="Actualizá los datos, el estado, la opción de respuesta y las ponderaciones de la pregunta."
        actions={
          <>
            <Link href="/preguntas">
              <Button variant="secondary">Volver al listado</Button>
            </Link>
          </>
        }
      />

      {Number.isNaN(preguntaId) || preguntaId <= 0 ? (
        <Surface bordered className="p-6">
          <p className="text-sm text-red-700">El identificador de pregunta no es válido.</p>
        </Surface>
      ) : (
        <EditarPreguntaForm preguntaId={preguntaId} />
      )}
    </Stack>
  );
}
