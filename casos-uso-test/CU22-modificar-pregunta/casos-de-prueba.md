# CU 022 – Modificar pregunta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas` → seleccionar → **Modificar** → `/preguntas/{id}/editar`
- **API:** `GET /api/preguntas/{id}`, `PUT /api/preguntas/{id}`
- **Implementación:** completa. Competencia y factor son de solo lectura y los textos se pasan a mayúsculas.

## Datos del seed para este CU

Competencia CU22 Pensamiento analítico → factor CU22 Resolución de problemas:

| Pregunta | Enunciado | Opción | Ponderaciones |
|----------|-----------|--------|---------------|
| **CU22 Pregunta a modificar** | ¿Analizás las causas de un problema antes de actuar? | `CU22_ESCALA` (Malo, Regular, Bueno, Muy bueno, Excelente) | 0 / 2.5 / 5 / 7.5 / 10 |
| CU22 Pregunta vecina | ¿Buscás alternativas antes de elegir una solución? | `CU22_VF` | 10 / 0 |

Para encontrarlas: en `/preguntas`, Nombre `cu22` → **Buscar**.

## Casos de prueba

### Flujo principal

#### CP-22-01 · Abrir la edición
1. Seleccionar **CU22 Pregunta a modificar** → **Modificar**.

**Esperado:** la página de edición muestra competencia y factor **sin poder editarse**, y nombre,
enunciado, descripción ("Descripción original de la pregunta a modificar."), opción `CU22_ESCALA` y
sus 5 ponderaciones.

#### CP-22-02 · Modificar textos y ponderaciones
1. Enunciado `¿analizás causas y consecuencias antes de actuar?` (en minúsculas), ponderaciones
   `0`, `1`, `2`, `3`, `4` → guardar.

**Esperado:** "La operación ha culminado con éxito". El enunciado se guarda en mayúsculas y las
ponderaciones nuevas suman 10:
```sql
SELECT p.enunciado, io.descripcion, pio.ponderacion FROM pregunta p
JOIN pregunta_item_opcion pio ON pio.pregunta_id = p.id JOIN item_opcion io ON io.id = pio.item_opcion_id
WHERE p.nombre ILIKE 'CU22 Pregunta a modificar' ORDER BY io.orden;
```

#### CP-22-03 · Cambiar la opción de respuesta
1. Cambiar la opción a `CU22_VF` con `10` / `0` → guardar.

**Esperado:** éxito. La pregunta queda con 2 ponderaciones.

### Validaciones

#### CP-22-04 · Obligatorios vacíos
1. Borrar nombre y enunciado → guardar.

**Esperado:** "El nombre es obligatorio." y "El enunciado es obligatorio.".

#### CP-22-05 · Suma distinta de 10
1. Ponderaciones (con `CU22_ESCALA`) `1`, `1`, `1`, `1`, `1`.

**Esperado:** "La sumatoria de puntajes no es exactamente 10. (actual: 5)"

#### CP-22-06 · Nombre de la vecina
1. Nombre `CU22 Pregunta vecina`.

**Esperado:** "Ya existe una pregunta con ese nombre para este factor."

#### CP-22-07 · Enunciado de la vecina
1. Enunciado `¿Buscás alternativas antes de elegir una solución?`.

**Esperado:** "Ya existe una pregunta con ese enunciado para este factor."

#### CP-22-08 · Guardar sin cambios
1. Abrir **CU22 Pregunta vecina** y guardar sin tocar nada.

**Esperado:** éxito. Sus propios valores no cuentan como duplicados.

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-22-09 | Longitudes | Nombre > 50 o enunciado > 255: se rechaza. |
| CP-22-10 | Cancelar o volver | Cambiar datos y volver a `/preguntas` sin guardar: no cambia nada. |
| CP-22-11 | Pregunta dada de baja | Dar de baja **CU22 Pregunta vecina** en otra pestaña con su edición abierta y guardar: la API rechaza la operación. *(Hacerlo al final.)* |
