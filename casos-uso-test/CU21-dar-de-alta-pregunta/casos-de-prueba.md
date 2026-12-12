# CU 021 – Dar de alta pregunta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas` → **Nueva pregunta** (diálogo)
- **API:** `POST /api/preguntas`, `GET /api/factores`, `GET /api/opciones-respuesta`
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
1. **Nueva pregunta**. Verificar los campos Competencia/Factor, **Nombre**, **Enunciado**,
   **Descripción**, **Opción de respuesta** y la grilla de ponderaciones.
2. Competencia `CU21 Orientación a resultados`, Factor `CU21 Iniciativa`, Nombre `CU21 PROPONE MEJORAS`,
   Enunciado `¿PROPONÉS MEJORAS SIN QUE TE LO PIDAN?`.
3. Opción `CU21_VF`.

**Esperado:** la grilla muestra los ítems Verdadero y Falso para ponderar.

4. Ponderaciones Verdadero `10`, Falso `0` → guardar.

**Esperado:** toast "Pregunta registrada correctamente." y la pregunta queda en la grilla. En la base:
```sql
SELECT p.nombre, io.descripcion, pio.ponderacion FROM pregunta p
JOIN pregunta_item_opcion pio ON pio.pregunta_id = p.id JOIN item_opcion io ON io.id = pio.item_opcion_id
WHERE p.nombre = 'CU21 PROPONE MEJORAS' ORDER BY io.orden;
```

#### CP-21-02 · Alta con escala y ponderaciones decimales
1. Factor `CU21 Honestidad`, Nombre `CU21 ADMITE ERRORES`, Enunciado `¿ADMITÍS TUS ERRORES?`,
   Opción `CU21_ESCALA` con `0`, `1`, `2`, `3`, `4` (suma 10).

**Esperado:** alta exitosa.

#### CP-21-03 · El mismo nombre en otro factor sí se permite
1. Factor `CU21 Iniciativa`, Nombre `CU21 Pregunta existente`, Enunciado `¿TOMÁS LA INICIATIVA?`, `CU21_VF` 10/0.

**Esperado:** alta exitosa (la unicidad es por factor).

### Faltan datos

#### CP-21-04 · Todo vacío
1. Guardar sin completar nada.

**Esperado:** toast "Revisá los datos de la pregunta" con "Debe seleccionar un factor.", "El nombre
es obligatorio.", "El enunciado es obligatorio." y "Debe seleccionar una opción de respuesta.".

### Ponderaciones

#### CP-21-05 · La suma debe ser exactamente 10
| Opción | Ponderaciones | Esperado |
|--------|---------------|----------|
| `CU21_VF` | 6 / 3 | "La sumatoria de puntajes no es exactamente 10. (actual: 9)" |
| `CU21_ESCALA` | 2 / 2 / 2 / 2 / 3 | "La sumatoria de puntajes no es exactamente 10. (actual: 11)" |
| `CU21_VF` | 11 / -1 | "La ponderación de "Falso" debe ser un número mayor o igual a 0." |

### Duplicados en el factor

#### CP-21-06 · Nombre repetido
1. Factor `CU21 Cumplimiento de metas`, Nombre `CU21 Pregunta existente`, otro enunciado.

**Esperado:** "Ya existe una pregunta con ese nombre para este factor."

#### CP-21-07 · Enunciado repetido
1. Factor `CU21 Cumplimiento de metas`, Nombre `CU21 OTRA`, Enunciado
   `¿Cumplís los objetivos asignados en tiempo y forma?`.

**Esperado:** "Ya existe una pregunta con ese enunciado para este factor."

### Otros

#### CP-21-08 · Factor eliminado (API)
1. Dar de baja el factor CU21 Honestidad desde **Factores** (o usar el id de un factor eliminado) y llamar:
```http
POST /api/preguntas
{ "factorId": <id>, "opcionRespuestaId": <id de CU21_VF>, "nombre": "CU21 X", "enunciado": "¿X?",
  "ponderaciones": [ ... ] }
```
**Esperado:** "No se pueden agregar preguntas a un factor eliminado."
*(Este caso cambia el estado de CU21 Honestidad: hacerlo al final.)*

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-21-09 | Longitudes | Nombre > 50 o enunciado > 255 caracteres: se rechaza con el mensaje del campo. |
| CP-21-10 | Literales en mayúsculas | Escribir en minúsculas y **verificar** cómo se guarda. |
| CP-21-11 | Cancelar | Cargar datos → **Cancelar**: no se crea. |
| CP-21-12 | "Generar con IA" (CU 033) | No existe el botón. |

## Diferencias con el enunciado

- No pregunta "¿Desea cargar otra?": muestra un toast y cierra el diálogo.
- No está el botón "Generar con IA".
