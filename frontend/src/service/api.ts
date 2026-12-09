export const API_BASE_URL = (
  process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api"
).replace(/\/+$/, "");

export class ApiError extends Error {
  readonly status: number;
  readonly details: unknown;

  constructor(message: string, status: number, details?: unknown) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.details = details;
  }
}

export type ApiRequestOptions = RequestInit & { json?: unknown };

/** Evento que se emite cuando la sesión venció y no se pudo refrescar (CU 01). */
export const SESION_VENCIDA = "gestor-rrhh-sesion-vencida";

let refresco: Promise<boolean> | null = null;

/** Canjea el refresh token por tokens nuevos; las peticiones simultáneas comparten el intento. */
function refrescarSesion(): Promise<boolean> {
  refresco ??= fetch(`${API_BASE_URL}/auth/refresco`, { method: "POST", credentials: "include" })
    .then((respuesta) => respuesta.ok)
    .catch(() => false)
    .finally(() => {
      refresco = null;
    });
  return refresco;
}

/** Relative paths are appended to the API base; JSON and FormData are both supported. */
export async function apiRequest<T = unknown>(
  path: string,
  options: ApiRequestOptions = {},
): Promise<T | undefined> {
  const { json, ...request } = options;
  if (json !== undefined && request.body != null) {
    throw new TypeError("Usá json o body, pero no ambos en la misma petición.");
  }
  const headers = new Headers(request.headers);
  if (!headers.has("Accept")) headers.set("Accept", "application/json");
  if (json !== undefined) headers.set("Content-Type", "application/json");

  const ruta = path.replace(/^\/+/, "");
  // La API vive en otro origen (puerto 8080): sin "include" el navegador no guarda
  // las cookies de sesión que devuelve el login ni las manda en las peticiones siguientes.
  const enviar = () =>
    fetch(`${API_BASE_URL}/${ruta}`, {
      cache: "no-store",
      credentials: "include",
      ...request,
      headers,
      body: json !== undefined ? JSON.stringify(json) : request.body,
    });

  let response: Response;
  try {
    response = await enviar();
    // El access token dura minutos (el cuestionario del CU 26, hasta una hora): ante un 401
    // se refresca la sesión una vez y se reintenta. Si no se puede, se avisa para volver al login.
    if (response.status === 401 && !ruta.startsWith("auth/")) {
      if (await refrescarSesion()) response = await enviar();
      else if (typeof window !== "undefined") window.dispatchEvent(new Event(SESION_VENCIDA));
    }
  } catch (error) {
    if (request.signal?.aborted || (error instanceof Error && error.name === "AbortError"))
      throw error;
    throw new ApiError("No pudimos conectar con el servidor. Intentá nuevamente.", 0);
  }

  const text = await response.text();
  let data: unknown = text || undefined;
  const isJson = response.headers.get("Content-Type")?.includes("json");
  if (text && isJson) {
    try {
      data = JSON.parse(text);
    } catch {
      throw new ApiError("El servidor devolvió una respuesta JSON inválida.", response.status);
    }
  }

  if (!response.ok) {
    let message = "No se pudo completar la operación. Intentá nuevamente.";
    if (data && typeof data === "object") {
      const detail = data as Record<string, unknown>;
      const candidate = [detail.message, detail.detail, detail.error].find(
        (value) => typeof value === "string" && value.trim(),
      );
      if (typeof candidate === "string") message = candidate;
    }
    throw new ApiError(message, response.status, data);
  }
  return data as T | undefined;
}
