import assert from "node:assert/strict";
import { test } from "node:test";
import {
  LIMITES_PUESTO,
  mapearErroresBackendPuesto,
  parsearPonderacion,
  sinErrores,
  validarCompetenciaNueva,
  validarCompetenciasPuesto,
  validarDatosPuesto,
} from "../src/components/puestos/puesto-validation.ts";

const agregadas = [
  { competenciaId: 1, nombre: "Liderazgo", ponderacionMinima: 6.5 },
  { competenciaId: 2, nombre: "Java", ponderacionMinima: 10 },
];

test("acepta datos principales completos", () => {
  const errores = validarDatosPuesto({
    codigo: "PUE-01",
    nombre: "Desarrollador",
    empresa: "ACME",
    descripcion: "Arma y mantiene sistemas.",
  });

  assert.ok(sinErrores(errores));
});

test("marca como obligatorios todos los datos principales, aunque tengan solo espacios", () => {
  const errores = validarDatosPuesto({ codigo: " ", nombre: "", empresa: "  ", descripcion: "" });

  assert.deepEqual(Object.keys(errores).sort(), ["codigo", "descripcion", "empresa", "nombre"]);
});

test("respeta los largos máximos del backend", () => {
  const errores = validarDatosPuesto({
    codigo: "X".repeat(LIMITES_PUESTO.codigo + 1),
    nombre: "N".repeat(LIMITES_PUESTO.nombre),
    empresa: "E".repeat(LIMITES_PUESTO.empresa + 1),
    descripcion: "D".repeat(LIMITES_PUESTO.descripcion),
  });

  assert.match(errores.codigo, /20 caracteres/);
  assert.equal(errores.nombre, undefined);
  assert.match(errores.empresa, /100 caracteres/);
  assert.equal(errores.descripcion, undefined);
});

test("parsea ponderaciones con coma o punto y hasta 2 decimales", () => {
  assert.equal(parsearPonderacion("7"), 7);
  assert.equal(parsearPonderacion(" 6,5 "), 6.5);
  assert.equal(parsearPonderacion("9.75"), 9.75);
  assert.equal(parsearPonderacion("12"), 12);
  assert.equal(parsearPonderacion("-1"), -1);
  assert.equal(parsearPonderacion("-0,5"), -0.5);
  assert.equal(parsearPonderacion("1.234"), null);
  assert.equal(parsearPonderacion("-1.234"), null);
  assert.equal(parsearPonderacion("abc"), null);
});

test("agregar exige competencia y ponderación", () => {
  const errores = validarCompetenciaNueva("", "", []);

  assert.ok(errores.competencia);
  assert.ok(errores.ponderacion);
});

test("agregar rechaza una competencia repetida", () => {
  const errores = validarCompetenciaNueva("1", "5", agregadas);

  assert.match(errores.competencia, /repetida/i);
  assert.equal(errores.ponderacion, undefined);
});

test("agregar rechaza ponderaciones fuera de rango y acepta los extremos", () => {
  assert.match(validarCompetenciaNueva("3", "10.5", agregadas).ponderacion, /fuera de rango/i);
  assert.match(validarCompetenciaNueva("3", "11", agregadas).ponderacion, /fuera de rango/i);
  assert.match(validarCompetenciaNueva("3", "-2", agregadas).ponderacion, /fuera de rango/i);
  assert.match(validarCompetenciaNueva("3", "5.125", agregadas).ponderacion, /número/);
  assert.ok(sinErrores(validarCompetenciaNueva("3", "0", agregadas)));
  assert.ok(sinErrores(validarCompetenciaNueva("3", "10", agregadas)));
});

test("el puesto necesita al menos una competencia", () => {
  assert.ok(validarCompetenciasPuesto([]));
  assert.equal(validarCompetenciasPuesto(agregadas), undefined);
});

test("reparte los errores de la API entre campos y grilla", () => {
  const mapeados = mapearErroresBackendPuesto(
    {
      codigo: "Ya existe un puesto registrado con el código 'PUE-01'.",
      nombre: "Ya existe un puesto registrado con el nombre 'Desarrollador'.",
      "competencias[1].ponderacionMinima": "La ponderación debe estar entre 0 y 10.",
    },
    agregadas,
  );

  assert.match(mapeados.campos.codigo, /PUE-01/);
  assert.match(mapeados.campos.nombre, /Desarrollador/);
  assert.equal(mapeados.competencias, "Java: La ponderación debe estar entre 0 y 10.");
});

test("no mapea nada si la API no informa campos conocidos", () => {
  assert.equal(mapearErroresBackendPuesto(undefined, agregadas), null);
  assert.equal(mapearErroresBackendPuesto({ otro: "x" }, agregadas), null);
});
