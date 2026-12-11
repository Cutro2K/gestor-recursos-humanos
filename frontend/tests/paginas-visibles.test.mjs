import assert from "node:assert/strict";
import { test } from "node:test";
import {
  contarPaginasSiguientes,
  filasAConsultar,
  paginasVisibles,
} from "../src/components/ui/paginas-visibles.ts";

/** Páginas que muestra el selector (desde 1) estando en `actual` (desde 1) de `total`. */
function visibles(actual, total) {
  return paginasVisibles(actual - 1, total - actual).map((pagina) => pagina + 1);
}

test("con 4 páginas o más siempre muestra 4 números consecutivos que incluyen la actual", () => {
  assert.deepEqual(visibles(1, 10), [1, 2, 3, 4]);
  assert.deepEqual(visibles(2, 10), [1, 2, 3, 4]);
  assert.deepEqual(visibles(5, 10), [4, 5, 6, 7]);
  assert.deepEqual(visibles(8, 10), [7, 8, 9, 10]);
  assert.deepEqual(visibles(9, 10), [7, 8, 9, 10]);
  assert.deepEqual(visibles(10, 10), [7, 8, 9, 10]);
  for (let actual = 1; actual <= 10; actual++) {
    const paginas = visibles(actual, 10);
    assert.equal(paginas.length, 4);
    assert.ok(paginas.includes(actual));
  }
});

test("con menos de 4 páginas muestra todas", () => {
  assert.deepEqual(visibles(1, 1), [1]);
  assert.deepEqual(visibles(1, 2), [1, 2]);
  assert.deepEqual(visibles(2, 3), [1, 2, 3]);
  assert.deepEqual(visibles(3, 3), [1, 2, 3]);
  assert.deepEqual(visibles(4, 4), [1, 2, 3, 4]);
});

test("solo necesita saber hasta 3 páginas siguientes", () => {
  assert.deepEqual(paginasVisibles(0, 50), [0, 1, 2, 3]);
  assert.deepEqual(paginasVisibles(5, 50), [4, 5, 6, 7]);
  assert.deepEqual(paginasVisibles(2, -1), [0, 1, 2]);
});

test("cuenta las páginas siguientes a partir de las filas recibidas", () => {
  assert.equal(filasAConsultar(10), 40);
  assert.equal(contarPaginasSiguientes(0, 10), 0);
  assert.equal(contarPaginasSiguientes(10, 10), 0);
  assert.equal(contarPaginasSiguientes(11, 10), 1);
  assert.equal(contarPaginasSiguientes(21, 10), 2);
  assert.equal(contarPaginasSiguientes(31, 10), 3);
  assert.equal(contarPaginasSiguientes(40, 10), 3);
});
