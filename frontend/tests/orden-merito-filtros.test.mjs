import assert from "node:assert/strict";
import { test } from "node:test";
import {
  agruparPorEstado,
  diferenciaCompetencia,
  filtrarCandidatosPorMerito,
  filtrarEvaluaciones,
  opcionesPuesto,
  ordenarPorPuntaje,
  parsearPonderacionMinima,
} from "../src/components/orden-merito/orden-merito-filtros.ts";

const evaluaciones = [
  { evaluacionId: 1, puestoNombre: "Desarrollador Java", empresa: "Acme S.A." },
  { evaluacionId: 2, puestoNombre: "Analista", empresa: "Logística Sur" },
  { evaluacionId: 3, puestoNombre: "Desarrollador Java", empresa: "Globex" },
];

function comp(id, puntajeObtenido, ponderacionMinima = 5) {
  return {
    modeloCompetenciaId: id,
    codigo: `C${id}`,
    nombre: `Comp ${id}`,
    ponderacionMinima,
    puntajeObtenido,
    aprobada: puntajeObtenido !== null && puntajeObtenido >= ponderacionMinima,
  };
}

function candidato(candidatoId, apellido, puntajeObtenido, estado, competencias = []) {
  return { candidatoId, apellido, nombre: "N", puntajeObtenido, estado, competencias };
}

test("opcionesPuesto devuelve puestos únicos y ordenados", () => {
  assert.deepEqual(opcionesPuesto(evaluaciones), ["Analista", "Desarrollador Java"]);
});

test("filtrarEvaluaciones filtra por puesto exacto y empresa parcial sin acentos", () => {
  assert.deepEqual(
    filtrarEvaluaciones(evaluaciones, { puesto: "Desarrollador Java", empresa: "" }).map((e) => e.evaluacionId),
    [1, 3],
  );
  assert.deepEqual(
    filtrarEvaluaciones(evaluaciones, { puesto: "", empresa: "  logistica " }).map((e) => e.evaluacionId),
    [2],
  );
  assert.deepEqual(
    filtrarEvaluaciones(evaluaciones, { puesto: "Desarrollador Java", empresa: "acme" }).map((e) => e.evaluacionId),
    [1],
  );
  assert.equal(filtrarEvaluaciones(evaluaciones, { puesto: "", empresa: "" }).length, 3);
});

test("parsearPonderacionMinima acepta hasta 2 dígitos y vacío", () => {
  assert.deepEqual(parsearPonderacionMinima(""), { ok: true, valor: null });
  assert.deepEqual(parsearPonderacionMinima("7"), { ok: true, valor: 7 });
  assert.deepEqual(parsearPonderacionMinima("10"), { ok: true, valor: 10 });
  assert.deepEqual(parsearPonderacionMinima("6,5"), { ok: true, valor: 6.5 });
  assert.equal(parsearPonderacionMinima("100").ok, false);
  assert.equal(parsearPonderacionMinima("-1").ok, false);
  assert.equal(parsearPonderacionMinima("abc").ok, false);
});

test("filtrarCandidatosPorMerito usa la competencia elegida o el puntaje total", () => {
  const lista = [
    candidato(1, "A", 8, "COMPLETO", [comp(10, 9), comp(20, 4)]),
    candidato(2, "B", 6, "COMPLETO", [comp(10, 5), comp(20, 7)]),
    candidato(3, "C", null, "ACTIVO", [comp(10, null), comp(20, null)]),
  ];
  assert.deepEqual(
    filtrarCandidatosPorMerito(lista, { competenciaId: 20, minimo: 7 }).map((c) => c.candidatoId),
    [2],
  );
  assert.deepEqual(
    filtrarCandidatosPorMerito(lista, { competenciaId: null, minimo: 7 }).map((c) => c.candidatoId),
    [1],
  );
  assert.deepEqual(
    filtrarCandidatosPorMerito(lista, { competenciaId: null, minimo: 6 }).map((c) => c.candidatoId),
    [1, 2],
  );
  assert.equal(filtrarCandidatosPorMerito(lista, { competenciaId: 10, minimo: null }).length, 3);
});

test("diferenciaCompetencia calcula obtenido menos esperado", () => {
  assert.equal(diferenciaCompetencia(comp(1, 7.5, 6)), 1.5);
  assert.equal(diferenciaCompetencia(comp(1, 4.2, 6)), -1.8);
  assert.equal(diferenciaCompetencia(comp(1, null, 6)), null);
});

test("ordenarPorPuntaje ordena descendente con nulos al final", () => {
  const lista = [
    candidato(1, "Zeta", 5, "COMPLETO"),
    candidato(2, "Alfa", null, "ACTIVO"),
    candidato(3, "Beta", 9, "COMPLETO"),
    candidato(4, "Alfa", 5, "COMPLETO"),
  ];
  assert.deepEqual(ordenarPorPuntaje(lista).map((c) => c.candidatoId), [3, 4, 1, 2]);
});

test("agruparPorEstado respeta el orden de estados y omite grupos vacíos", () => {
  const lista = [
    candidato(1, "A", null, "SIN_CONTESTAR"),
    candidato(2, "B", 4, "COMPLETO"),
    candidato(3, "C", 9, "COMPLETO"),
    candidato(4, "D", 3, "EN_PROCESO"),
  ];
  const grupos = agruparPorEstado(lista);
  assert.deepEqual(grupos.map((g) => g.estado), ["COMPLETO", "EN_PROCESO", "SIN_CONTESTAR"]);
  assert.deepEqual(grupos[0].candidatos.map((c) => c.candidatoId), [3, 2]);
  assert.equal(grupos[0].etiqueta, "Completo");
});
