import type { Metadata } from "next";
import { CompletarCuestionario } from "@/components/cuestionarios/completar-cuestionario";
import { getSection } from "@/config/sections";

export const metadata: Metadata = {
  title: `${getSection("cuestionarios")!.title} | Capit@l Humano`,
};

export default function Page() {
  return <CompletarCuestionario />;
}
