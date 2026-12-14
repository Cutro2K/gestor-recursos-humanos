import assert from "node:assert/strict";
import { register } from "node:module";
import { afterEach, mock, test } from "node:test";

register(new URL("./ts-resolver.mjs", import.meta.url));

const { API_BASE_URL, ApiError } = await import("../src/service/api.ts");
const { evaluarCandidatos, generarClaves, listarEvaluaciones, obtenerOrdenMerito } = await import(
  "../src/service/evaluaciones.ts"
);

afterEach(() => mock.restoreAll());

test("listarEvaluaciones consulta GET /evaluaciones y devuelve el resumen", async () => {
  mock.method(globalThis, "fetch", async (url) => {
    assert.equal(url, `${API_BASE_URL}/evaluaciones`);
    return Response.json([
      {
        evaluacionId: 12,
        puestoId: 3,
        puestoCodigo: "PUESTO-03",
        puestoNombre: "Desarrollador Java",
        empresa: "Acme",
        fechaCreacion: "2026-05-10T10:00:00",
        cantidadCandidatos: 4,
        cantidadCompletos: 3,
      },
    ]);
  });

  const lista = await listarEvaluaciones();

  assert.equal(lista.length, 1);
  assert.equal(lista[0].evaluacionId, 12);
  assert.equal(lista[0].cantidadCompletos, 3);
});

test("obtenerOrdenMerito consulta GET /evaluaciones/{id}/orden-merito y devuelve el ranking", async () => {
  mock.method(globalThis, "fetch", async (url) => {
    assert.equal(url, `${API_BASE_URL}/evaluaciones/12/orden-merito`);
    return Response.json({
      evaluacionId: 12,
      puestoId: 3,
      puestoCodigo: "PUESTO-03",
      puestoNombre: "Desarrollador Java",
      empresa: "Acme",
      fechaEvaluacion: "2026-05-10T10:00:00",
      fechaEmision: "2026-05-11T09:30:00",
      competenciasRequeridas: [],
      cumplenMinimos: [
        {
          posicion: 1,
          candidatoId: 10,
          tipoDocumento: "DNI",
          nroDocumento: "40123456",
          apellido: "Pérez",
          nombre: "Juan",
          puntajeObtenido: 8.75,
          estado: "COMPLETO",
          cumpleMinimos: true,
          fechaInicio: null,
          fechaFin: null,
          ultimoIngreso: null,
          cantidadAccesos: 1,
          competencias: [],
        },
      ],
      noCumplenMinimos: [],
      candidatos: [],
    });
  });

  const orden = await obtenerOrdenMerito(12);

  assert.equal(orden.puestoNombre, "Desarrollador Java");
  assert.equal(orden.cumplenMinimos.length, 1);
  assert.equal(orden.cumplenMinimos[0].posicion, 1);
});

test("obtenerOrdenMerito propaga ApiError 404 cuando la evaluación no existe", async () => {
  mock.method(globalThis, "fetch", async () => {
    return Response.json(
      { message: "No se encontró la evaluación solicitada." },
      { status: 404 },
    );
  });

  await assert.rejects(
    () => obtenerOrdenMerito(999),
    (error) => error instanceof ApiError && error.status === 404,
  );
});

test("generarClaves pide POST /evaluaciones/claves con los candidatos y devuelve una clave por candidato", async () => {
  mock.method(globalThis, "fetch", async (url, init) => {
    assert.equal(url, `${API_BASE_URL}/evaluaciones/claves`);
    assert.equal(init.method, "POST");
    assert.deepEqual(JSON.parse(init.body), { candidatoIds: [10, 20] });
    return Response.json([
      { candidatoId: 10, claveIngreso: "AB23CD45" },
      { candidatoId: 20, claveIngreso: "XY67ZW89" },
    ]);
  });

  const claves = await generarClaves([10, 20]);

  assert.deepEqual(claves.map((c) => c.claveIngreso), ["AB23CD45", "XY67ZW89"]);
});

test("evaluarCandidatos envía el puesto con las claves que se mostraron en el paso 11", async () => {
  const claves = [{ candidatoId: 10, claveIngreso: "AB23CD45" }];
  mock.method(globalThis, "fetch", async (url, init) => {
    assert.equal(url, `${API_BASE_URL}/evaluaciones`);
    assert.equal(init.method, "POST");
    assert.deepEqual(JSON.parse(init.body), { puestoId: 3, claves });
    return Response.json(
      {
        evaluacionId: 7,
        puestoId: 3,
        puestoNombre: "Desarrollador Java",
        empresa: "Acme",
        fechaCreacion: "2026-05-10T10:00:00",
        nombreArchivoExcel: "2026-05-10-10-00-DesarrolladorJava.xls",
        credenciales: [],
      },
      { status: 201 },
    );
  });

  const resultado = await evaluarCandidatos(3, claves);

  assert.equal(resultado.evaluacionId, 7);
});
