# CU 023 – Dar de baja pregunta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas` → seleccionar → **Eliminar** → página `/preguntas/{id}/baja` ("Dar de baja pregunta")
- **API:** `GET /api/preguntas/{id}`, `DELETE /api/preguntas/{id}`
- **Implementación:** completa: baja lógica y registro de auditoría.

## Datos del seed para este CU

Competencia CU23 Responsabilidad → factor CU23 Puntualidad, con **exactamente 2** preguntas activas:

| Pregunta | Enunciado | Uso |
|----------|-----------|-----|
| **CU23 Pregunta a eliminar** | ¿Llegás puntual a las reuniones? | Se da de baja. |
| CU23 Pregunta a conservar | ¿Avisás con anticipación cuando no podés asistir? | Ramas de cancelación. |

Candidato **2301 Hidalgo, Marcos** (DNI `32300001`): solo para abrir el asistente de evaluación en
CP-23-00 y CP-23-02. No se genera ningún cuestionario.

El puesto **CU23 Puesto de verificación** requiere solo esa competencia. Con 2 preguntas activas
es evaluable. Después de la baja, el factor queda con 1 pregunta y el puesto deja de ser evaluable
(sirve para ver el efecto de la baja en el CU 025).

Para encontrarlas: en `/preguntas`, Nombre `cu23` → **Buscar**.

## Casos de prueba

### Antes de empezar

#### CP-23-00 · El puesto es evaluable
1. **Evaluaciones** → buscar Apellido `hidalgo` → tildar **Hidalgo, Marcos** → **Agregar** →
   **Siguiente** → elegir **CU23 Puesto de verificación**.

**Esperado:** se muestran sus **Competencias requeridas** y no aparece el diálogo "Competencias que
no pueden ser evaluadas". Salir con **Volver** y **Salir** sin generar nada.

### Flujo principal

#### CP-23-01 · Baja exitosa
1. Seleccionar **CU23 Pregunta a eliminar** → **Eliminar**.

**Esperado:** página "Dar de baja pregunta" con Competencia, Factor, Nombre, Enunciado, Descripción,
Estado, Opción de Respuesta y la grilla **Ponderación por ítem**, todo en solo lectura. Botones
**Cancelar** y **Confirmar baja**, y **Volver al listado** arriba.

2. **Confirmar baja**.

**Esperado:** diálogo "Dar de baja pregunta" con "¿Está seguro que desea dar de baja esta
pregunta?" y los botones **No** y **Sí**.

3. **Sí**.

**Esperado:** toast "La pregunta ha sido dada de baja exitosamente.", vuelta a `/preguntas` y la
pregunta ya no se lista. En la base:
```sql
SELECT nombre, eliminada FROM pregunta WHERE nombre LIKE 'CU23%';
SELECT accion, entidad, detalle FROM registro_auditoria ORDER BY id DESC LIMIT 1;
```
La pregunta queda con `eliminada = TRUE` y hay un registro `BAJA` / `PREGUNTA` con el detalle
"Baja lógica de la pregunta CU23 Pregunta a eliminar".

#### CP-23-02 · Efecto en la evaluación de candidatos
1. Repetir CP-23-00.

**Esperado:** ahora aparece "Competencias que no pueden ser evaluadas" con CU23 Responsabilidad
(su único factor tiene 1 pregunta activa). **Aceptar** vuelve al inicio (`/`).

### Ramas de cancelación (con CU23 Pregunta a conservar)

#### CP-23-03 · Responder No a la confirmación
1. Seleccionar **CU23 Pregunta a conservar** → **Eliminar** → **Confirmar baja** → **No**.

**Esperado:** se cierra el diálogo, se sigue en la página de baja y la pregunta sigue activa.

#### CP-23-04 · Cancelar la operación
1. En la misma página, presionar **Cancelar**.

**Esperado:** diálogo "Cancelar operación" con "¿Desea cancelar la operación y regresar a la
pantalla anterior?". **No** lo cierra; **Sí** vuelve a `/preguntas`. La pregunta sigue activa.

### Otros

#### CP-23-05 · Pregunta ya eliminada
1. Después de CP-23-01, obtener su id:
```sql
SELECT id FROM pregunta WHERE nombre = 'CU23 Pregunta a eliminar';
```
2. Abrir `http://localhost:3000/preguntas/<id>/baja`.

**Esperado:** la página muestra "La pregunta con ID <id> se encuentra eliminada." y el botón
**Volver al listado**. Lo mismo devuelve `DELETE /api/preguntas/<id>`.

#### CP-23-06 · Los cuestionarios ya generados no cambian
**Esperado:** la baja no altera los modelos congelados de evaluaciones anteriores (las preguntas
del cuestionario se guardan como copia).

## Diferencias con el enunciado

- La baja se confirma en una página propia que muestra la pregunta en solo lectura, con un
  segundo diálogo de confirmación.
