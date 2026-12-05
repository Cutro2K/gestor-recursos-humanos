import type { Metadata } from "next";
import { AltaPuestoForm } from "@/components/puestos/alta-puesto-form";

export const metadata: Metadata = {
  title: "Nuevo puesto | Capit@l Humano",
};

export default function Page() {
  return <AltaPuestoForm />;
}
