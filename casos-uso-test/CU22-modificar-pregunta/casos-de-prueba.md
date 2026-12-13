# CU 022 – Modificar pregunta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas` → seleccionar → **Modificar** → `/preguntas/{id}/editar` ("Modificar Pregunta")
- **API:** `GET /api/preguntas/{id}`, `PUT /api/preguntas/{id}`, `GET /api/opciones-respuesta`, `GET /api/opciones-respuesta/{id}`
- **Implementación:** completa. Competencia y factor son de solo lectura. Los textos se guardan tal como se escriben.

## Datos del seed para este CU

Competencia CU22 Pensamiento analítico → factor CU22 Resolución de problemas:

| Pregunta | Enunciado | Opción | Ponderaciones |
|----------|-----------|--------|---------------|
| **CU22 Pregunta a modificar** | ¿Analizás las causas de un problema antes de actuar? | `CU22_ESCALA` (Malo, Regular, Bueno, Muy bueno, Excelente) | 0 / 0.5 / 1.5 / 3 / 5 |
| CU22 Pregunta vecina | ¿Buscás alternativas antes de elegir una solución? | `CU22_VF` | 10 / 0 |

Para encontrarlas: en `/preguntas`, Nombre `cu22` → **Buscar**.

## Casos de prueba

### Flujo principal

#### CP-22-01 · Abrir la edición
1. Seleccionar **CU22 Pregunta a modificar** → **Modificar**.

**Esperado:** página "Modificar Pregunta" con Competencia y Factor deshabilitados, **Nombre \***,
**Enunciado \***, **Descripción** ("Descripción original de la pregunta a modificar."), **Estado**
(Activa), **Opción de Respuesta** `CU22_ESCALA` y sus 5 puntajes (0 / 0.5 / 1.5 / 3 / 5, total
"10 / 10"). Botones **Eliminar pregunta**, **Cancelar** y **Aceptar**, y **Volver al listado** arriba.

#### CP-22-02 · Modificar textos y ponderaciones
1. Enunciado `¿analizás causas y consecuencias antes de actuar?` (en minúsculas), puntajes
   `0`, `1`, `2`, `3`, `4` → **Aceptar**.

**Esperado:** toast "La operación ha culminado con éxito" y vuelta a `/preguntas`. El enunciado se
guarda tal como se escribió (en minúsculas) y con las ponderaciones nuevas:
```sql
SELECT p.enunciado, io.descripcion, pio.ponderacion FROM pregunta p
JOIN pregunta_item_opcion pio ON pio.pregunta_id = p.id JOIN item_opcion io ON io.id = pio.item_opcion_id
WHERE p.nombre = 'CU22 Pregunta a modificar' ORDER BY io.orden;
```

#### CP-22-03 · Cambiar la opción de respuesta
1. Cambiar la opción a `CU22_VF` (los puntajes pasan a 0) con `10` / `0` → **Aceptar**.

**Esperado:** éxito. La pregunta queda con 2 ponderaciones.

#### CP-22-04 · Cambiar el estado
1. Estado **Inactiva** → **Aceptar**.

**Esperado:** éxito. En `/preguntas`, la pregunta figura como "Inactiva".

### Validaciones

#### CP-22-05 · Obligatorios vacíos
1. Borrar el nombre → **Aceptar**.

**Esperado:** el navegador marca el campo Nombre con su aviso nativo de campo obligatorio y no se
llama a la API. Con un nombre de solo espacios, en cambio, aparece el recuadro "Revisá los
siguientes campos antes de guardar:" con "El nombre es obligatorio.".

#### CP-22-06 · Suma distinta de 10
1. Puntajes (con `CU22_ESCALA`) `1`, `1`, `1`, `1`, `1` → **Aceptar**.

**Esperado:** recuadro "Revisá los siguientes campos antes de guardar:" con "La sumatoria de
puntajes no es exactamente 10. (actual: 5)".

#### CP-22-07 · Nombre de la vecina
1. Nombre `CU22 Pregunta vecina` → **Aceptar**.

**Esperado:** recuadro con "Ya existe una pregunta con ese nombre para este factor.".

#### CP-22-08 · Enunciado de la vecina
1. Enunciado `¿Buscás alternativas antes de elegir una solución?` → **Aceptar**.

**Esperado:** recuadro con "Ya existe una pregunta con ese enunciado para este factor.".

#### CP-22-09 · Guardar sin cambios
1. Abrir **CU22 Pregunta vecina** y presionar **Aceptar** sin tocar nada.

**Esperado:** éxito. Sus propios valores no cuentan como duplicados.

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-22-10 | Longitudes | Nombre, Enunciado y Descripción no aceptan más de 50, 255 y 200 caracteres. |
| CP-22-11 | Cancelar o volver | Cambiar datos y presionar **Cancelar** o **Volver al listado**: vuelve a `/preguntas` sin guardar. |
| CP-22-12 | Eliminar desde la edición | **Eliminar pregunta** navega a `/preguntas/{id}/baja` (CU 023). |
| CP-22-13 | Pregunta dada de baja | Con la edición de **CU22 Pregunta vecina** abierta, darla de baja en otra pestaña y presionar **Aceptar**: el recuadro muestra "La pregunta con ID <id> se encuentra eliminada.". *(Hacerlo al final.)* |
