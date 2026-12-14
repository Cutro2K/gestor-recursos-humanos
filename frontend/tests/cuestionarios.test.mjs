import assert from "node:assert/strict";
import { register } from "node:module";
import { afterEach, mock, test } from "node:test";

register(new URL("./ts-resolver.mjs", import.meta.url));

const { API_BASE_URL, ApiError } = await import("../src/service/api.ts");
const { finalizarCuestionario, guardarBloque, iniciarCuestionario, obtenerBloqueActual, obtenerCuestionarioActual } =
  await import("../src/service/cuestionarios.ts");
const { faltantesDelServidor, preguntasSinResponder, progreso, tituloDeEstadoCerrado } = await import(
  "../src/components/cuestionarios/cuestionario-validation.ts"
);
const { esSeccionDeCandidato, inicioDe, sectionsDe } = await import("../src/config/sections.ts");

afterEach(() => mock.restoreAll());

const cuestionario = {
  id: 7,
  estado: "ACTIVO",
  puesto: "Analista",
  instrucciones: "Lea atentamente.",
  bloqueActual: null,
  totalBloques: 0,
  cantidadAccesos: 1,
  cantidadMaximaAccesos: 3,
  tiempoMaximoMinutos: 60,
  mensaje: null,
};

const bloque = {
  id: 11,
  numero: 1,
  totalBloques: 3,
  ultimo: false,
  preguntas: [
    { preguntaCuestionarioId: 21, orden: 1, enunciado: "¿A?", opciones: [{ opcionCuestionarioId: 31, orden: 1, descripcion: "Sí" }] },
    { preguntaCuestionarioId: 22, orden: 2, enunciado: "¿B?", opciones: [{ opcionCuestionarioId: 32, orden: 1, descripcion: "No" }] },
  ],
};

test("obtenerCuestionarioActual consulta el cuestionario de la sesión con las cookies", async () => {
  mock.method(globalThis, "fetch", async (url, init) => {
    assert.equal(url, `${API_BASE_URL}/cuestionarios/actual`);
    assert.equal(init.credentials, "include");
    return Response.json(cuestionario);
  });

  assert.deepEqual(await obtenerCuestionarioActual(), cuestionario);
});

test("iniciar, bloque actual y finalizar usan los endpoints del CU 26", async () => {
  const llamadas = [];
  mock.method(globalThis, "fetch", async (url, init) => {
    llamadas.push(`${init.method ?? "GET"} ${url}`);
    return Response.json(url.endsWith("bloque-actual") ? bloque : { ...cuestionario, estado: "EN_PROCESO" });
  });

  await iniciarCuestionario(7);
  assert.equal((await obtenerBloqueActual(7)).id, 11);
  await finalizarCuestionario(7);

  assert.deepEqual(llamadas, [
    `POST ${API_BASE_URL}/cuestionarios/7/iniciar`,
    `GET ${API_BASE_URL}/cuestionarios/7/bloque-actual`,
    `POST ${API_BASE_URL}/cuestionarios/7/finalizar`,
  ]);
});

test("guardarBloque envía el bloque y una respuesta por pregunta", async () => {
  mock.method(globalThis, "fetch", async (url, init) => {
    assert.equal(url, `${API_BASE_URL}/cuestionarios/7/bloque`);
    assert.equal(init.method, "POST");
    assert.deepEqual(JSON.parse(init.body), {
      bloqueId: 11,
      respuestas: [
        { preguntaCuestionarioId: 21, opcionCuestionarioId: 31 },
        { preguntaCuestionarioId: 22, opcionCuestionarioId: 32 },
      ],
    });
    return Response.json({ ...cuestionario, estado: "COMPLETO", mensaje: "El Cuestionario ha sido completado con éxito." });
  });

  const resultado = await guardarBloque(7, 11, { 21: 31, 22: 32 });
  assert.equal(resultado.estado, "COMPLETO");
});

test("ante un 401 refresca la sesión una vez y reintenta", async () => {
  const llamadas = [];
  let primera = true;
  mock.method(globalThis, "fetch", async (url) => {
    llamadas.push(url);
    if (url.endsWith("/auth/refresco")) return new Response(null, { status: 204 });
    if (primera) {
      primera = false;
      return Response.json({ message: "La sesión no es válida o venció" }, { status: 401 });
    }
    return Response.json(cuestionario);
  });

  assert.equal((await obtenerCuestionarioActual()).id, 7);
  assert.deepEqual(llamadas, [
    `${API_BASE_URL}/cuestionarios/actual`,
    `${API_BASE_URL}/auth/refresco`,
    `${API_BASE_URL}/cuestionarios/actual`,
  ]);
});

test("flujo 6.A: informa las preguntas sin responder del bloque", () => {
  assert.deepEqual(preguntasSinResponder(bloque, { 21: 31 }), { 22: "La pregunta 2 no ha sido respondida." });
  assert.deepEqual(preguntasSinResponder(bloque, { 21: 31, 22: 32 }), {});
});

test("toma los errores por pregunta que devuelve la API con 422", () => {
  const error = new ApiError("Debe responder todas las preguntas del bloque.", 422, {
    erroresValidacion: { 22: "La pregunta 2 no ha sido respondida." },
  });
  assert.deepEqual(faltantesDelServidor(error), { 22: "La pregunta 2 no ha sido respondida." });
  assert.deepEqual(faltantesDelServidor(new ApiError("Vencido", 422, { erroresValidacion: null })), {});
  assert.deepEqual(faltantesDelServidor(new Error("red")), {});
});

test("el progreso cuenta los bloques ya respondidos", () => {
  assert.equal(progreso(1, 3), 0);
  assert.equal(progreso(2, 3), 33);
  assert.equal(progreso(3, 3), 67);
  assert.equal(progreso(1, 0), 0);
  assert.equal(tituloDeEstadoCerrado("INCOMPLETO"), "El cuestionario quedó Incompleto");
  assert.equal(tituloDeEstadoCerrado("SIN_CONTESTAR"), "El cuestionario quedó Sin Contestar");
});

test("el candidato solo ve su cuestionario y el consultor el resto de las secciones", () => {
  assert.deepEqual(sectionsDe("CANDIDATO").map((s) => s.id), ["cuestionarios"]);
  assert.ok(!sectionsDe("CONSULTOR").some((s) => s.id === "cuestionarios"));
  assert.ok(sectionsDe("CONSULTOR").some((s) => s.id === "evaluaciones"));
  assert.ok(esSeccionDeCandidato("cuestionarios"));
  assert.equal(inicioDe("CANDIDATO"), "/cuestionarios");
  assert.equal(inicioDe("CONSULTOR"), "/");
});
