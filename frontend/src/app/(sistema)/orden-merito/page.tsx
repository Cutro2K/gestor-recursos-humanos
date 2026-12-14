import type { Metadata } from "next";
import { OrdenMeritoPanel } from "@/components/orden-merito/orden-merito-panel";
import { getSection } from "@/config/sections";

export const metadata: Metadata = {
  title: `${getSection("orden-merito")!.title} | Capit@l Humano`,
};

export default function Page() {
  return <OrdenMeritoPanel />;
}
