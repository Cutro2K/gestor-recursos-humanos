# CU 030 – Modificar opción de respuesta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/opciones-respuesta` → seleccionar → **Modificar**
- **API:** `PUT /api/opciones-respuesta/{id}`
- **Implementación:** completa. El nombre no se puede editar y no se pueden agregar ni quitar ítems.

## Datos del seed para este CU

| Opción | Ítems (orden) |
|--------|---------------|
| `CU30_ESCALA` | 1 Malo, 2 Regular, 3 Bueno, 4 Muy bueno, 5 Excelente |

La usa la pregunta **CU30 Revisa su trabajo** (competencia CU30 Calidad, factor CU30 Atención al
detalle) con las ponderaciones 0 / 2.5 / 5 / 7.5 / 10.

## Casos de prueba

### Flujo principal

#### CP-30-01 · Abrir la modificación
1. Buscar `cu30`, seleccionar **CU30_ESCALA** → **Modificar**.

**Esperado:** **Nombre (no editable)** deshabilitado, la descripción y los 5 ítems editables. No hay
botones para agregar ni quitar ítems.

#### CP-30-02 · Cambiar la descripción y los textos de los ítems
1. Descripción `ESCALA DE CALIDAD DEL TRABAJO`, ítem 2 `ACEPTABLE` → **Aceptar**.

**Esperado:** toast "Opción de respuesta actualizada – La operación ha culminado con éxito.".

#### CP-30-03 · La pregunta que la usa conserva sus ponderaciones
1. Después de CP-30-02:
```sql
SELECT io.orden, io.descripcion, pio.ponderacion FROM pregunta p
JOIN pregunta_item_opcion pio ON pio.pregunta_id = p.id JOIN item_opcion io ON io.id = pio.item_opcion_id
WHERE p.nombre = 'CU30 Revisa su trabajo' ORDER BY io.orden;
```
**Esperado:** el ítem 2 dice "ACEPTABLE" y las ponderaciones siguen siendo 0 / 2.5 / 5 / 7.5 / 10.
En la edición de la pregunta (CU 022), la grilla de puntajes muestra "ACEPTABLE".

#### CP-30-04 · Reordenar ítems
1. Intercambiar los órdenes de "Malo" (1) y "Regular" (2) → **Aceptar**.

**Esperado:** se guarda. Los órdenes siguen siendo consecutivos 1 a 5.

### Validaciones

| ID | Acción | Esperado |
|----|--------|----------|
| CP-30-05 | Descripción vacía | "La descripción es obligatoria." |
| CP-30-06 | Dos ítems con el mismo texto (`BUENO` y `BUENO`) | "La descripción del ítem de opción no puede repetirse." |
| CP-30-07 | Órdenes con salto (1, 2, 3, 4, 6) | "El orden de visualización debe ser consecutivo comenzando en 1 sin saltos ni repeticiones." |

### Reglas de la API (sin interfaz)

Con `PUT /api/opciones-respuesta/{id}` y el token del consultor:

| ID | Cuerpo | Esperado |
|----|--------|----------|
| CP-30-08 | Otro `nombre` | "El nombre de la opción de respuesta es de sólo lectura y no puede modificarse." |
| CP-30-09 | 4 o 6 ítems | "…no se permiten altas ni bajas." |
| CP-30-10 | Ids de ítem repetidos o de otra opción | "…IDs existentes y sin repetir." |

### Otros

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-30-11 | Cancelar | Cambiar un ítem → **Cancelar**: no cambia. |
| CP-30-12 | Mayúsculas | La descripción y los ítems se pasan a mayúsculas mientras se escriben y se guardan así. |
