import assert from "node:assert/strict";
import { register } from "node:module";
import { afterEach, mock, test } from "node:test";

register(new URL("./ts-resolver.mjs", import.meta.url));

const { API_BASE_URL, ApiError } = await import("../src/service/api.ts");
const { crearPuesto, listarPuestosCatalogo } = await import("../src/service/puestos.ts");

afterEach(() => mock.restoreAll());

test("listarPuestosCatalogo envía solo los filtros con texto", async () => {
  mock.method(globalThis, "fetch", async (url) => {
    assert.equal(url, `${API_BASE_URL}/puestos?codigo=PUE&empresa=ACME`);
    return Response.json([
      {
        id: 1,
        codigo: "PUE-01",
        nombre: "Desarrollador",
        descripcion: "Desc",
        empresa: "ACME",
        competencias: [{ competenciaId: 2, nombre: "Java", ponderacionMinima: 8 }],
      },
    ]);
  });

  const resultado = await listarPuestosCatalogo({ codigo: " PUE ", nombre: "  ", empresa: "ACME" });

  assert.equal(resultado.length, 1);
  assert.equal(resultado[0].competencias[0].nombre, "Java");
});

test("listarPuestosCatalogo sin filtros consulta el catálogo completo", async () => {
  mock.method(globalThis, "fetch", async (url) => {
    assert.equal(url, `${API_BASE_URL}/puestos`);
    return Response.json([]);
  });

  assert.deepEqual(await listarPuestosCatalogo(), []);
});

test("crearPuesto envía el puesto recortado con sus competencias por POST", async () => {
  mock.method(globalThis, "fetch", async (url, options) => {
    assert.equal(url, `${API_BASE_URL}/puestos`);
    assert.equal(options.method, "POST");
    assert.deepEqual(JSON.parse(options.body), {
      codigo: "PUE-01",
      nombre: "Desarrollador",
      descripcion: "Arma sistemas.",
      empresa: "ACME",
      competencias: [{ competenciaId: 1, ponderacionMinima: 6.5 }],
    });
    return Response.json(
      { id: 7, codigo: "PUE-01", nombre: "Desarrollador", descripcion: "Arma sistemas.", empresa: "ACME", competencias: [] },
      { status: 201 },
    );
  });

  const creado = await crearPuesto({
    codigo: " PUE-01 ",
    nombre: "Desarrollador ",
    descripcion: " Arma sistemas.",
    empresa: "ACME",
    competencias: [{ competenciaId: 1, nombre: "Liderazgo", ponderacionMinima: 6.5 }],
  });

  assert.equal(creado.id, 7);
});

test("crearPuesto propaga el 409 con los campos duplicados", async () => {
  mock.method(globalThis, "fetch", async () =>
    Response.json(
      {
        status: 409,
        message: "Ya existe un puesto registrado con el código 'PUE-01'.",
        erroresValidacion: { codigo: "Ya existe un puesto registrado con el código 'PUE-01'." },
      },
      { status: 409 },
    ),
  );

  await assert.rejects(
    crearPuesto({ codigo: "PUE-01", nombre: "X", descripcion: "Y", empresa: "Z", competencias: [] }),
    (error) => {
      assert.ok(error instanceof ApiError);
      assert.equal(error.status, 409);
      assert.ok(error.details.erroresValidacion.codigo);
      return true;
    },
  );
});
