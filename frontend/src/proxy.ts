import { NextResponse } from "next/server";
import type { NextRequest } from "next/server";
import { SESSION_COOKIE } from "@/components/auth/session-cookie";
import { ROL_CANDIDATO, esSeccionDeCandidato, inicioDe } from "@/config/sections";

/** Rol guardado en la cookie de sesión del frontend; undefined si no se puede leer. */
function rolDeSesion(valor: string) {
  try {
    return (JSON.parse(decodeURIComponent(valor)) as { rol?: string }).rol;
  } catch {
    return undefined;
  }
}

/**
 * Control optimista del CU-01: corre antes de renderizar cada página.
 * Sin sesión, todo lleva a /login; con sesión, /login lleva al inicio del rol.
 * El candidato solo puede ver su cuestionario (CU 26) y el resto de los roles no lo ven.
 * Solo mira la cookie del frontend: la validación real (JWT y rol) queda en el backend.
 */
export function proxy(request: NextRequest) {
  const sesion = request.cookies.get(SESSION_COOKIE)?.value;
  const ruta = request.nextUrl.pathname;
  const irA = (destino: string) => NextResponse.redirect(new URL(destino, request.url));

  if (!sesion) return ruta === "/login" ? NextResponse.next() : irA("/login");
  const rol = rolDeSesion(sesion);
  if (ruta === "/login") return irA(inicioDe(rol));

  const deCandidato = esSeccionDeCandidato(ruta.split("/")[1]);
  return deCandidato === (rol === ROL_CANDIDATO) ? NextResponse.next() : irA(inicioDe(rol));
}

// No corre para archivos internos de Next ni para archivos públicos (imágenes, GIF, CSV…).
export const config = {
  matcher: ["/((?!_next/static|_next/image|favicon.ico|.*\\.[a-z0-9]+$).*)"],
};
