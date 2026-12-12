import Link from "next/link";
import { Button, Stack, Surface } from "react-ui-lib";
import { PageHeader } from "@/components/ui/page-header";
import { BajaPreguntaForm } from "@/components/preguntas/baja-pregunta-form";

/** CU 23: pantalla de baja de pregunta con el formulario del CU 21 en solo lectura. */
export default async function BajaPreguntaPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  const preguntaId = Number(id);
  const idValido = Number.isInteger(preguntaId) && preguntaId > 0;

  return (
    <Stack gap="lg">
      <PageHeader
        eyebrow="Catálogos"
        title="Dar de baja pregunta"
        description="Revisá los datos de la pregunta antes de confirmar la baja."
        actions={
          <>
            <Link href="/preguntas">
              <Button variant="secondary">Volver al listado</Button>
            </Link>
          </>
        }
      />

      {idValido ? (
        <BajaPreguntaForm preguntaId={preguntaId} />
      ) : (
        <Surface bordered className="p-6">
          <Stack gap="md">
            <p className="text-sm text-red-600">El identificador de pregunta no es válido.</p>
            <div>
              <Link href="/preguntas">
                <Button variant="secondary">Volver al listado</Button>
              </Link>
            </div>
          </Stack>
        </Surface>
      )}
    </Stack>
  );
}
