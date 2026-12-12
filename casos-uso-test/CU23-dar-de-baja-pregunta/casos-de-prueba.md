# CU 023 – Dar de baja pregunta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas` → seleccionar → **Eliminar** (diálogo "Dar de baja pregunta")
- **API:** `DELETE /api/preguntas/{id}`
- **Implementación:** completa: baja lógica y registro de auditoría.

## Datos del seed para este CU

Competencia CU23 Responsabilidad → factor CU23 Puntualidad, con **exactamente 2** preguntas activas:

| Pregunta | Enunciado | Uso |
|----------|-----------|-----|
| **CU23 Pregunta a eliminar** | ¿Llegás puntual a las reuniones? | Se da de baja. |
| CU23 Pregunta a conservar | ¿Avisás con anticipación cuando no podés asistir? | Rama Cancelar. |

Candidato **2301 Hidalgo, Marcos** (DNI `32300001`): solo para abrir el asistente de evaluación en
CP-23-00 y CP-23-02. No se genera ningún cuestionario.

El puesto **CU23 Puesto de verificación** requiere solo esa competencia. Con 2 preguntas activas
es evaluable. Después de la baja, el factor queda con 1 pregunta y el puesto deja de ser evaluable
(sirve para ver el efecto de la baja en el CU 025).

Para encontrarlas: en `/preguntas`, Nombre `cu23` → **Buscar**.

## Casos de prueba

### Antes de empezar

#### CP-23-00 · El puesto es evaluable
1. **Evaluaciones** → buscar Apellido `hidalgo` → agregar **2301 Hidalgo, Marcos** (candidato
   propio de este CU, sin cuestionarios) → **Siguiente** → elegir **CU23 Puesto de verificación**.

**Esperado:** no aparece el diálogo "Competencias que no pueden ser evaluadas". Salir con
**Cancelar** sin generar nada.

### Flujo principal

#### CP-23-01 · Baja exitosa
1. Seleccionar **CU23 Pregunta a eliminar** → **Eliminar**.

**Esperado:** "Dar de baja pregunta" con "¿Está seguro que desea dar de baja esta pregunta? CU23
Pregunta a eliminar" y los botones **No** y **Sí, dar de baja**.

2. **Sí, dar de baja**.

**Esperado:** toast "La pregunta ha sido dada de baja exitosamente." y la pregunta ya no se lista.
En la base:
```sql
SELECT nombre, eliminada FROM pregunta WHERE nombre LIKE 'CU23%';
SELECT accion, entidad, detalle FROM registro_auditoria ORDER BY id DESC LIMIT 1;
```
La pregunta queda con `eliminada = TRUE` y hay un registro `BAJA` / `PREGUNTA` con el detalle
"Baja lógica de la pregunta CU23 Pregunta a eliminar".

#### CP-23-02 · Efecto en la evaluación de candidatos
1. Repetir CP-23-00.

**Esperado:** ahora aparece "Competencias que no pueden ser evaluadas" con CU23 Responsabilidad
(su único factor tiene 1 pregunta). **Aceptar** limpia la selección del puesto.

### Rama Cancelar

#### CP-23-03 · Responder No
1. Seleccionar **CU23 Pregunta a conservar** → **Eliminar** → **No**.

**Esperado:** se cierra el diálogo y la pregunta sigue activa.

### Otros

#### CP-23-04 · Pregunta ya eliminada (API)
1. Con el id de CU23 Pregunta a eliminar (ya dada de baja en CP-23-01):
```sql
SELECT id FROM pregunta WHERE nombre = 'CU23 Pregunta a eliminar';
```
```http
DELETE /api/preguntas/<id>
```
**Esperado:** "La pregunta con ID <id> se encuentra eliminada."

#### CP-23-05 · Los cuestionarios ya generados no cambian
**Esperado:** la baja no altera los modelos congelados de evaluaciones anteriores (las preguntas
del cuestionario se guardan como copia).
