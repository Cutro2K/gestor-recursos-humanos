import assert from "node:assert/strict";
import { test } from "node:test";
import {
  MENSAJE_SUMA_PONDERACIONES,
  MENSAJES_CAMPO_VACIO,
  TITULO_CAMPOS_VACIOS,
  TITULO_DATOS_INVALIDOS,
  TITULO_SUMA_PONDERACIONES,
  aPonderaciones,
  tituloErroresPregunta,
  sumaPonderacionesValida,
  sumarPonderaciones,
  validarPonderaciones,
  validarPregunta,
} from "../src/components/preguntas/pregunta-validation.ts";

const items = [
  { id: 10, descripcion: "Nunca" },
  { id: 11, descripcion: "A veces" },
  { id: 12, descripcion: "Siempre" },
];

test("acepta ponderaciones ≥ 0 que suman exactamente 10, incluso con decimales", () => {
  const valores = { 10: "0.1", 11: "0.2", 12: "9.7" };
  assert.equal(sumarPonderaciones(items, valores), 10);
  assert.equal(sumaPonderacionesValida(items, valores), true);
  assert.deepEqual(validarPonderaciones(items, valores), []);
});

test("rechaza la suma distinta de 10 con el mensaje de CU 21", () => {
  const errores = validarPonderaciones(items, { 10: "1", 11: "2", 12: "3" });
  assert.equal(errores.length, 1);
  assert.ok(errores[0].startsWith(MENSAJE_SUMA_PONDERACIONES));
});

test("rechaza ponderaciones vacías, negativas o no numéricas", () => {
  const errores = validarPonderaciones(items, { 10: "", 11: "-1", 12: "abc" });
  assert.equal(errores.length, 3);
});

test("el alta exige factor; la modificación no", () => {
  const valores = { 10: "0", 11: "5", 12: "5" };
  const base = { nombre: "WBS", enunciado: "¿Qué es WBS?", opcionRespuestaId: 3 };

  assert.deepEqual(
    validarPregunta({ ...base, factorId: null, requiereFactor: true }, items, valores),
    ["Debe seleccionar un factor."],
  );
  assert.deepEqual(validarPregunta({ ...base, requiereFactor: false }, items, valores), []);
});

test("valida obligatorios y longitudes de nombre (50) y enunciado (255)", () => {
  const errores = validarPregunta(
    { nombre: "x".repeat(51), enunciado: "  ", opcionRespuestaId: null, requiereFactor: false },
    [],
    {},
  );
  assert.deepEqual(errores, [
    "El nombre no puede superar los 50 caracteres.",
    "El enunciado es obligatorio.",
    "Debe seleccionar una opción de respuesta.",
  ]);
});

test("la descripción es opcional y admite hasta 200 caracteres", () => {
  const valores = { 10: "0", 11: "5", 12: "5" };
  const base = { nombre: "WBS", enunciado: "¿Qué es WBS?", opcionRespuestaId: 3, requiereFactor: false };

  assert.deepEqual(validarPregunta(base, items, valores), []);
  assert.deepEqual(validarPregunta({ ...base, descripcion: "x".repeat(200) }, items, valores), []);
  assert.deepEqual(validarPregunta({ ...base, descripcion: "x".repeat(201) }, items, valores), [
    "La descripción no puede superar los 200 caracteres.",
  ]);
});

test("título de error según TP1: campos vacíos, sumatoria o genérico", () => {
  const base = { nombre: "WBS", enunciado: "¿Qué es WBS?", opcionRespuestaId: 3, requiereFactor: true };

  const sinFactor = validarPregunta({ ...base, factorId: null }, items, { 10: "0", 11: "5", 12: "5" });
  assert.equal(tituloErroresPregunta(sinFactor), TITULO_CAMPOS_VACIOS);

  const sinPuntaje = validarPregunta({ ...base, factorId: 1 }, items, { 10: "", 11: "5", 12: "5" });
  assert.equal(tituloErroresPregunta(sinPuntaje), TITULO_CAMPOS_VACIOS);

  assert.equal(tituloErroresPregunta([MENSAJES_CAMPO_VACIO.competencia]), TITULO_CAMPOS_VACIOS);

  const sumaMal = validarPregunta({ ...base, factorId: 1 }, items, { 10: "1", 11: "1", 12: "1" });
  assert.equal(tituloErroresPregunta(sumaMal), TITULO_SUMA_PONDERACIONES);

  const nombreLargo = validarPregunta({ ...base, factorId: 1, nombre: "x".repeat(51) }, items, {
    10: "0",
    11: "5",
    12: "5",
  });
  assert.equal(tituloErroresPregunta(nombreLargo), TITULO_DATOS_INVALIDOS);
});

test("aPonderaciones arma el payload PonderacionDTO", () => {
  assert.deepEqual(aPonderaciones(items.slice(0, 2), { 10: "7.5", 11: "2.5" }), [
    { itemOpcionId: 10, ponderacion: 7.5 },
    { itemOpcionId: 11, ponderacion: 2.5 },
  ]);
});
