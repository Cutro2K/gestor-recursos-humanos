# CU 021 – Dar de alta pregunta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas` → **Nueva pregunta** → página `/preguntas/nueva` ("Nueva Pregunta")
- **API:** `POST /api/preguntas`, `GET /api/competencias`, `GET /api/factores/competencia/{competenciaId}`, `GET /api/opciones-respuesta`, `GET /api/opciones-respuesta/{id}`
- **Implementación:** completa, **sin** el botón "Generar con IA" (CU 033).

## Datos del seed para este CU

| Competencia | Factor | Preguntas existentes |
|-------------|--------|----------------------|
| CU21 Orientación a resultados | CU21 Cumplimiento de metas | CU21 Pregunta existente: "¿Cumplís los objetivos asignados en tiempo y forma?" |
| CU21 Orientación a resultados | CU21 Iniciativa | — |
| CU21 Integridad | CU21 Honestidad | — |

| Opción de respuesta | Ítems (en orden) |
|---------------------|------------------|
| `CU21_VF` | Verdadero, Falso |
| `CU21_ESCALA` | Malo, Regular, Bueno, Muy bueno, Excelente |

Cada alta exitosa crea una pregunta: cambiar el nombre en cada intento o recargar el seed.

## Casos de prueba

### Flujo principal

#### CP-21-01 · Alta exitosa con Verdadero/Falso (pasos 1 a 5)
1. En `/preguntas`, presionar **Nueva pregunta**.

**Esperado:** página "Nueva Pregunta" con **Competencia \***, **Factor \*** (deshabilitado hasta
elegir competencia), **Nombre \***, **Enunciado \***, **Descripción**, **Estado \*** (Activa por
defecto), **Opción de Respuesta \*** y los botones **Volver al listado**, **Cancelar** y
**Guardar pregunta**.

2. Competencia `CU21 Orientación a resultados`, Factor `CU21 Iniciativa`, Nombre
   `CU21 Propone mejoras`, Enunciado `¿Proponés mejoras sin que te lo pidan?`.
3. Opción de Respuesta `CU21_VF`.

**Esperado:** aparece la grilla **Ponderación por ítem \*** (columnas Orden, Opción y Puntaje
(≥ 0)) con Verdadero y Falso, y el indicador "Total de puntajes 0 / 10".

4. Puntajes Verdadero `10`, Falso `0` (el total pasa a "10 / 10") → **Guardar pregunta**.

**Esperado:** diálogo "Pregunta creada" con "La pregunta se ha creado correctamente. ¿Desea cargar
otra?" y los botones **No** y **Sí**. Los textos se guardan tal como se escribieron. En la base:
```sql
SELECT p.nombre, io.descripcion, pio.ponderacion FROM pregunta p
JOIN pregunta_item_opcion pio ON pio.pregunta_id = p.id JOIN item_opcion io ON io.id = pio.item_opcion_id
WHERE p.nombre = 'CU21 Propone mejoras' ORDER BY io.orden;
```

5. **No**.

**Esperado:** vuelve a `/preguntas`.

#### CP-21-02 · "Sí" a cargar otra
1. Alta de Factor `CU21 Honestidad`, Nombre `CU21 Admite errores`, Enunciado `¿Admitís tus errores?`,
   Opción `CU21_ESCALA` con `0`, `1`, `2`, `3`, `4` (suma 10, el total queda en verde). Responder **Sí**.

**Esperado:** el diálogo se cierra y el formulario queda vacío para cargar otra.

#### CP-21-03 · El mismo nombre en otro factor sí se permite
1. Factor `CU21 Iniciativa`, Nombre `CU21 Pregunta existente`, Enunciado `¿Tomás la iniciativa?`, `CU21_VF` 10/0.

**Esperado:** alta exitosa (la unicidad es por factor).

#### CP-21-04 · Alta de una pregunta inactiva
1. Factor `CU21 Iniciativa`, Nombre `CU21 Inactiva`, Enunciado `¿Esta pregunta nace inactiva?`,
   Estado **Inactiva**, `CU21_VF` 10/0.

**Esperado:** alta exitosa. En `/preguntas`, buscar `cu21 inactiva`: figura con Estado "Inactiva".

### Faltan datos

#### CP-21-05 · Obligatorios vacíos
1. Presionar **Guardar pregunta** sin completar nada.

**Esperado:** el navegador marca el primer campo obligatorio vacío (Competencia) con su aviso
nativo ("Completa este campo" o "Selecciona un elemento de la lista") y no se llama a la API.

#### CP-21-06 · Nombre con solo espacios
1. Completar todo como en CP-21-01 pero con Nombre `   ` (tres espacios).

**Esperado:** toast "Campos vacíos" con "El nombre es obligatorio.".

### Ponderaciones

#### CP-21-07 · La suma debe ser exactamente 10
| Opción | Puntajes | Esperado |
|--------|----------|----------|
| `CU21_VF` | 6 / 3 | Toast "La sumatoria de puntajes no es exactamente 10" con "La sumatoria de puntajes no es exactamente 10. (actual: 9)". |
| `CU21_ESCALA` | 2 / 2 / 2 / 2 / 3 | El mismo toast, con "(actual: 11)". |
| `CU21_VF` | 11 / -1 | El navegador rechaza el `-1` con su aviso nativo de valor mínimo (el campo tiene mínimo 0). |
| `CU21_VF` | 10 / vacío | El navegador marca el puntaje vacío como obligatorio. |

### Duplicados en el factor

#### CP-21-08 · Nombre repetido
1. Factor `CU21 Cumplimiento de metas`, Nombre `CU21 Pregunta existente`, otro enunciado.

**Esperado:** toast "Pregunta duplicada" con "Ya existe una pregunta con ese nombre para este factor.".
También se detecta si cambian mayúsculas (`cu21 pregunta existente`).

#### CP-21-09 · Enunciado repetido
1. Factor `CU21 Cumplimiento de metas`, Nombre `CU21 Otra`, Enunciado
   `¿Cumplís los objetivos asignados en tiempo y forma?`.

**Esperado:** toast "Pregunta duplicada" con "Ya existe una pregunta con ese enunciado para este factor.".

### Otros

#### CP-21-10 · Factor eliminado (API)
1. Dar de baja el factor CU21 Honestidad desde **Factores** y llamar con el token del consultor:
```http
POST /api/preguntas
{ "factorId": <id>, "opcionRespuestaId": <id de CU21_VF>, "nombre": "CU21 X", "enunciado": "¿X?",
  "ponderaciones": [ { "itemOpcionId": <id Verdadero>, "ponderacion": 10 }, { "itemOpcionId": <id Falso>, "ponderacion": 0 } ] }
```
**Esperado:** "No se pueden agregar preguntas a un factor eliminado."
*(Este caso cambia el estado de CU21 Honestidad: hacerlo al final.)*

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-21-11 | Longitudes | Nombre, Enunciado y Descripción no aceptan más de 50, 255 y 200 caracteres. |
| CP-21-12 | Literales | Los textos se guardan tal como se escriben (no se pasan a mayúsculas). |
| CP-21-13 | Cancelar | Cargar datos → **Cancelar** (o **Volver al listado**): vuelve a `/preguntas` y no se crea nada. |
| CP-21-14 | "Generar con IA" (CU 033) | No existe el botón. |

## Diferencias con el enunciado

- El alta es una página propia, no un diálogo sobre la gestión.
- Los campos vacíos los detecta primero la validación nativa del navegador.
- No está el botón "Generar con IA".
