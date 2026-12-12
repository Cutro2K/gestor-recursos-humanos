# CU 024 – Gestionar opciones de respuesta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/opciones-respuesta`
- **API:** `GET /api/opciones-respuesta` (filtro nombre), `GET /api/opciones-respuesta/{id}`, `GET /api/opciones-respuesta/{id}/uso`
- **Implementación:** completa.

## Datos del seed para este CU

| Opción | Ítems | Uso |
|--------|-------|-----|
| `CU24_SATISFACCION` | Muy insatisfecho, Insatisfecho, Neutral, Satisfecho, Muy satisfecho | Búsqueda |
| `CU24_FRECUENCIA` | Nunca, A veces, Siempre | Búsqueda |
| `CU24_ACUERDO` | En desacuerdo, De acuerdo | Búsqueda |
| `CU24_A_MODIFICAR` | Opción A, Opción B | Rama Modificar |
| `CU24_A_ELIMINAR` | Sí, No | Rama Eliminar (sin preguntas) |

Ninguna está usada por preguntas.

## Casos de prueba

### Flujo principal: búsqueda

#### CP-24-01 · Abrir la pantalla
1. En el menú, ir a **Opciones de respuesta**.

**Esperado:** filtro **Nombre** y el botón **Nueva opción de respuesta**.

#### CP-24-02 · Buscar por nombre
1. Nombre `cu24` → **Buscar**.

**Esperado:** las 5 opciones CU24, con las columnas **Nombre** y **Descripción** (los ítems no se
muestran en la grilla).

#### CP-24-03 · Criterio "contiene"
| Nombre | Esperado |
|--------|----------|
| `frecuencia` | Solo CU24_FRECUENCIA. |
| `cu24_a_` | CU24_A_MODIFICAR y CU24_A_ELIMINAR. |
| `cu24 zzz` | Sin resultados. |

### Rama Nuevo → CU 029

#### CP-24-04 · Alta desde la gestión
1. **Nueva opción de respuesta**: Nombre `CU24_IMPORTANCIA`, Descripción `NIVEL DE IMPORTANCIA`, ítems
   1 `BAJA`, 2 `MEDIA`, 3 `ALTA` → **Aceptar** → **No**.
2. Buscar `cu24`.

**Esperado:** diálogo "Opción de respuesta registrada" con "La opción CU24_IMPORTANCIA se ha creado
correctamente. ¿Desea cargar otra?" y, después de **No**, la grilla muestra 6 opciones.

### Rama Modificar → CU 030

#### CP-24-05 · Modificar la descripción de un ítem
1. Seleccionar **CU24_A_MODIFICAR** → **Modificar**. Cambiar el ítem 2 a `OPCIÓN B MODIFICADA` → **Aceptar**.

**Esperado:** toast "Opción de respuesta actualizada – La operación ha culminado con éxito.". Al
volver a abrir **Modificar**, el ítem 2 dice "OPCIÓN B MODIFICADA".

### Rama Eliminar → CU 031

#### CP-24-06 · Eliminar una opción sin uso
1. Seleccionar **CU24_A_ELIMINAR** → **Eliminar**.

**Esperado:** diálogo "Dar de baja Opción de Respuesta" que primero muestra "Verificando si la opción
de respuesta está en uso…" y después "Los datos de la opción de respuesta CU24_A_ELIMINAR serán
eliminados del sistema." con **Cancelar** y **Eliminar**.
**Eliminar** → toast "Opción de respuesta eliminada – …" y deja de figurar.

#### CP-24-07 · Sin selección no hay acciones
**Esperado:** sin una opción seleccionada no se ven Modificar ni Eliminar. Al seleccionar una
aparece la barra con **Limpiar selección**, **Modificar** y **Eliminar**.

### Observaciones

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-24-08 | "Salir sin guardar" | En Modificar de CU24_ACUERDO, cambiar un ítem y **Cancelar**: no cambia. |
