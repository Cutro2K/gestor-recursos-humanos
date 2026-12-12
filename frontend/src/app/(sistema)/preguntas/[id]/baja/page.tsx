import Link from "next/link";
import { Button, Stack, Surface } from "react-ui-lib";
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
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Dar de baja pregunta</h1>
          <p className="text-sm opacity-75">
            Revisá los datos de la pregunta antes de confirmar la baja.
          </p>
        </div>
        <Link href="/preguntas">
          <Button variant="secondary">Volver al listado</Button>
        </Link>
      </div>

      {idValido ? (
        <BajaPreguntaForm preguntaId={preguntaId} />
      ) : (
        <Surface className="p-6">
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
