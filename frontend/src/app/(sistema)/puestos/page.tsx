import type { Metadata } from "next";
import { PuestosPanel } from "@/components/puestos/puestos-panel";
import { getSection } from "@/config/sections";

export const metadata: Metadata = {
  title: `${getSection("puestos")!.title} | Capit@l Humano`,
};

export default function Page() {
  return <PuestosPanel />;
}
