import assert from "node:assert/strict";
import { register } from "node:module";
import { afterEach, mock, test } from "node:test";

register(new URL("./ts-resolver.mjs", import.meta.url));

const { API_BASE_URL, ApiError } = await import("../src/service/api.ts");
const {
  crearPregunta,
  eliminarPregunta,
  listarPreguntas,
  modificarPregunta,
  obtenerOpcionRespuesta,
  obtenerPregunta,
} = await import("../src/service/preguntas.ts");

afterEach(() => mock.restoreAll());

const detalle = {
  id: 7,
  competenciaId: 1,
  factorId: 2,
  opcionRespuestaId: 3,
  nombre: "WBS",
  enunciado: "¿Qué es WBS?",
  descripcion: null,
  activa: true,
  ponderaciones: [
    { itemOpcionId: 10, ponderacion: 10 },
    { itemOpcionId: 11, ponderacion: 0 },
  ],
};

test("listarPreguntas envía los filtros y la paginación como query string", async () => {
  mock.method(globalThis, "fetch", async (url) => {
    assert.equal(url, `${API_BASE_URL}/preguntas?competenciaId=1&nombre=wbs&offset=10&cantidad=11`);
    return Response.json([]);
  });

  assert.deepEqual(await listarPreguntas({ competenciaId: 1, nombre: " wbs ", offset: 10, cantidad: 11 }), []);
});

test("obtenerPregunta consulta GET /preguntas/{id} y devuelve sus ponderaciones", async () => {
  mock.method(globalThis, "fetch", async (url, options) => {
    assert.equal(url, `${API_BASE_URL}/preguntas/7`);
    assert.equal(options.method, undefined);
    return Response.json(detalle);
  });

  const pregunta = await obtenerPregunta(7);
  assert.equal(pregunta.competenciaId, 1);
  assert.equal(pregunta.ponderaciones.length, 2);
});

test("obtenerOpcionRespuesta devuelve los ítems ordenados por orden", async () => {
  mock.method(globalThis, "fetch", async (url) => {
    assert.equal(url, `${API_BASE_URL}/opciones-respuesta/3`);
    return Response.json({
      id: 3,
      nombre: "V/F",
      items: [
        { id: 11, orden: 2, descripcion: "Falso" },
        { id: 10, orden: 1, descripcion: "Verdadero" },
      ],
    });
  });

  const opcion = await obtenerOpcionRespuesta(3);
  assert.deepEqual(opcion.items.map((i) => i.id), [10, 11]);
});

test("crearPregunta envía POST /preguntas con factorId", async () => {
  mock.method(globalThis, "fetch", async (url, options) => {
    assert.equal(url, `${API_BASE_URL}/preguntas`);
    assert.equal(options.method, "POST");
    assert.equal(JSON.parse(options.body).factorId, 2);
    return Response.json(detalle, { status: 201 });
  });

  const creada = await crearPregunta({
    factorId: 2,
    opcionRespuestaId: 3,
    nombre: "WBS",
    enunciado: "¿Qué es WBS?",
    ponderaciones: detalle.ponderaciones,
  });
  assert.equal(creada.id, 7);
});

test("modificarPregunta envía PUT /preguntas/{id} sin factorId y eliminarPregunta envía DELETE", async () => {
  const peticiones = [];
  mock.method(globalThis, "fetch", async (url, options) => {
    peticiones.push({ url, method: options.method });
    if (options.method === "PUT") {
      const body = JSON.parse(options.body);
      assert.equal("factorId" in body, false);
      assert.deepEqual(body.ponderaciones, [{ itemOpcionId: 10, ponderacion: 7 }, { itemOpcionId: 11, ponderacion: 3 }]);
      return Response.json({ ...detalle, ...body });
    }
    return new Response(null, { status: 204 });
  });

  await modificarPregunta(7, {
    opcionRespuestaId: 3,
    nombre: "WBS",
    enunciado: "¿QUÉ ES WBS?",
    ponderaciones: [
      { itemOpcionId: 10, ponderacion: 7 },
      { itemOpcionId: 11, ponderacion: 3 },
    ],
  });
  await eliminarPregunta(7);

  assert.deepEqual(peticiones, [
    { url: `${API_BASE_URL}/preguntas/7`, method: "PUT" },
    { url: `${API_BASE_URL}/preguntas/7`, method: "DELETE" },
  ]);
});

test("eliminarPregunta propaga el error del backend como ApiError", async () => {
  mock.method(globalThis, "fetch", async () =>
    Response.json(
      { status: 404, message: "La pregunta con ID 7 se encuentra eliminada." },
      { status: 404 },
    ),
  );

  await assert.rejects(() => eliminarPregunta(7), (error) => {
    assert.ok(error instanceof ApiError);
    assert.equal(error.status, 404);
    return true;
  });
});
