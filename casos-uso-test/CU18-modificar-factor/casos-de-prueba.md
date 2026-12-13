# CU 018 – Modificar factor: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/factores` → seleccionar un factor → **Modificar** (diálogo "Modificar Factor")
- **API:** `GET /api/factores/{id}`, `PUT /api/factores/{id}`
- **Implementación:** completa.

## Datos del seed para este CU

| Código | Factor | Competencia | Orden |
|--------|--------|-------------|-------|
| `C18-FAC-01` | CU18 Planificación | CU18 Organización | 1 |
| `C18-FAC-02` | CU18 Priorización | CU18 Organización | 2 |
| `C18-FAC-03` | CU18 Originalidad | CU18 Creatividad | 1 |

El factor que se modifica en las pruebas es **CU18 Priorización**. Los otros dos sirven como
"ocupantes" de nombre y orden. Si un caso exitoso cambia la competencia o el orden de Priorización,
recargar el seed antes de las ramas 2.B y 2.C.

Para encontrarlos: en `/factores`, Nombre de factor `cu18` → **Buscar**.

## Casos de prueba

### Flujo principal

#### CP-18-01 · Modificación exitosa (pasos 1 a 4)
1. Seleccionar **CU18 Priorización** → **Modificar**.

**Esperado (paso 1):** **Código (no editable)** `C18-FAC-02` deshabilitado, **Competencia** = CU18
Organización, **Nombre \*** = CU18 Priorización, **Nro de orden \*** = 2 y **Descripción \***, con
**Cancelar** y **Aceptar**.

2. Nombre `CU18 PRIORIZACIÓN DE TAREAS` y Descripción `ORDEN DE IMPORTANCIA` → **Aceptar** (paso 2).

**Esperado (paso 3):** toast "Factor actualizado – La operación ha culminado con éxito.", se
cierra el diálogo y la grilla muestra el nombre nuevo.

#### CP-18-02 · Cambiar de competencia y orden
1. CU18 Priorización → Competencia `CU18 Creatividad`, orden `2` → **Aceptar**.

**Esperado:** se guarda y la grilla muestra CU18 Creatividad.

#### CP-18-03 · Guardar sin cambios
1. Modificar **CU18 Planificación** y **Aceptar** sin tocar nada.

**Esperado:** éxito. Sus propios valores no cuentan como nombre u orden duplicado.

### Rama 2.A: faltan datos

#### CP-18-04 · Vaciar campos
1. CU18 Priorización → borrar Nombre y Descripción → **Aceptar**.

**Esperado:** a la vez, "El nombre es obligatorio." y "La descripción es obligatoria.". No se llama a la API.

#### CP-18-05 · Orden inválido
1. Orden `0`.

**Esperado:** "El número de orden debe ser un entero positivo."

### Rama 2.B: nombre existente

#### CP-18-06 · Nombre de otro factor
1. CU18 Priorización → Nombre `CU18 Planificación`.

**Esperado:** toast "Error al modificar – Ya existe un factor con ese nombre.". Los datos se conservan.

#### CP-18-07 · El código no se puede editar
**Esperado:** el campo Código está deshabilitado, así que no se puede provocar un código duplicado.

### Rama 2.C: el orden ya existe en la competencia

#### CP-18-08 · Orden ocupado en la misma competencia
1. CU18 Priorización (CU18 Organización) → orden `1`.

**Esperado:** "Ya existe un factor con ese orden relacionado a esa competencia."

#### CP-18-09 · Moverse a otra competencia donde el orden está ocupado
1. CU18 Priorización → Competencia `CU18 Creatividad`, orden `1` (lo ocupa CU18 Originalidad).

**Esperado:** el mismo mensaje que CP-18-08.

### Otros

#### CP-18-10 · Factor eliminado mientras se editaba
1. Abrir Modificar de **CU18 Originalidad**. En otra pestaña, eliminarlo (botón Eliminar). Volver y **Aceptar**.

**Esperado:** error "El factor a actualizar ha sido eliminado.".

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-18-11 | `Shift+Tab` retrocede un campo | El foco vuelve al campo anterior. |
| CP-18-12 | Click y `Enter` tienen el mismo efecto | `Enter` sobre **Aceptar** guarda. |
| CP-18-13 | Literales en mayúsculas | Nombre y Descripción se pasan a mayúsculas mientras se escriben y se guardan así. |
| CP-18-14 | Cancelar | Cambiar datos de CU18 Planificación → **Cancelar**: la grilla no cambia. |
