# CU 031 – Dar de baja opción de respuesta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/opciones-respuesta` → seleccionar → **Eliminar**
- **API:** `GET /api/opciones-respuesta/{id}/uso`, `DELETE /api/opciones-respuesta/{id}`
- **Implementación:** completa: verifica el uso, hace la baja lógica y registra auditoría.

## Datos del seed para este CU

| Opción | Usada por | Resultado esperado |
|--------|-----------|--------------------|
| `CU31_SIN_USO` | — | Se puede eliminar. |
| `CU31_EN_USO` | CU31 Pregunta en uso (activa) | **No** se puede eliminar. |
| `CU31_PARA_CANCELAR` | — | Para la rama Cancelar. |
| `CU31_USO_ELIMINADO` | CU31 Pregunta eliminada (dada de baja) | Se puede eliminar: solo cuentan las preguntas activas. |

Las preguntas son de la competencia CU31 Negociación, factor CU31 Persuasión.
Para encontrarlas: en `/opciones-respuesta`, Nombre `cu31` → **Buscar**.

## Casos de prueba

### Flujo principal

#### CP-31-01 · Baja de una opción sin uso
1. Seleccionar **CU31_SIN_USO** → **Eliminar**.

**Esperado:** diálogo "Dar de baja Opción de Respuesta" que primero muestra "Verificando si la
opción de respuesta está en uso…" y después "Los datos de la opción de respuesta CU31_SIN_USO serán
eliminados del sistema." con **Cancelar** y **Eliminar**.

2. **Eliminar**.

**Esperado:** toast "Opción de respuesta eliminada – Los datos de la opción de respuesta
CU31_SIN_USO han sido eliminados del sistema." y deja de figurar. En la base:
```sql
SELECT nombre, eliminada FROM opcion_respuesta WHERE nombre LIKE 'CU31%' ORDER BY nombre;
SELECT accion, entidad, detalle FROM registro_auditoria ORDER BY id DESC LIMIT 1;
```
`CU31_SIN_USO` queda con `eliminada = TRUE` y hay un registro `BAJA` / `OPCION_RESPUESTA`.

#### CP-31-02 · Solo cuentan las preguntas activas
1. Seleccionar **CU31_USO_ELIMINADO** → **Eliminar** → **Eliminar**.

**Esperado:** se elimina como en CP-31-01, aunque una pregunta dada de baja la usa.

### Rama: la opción está en uso

#### CP-31-03 · Opción usada por una pregunta activa
1. Seleccionar **CU31_EN_USO** → **Eliminar**.

**Esperado:** diálogo "No se puede eliminar la opción de respuesta" con el aviso "La opción de
respuesta está en uso": "La opción de respuesta CU31_EN_USO está siendo usada en la base de datos y
no puede eliminarse." y el botón **Aceptar**. Después de **Aceptar**, la opción sigue en la grilla y en la
base `eliminada = FALSE`.

### Rama Cancelar

#### CP-31-04 · Cancelar la baja
1. Seleccionar **CU31_PARA_CANCELAR** → **Eliminar** → **Cancelar**.

**Esperado:** se cierra el diálogo y la opción sigue activa.

### Otros

#### CP-31-05 · El nombre se puede reutilizar después de la baja
1. Después de CP-31-01, dar de alta una opción `CU31_SIN_USO` con ítems `SÍ` / `NO`.

**Esperado:** alta exitosa (la unicidad del nombre solo aplica a las opciones activas).
