"use client";

import Image from "next/image";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState, useTransition } from "react";
import type { ReactNode } from "react";
import { Button, Sidebar, Stack } from "react-ui-lib";
import { getSection, inicioDe, ROL_CANDIDATO, sectionsDe } from "@/config/sections";
import { useSession } from "@/components/auth/session-provider";
import { Icon } from "@/components/ui/icon";
import { ThemeSwitcher } from "@/components/theme/theme-switcher";
import { CargandoSeccion } from "./cargando-seccion";
import { UserProfile } from "./user-profile";
import styles from "./app-shell.module.css";

/** Navegación según el rol de la sesión: el candidato solo ve su cuestionario. */
function navigationDe(rol: string | undefined) {
  return [
    ...(rol === ROL_CANDIDATO ? [] : [{ id: "inicio", label: "Inicio", href: "/", icon: <Icon name="home" /> }]),
    ...sectionsDe(rol).map((section) => ({
      id: section.id,
      label: section.title,
      href: `/${section.id}`,
      icon: <Icon name={section.icon} />,
    })),
  ];
}

export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const { session } = useSession();
  const navigation = navigationDe(session?.rol);
  const inicio = inicioDe(session?.rol);
  const router = useRouter();
  const [menuOpen, setMenuOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(false);
  // La barra navega con router.push, que no precarga la ruta: hasta que responde el servidor
  // (y en desarrollo, hasta que compila la ruta) la URL no cambia. Mientras la transición está
  // pendiente se marca la sección elegida y se muestra el indicador de carga.
  const [navegando, iniciarNavegacion] = useTransition();
  const [destino, setDestino] = useState<string | null>(null);
  const rutaVisible = navegando && destino ? destino : pathname;
  const section = getSection(rutaVisible.split("/")[1]);
  const title =
    rutaVisible === "/"
      ? "Inicio"
      : (section?.title ?? (rutaVisible === "/ui" ? "Componentes" : "Página"));

  return (
    <div
      data-app-shell
      className={`${styles.shell} bg-[var(--ui-bg)] text-[var(--ui-text)]`}
      onKeyDown={(event) => {
        if (event.key === "Escape" && menuOpen) {
          setMenuOpen(false);
          document.getElementById("navigation-toggle")?.focus();
        }
      }}
    >
      <a
        className="sr-only focus:not-sr-only focus:fixed focus:top-4 focus:left-4 focus:z-50 focus:bg-[var(--ui-surface)] focus:p-4"
        href="#contenido"
      >
        Saltar al contenido
      </a>
      <header className={`${styles.header} border-b border-[var(--ui-border)] pb-4`}>
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex min-w-0 items-center gap-2">
            <Button
              id="navigation-toggle"
              variant="secondary"
              size="sm"
              className="lg:hidden"
              aria-label={menuOpen ? "Cerrar navegación" : "Abrir navegación"}
              aria-expanded={menuOpen}
              aria-controls="primary-navigation"
              onClick={() => setMenuOpen(!menuOpen)}
            >
              <Icon name={menuOpen ? "close" : "menu"} />
            </Button>
            <nav aria-label="Ubicación actual" className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <Link href={inicio} className="text-sm text-[var(--ui-muted)]">
                  Espacio de trabajo
                </Link>
                <Icon name="chevron" className="shrink-0" />
                <span aria-current="page" className="text-sm font-semibold">
                  {title}
                </span>
              </div>
            </nav>
          </div>
          <Stack direction="row" align="center" gap="sm" className="ml-auto">
            <ThemeSwitcher />
            <UserProfile />
          </Stack>
        </div>
      </header>
      <div
        id="primary-navigation"
        className={`${styles.navigation} ${menuOpen ? styles.navigationOpen : ""}`}
      >
        <Sidebar
          items={navigation}
          activeId={rutaVisible === "/" ? "inicio" : section?.id}
          collapsed={collapsed}
          onCollapsedChange={setCollapsed}
          style={{ height: "100%" }}
          aria-label="Secciones principales"
          header={
            <Link href={inicio} onClick={() => setMenuOpen(false)}>
              <div className="flex items-center gap-2">
                <Image
                  src="/brand/gestor-rrhh.svg"
                  alt=""
                  width={32}
                  height={32}
                  className="shrink-0"
                />
                <div>
                  <strong className="block text-sm">GESTOR DE RRHH</strong>
                </div>
              </div>
            </Link>
          }
          footer={
            <p className="text-xs text-[var(--ui-muted)]">Personas, potencial y oportunidades.</p>
          }
          onItemSelect={(item, event) => {
            if (
              !item.href ||
              event.metaKey ||
              event.ctrlKey ||
              event.shiftKey ||
              event.altKey ||
              event.button !== 0
            )
              return;
            event.preventDefault();
            setMenuOpen(false);
            if (item.href === pathname) return;
            const href = item.href;
            setDestino(href);
            iniciarNavegacion(() => router.push(href));
          }}
        />
      </div>
      <main id="contenido" tabIndex={-1} className={styles.content}>
        {navegando ? <CargandoSeccion /> : children}
      </main>
      <footer
        className={`${styles.footer} border-t border-[var(--ui-border)] py-4 text-xs text-[var(--ui-muted)]`}
      >
        <div className="flex flex-wrap justify-between gap-2">
          <span>Gestor de RRHH</span>
        </div>
      </footer>
    </div>
  );
}
