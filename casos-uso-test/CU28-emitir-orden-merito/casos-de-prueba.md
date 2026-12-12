# CU 028 – Emitir orden de mérito: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/orden-merito`
- **API:** `GET /api/evaluaciones` (evaluaciones con puesto, empresa, candidatos y completos), `GET /api/evaluaciones/{evaluacionId}/orden-merito`
- **Implementación:** completa. El puesto se busca entre los que tienen evaluaciones (combo
  Puesto y campo Empresa) y el orden se emite para **una** evaluación a la vez.

## Datos del seed para este CU

Puesto **CU28 Jefe de Operaciones** (`C28-PUE-01`, Logística CU28 S.A.). Competencias requeridas:
**CU28 Gestión operativa (mínimo 7)** y **CU28 Liderazgo de equipos (mínimo 6)**.

La columna **ID Candidato** muestra el id interno del candidato (no el n.º de candidato); con el
seed recién cargado, los candidatos 2801 a 2810 tienen los ids 33 a 42.

### Evaluación A (#4, hace 10 días): todos los casos del reporte

| Candidato (ID) | Estado | Gestión operativa | Liderazgo | Total | Resultado esperado |
|----------------|--------|-------------------|-----------|-------|--------------------|
| 2801 Quiroga, Andrés (33) | COMPLETO | 9.50 | 8.50 | 9.00 | Cumple, **#1** |
| 2802 Ramos, Beatriz (34) | COMPLETO | 8.00 | 8.00 | 8.00 | Cumple, **#2** (empata con Sosa; va antes por apellido) |
| 2803 Sosa, Carlos (35) | COMPLETO | 7.00 | 9.00 | 8.00 | Cumple, **#3** |
| 2804 Torres, Daniela (36) | COMPLETO | **5.50** | 9.00 | 7.25 | **No cumple** (5.50 < 7) |
| 2805 Ulloa, Esteban (37) | ACTIVO | — | — | — | Pendiente |
| 2806 Vega, Florencia (38) | EN_PROCESO | — | — | — | Pendiente |
| 2807 Wagner, Gabriel (39) | INCOMPLETO (3 accesos) | — | — | — | No cumple |
| 2808 Zapata, Hilda (40) | SIN_CONTESTAR | — | — | — | No cumple |

### Evaluación B (#5, hace 30 días): otra evaluación del mismo puesto

| Candidato (ID) | Estado | Gestión operativa | Liderazgo | Total | Resultado esperado |
|----------------|--------|-------------------|-----------|-------|--------------------|
| 2810 Bravo, Josefina (42) | COMPLETO | 8.00 | 9.00 | 8.50 | Cumple, **#1** |
| 2809 Aguirre, Ignacio (41) | COMPLETO | 7.00 | **5.00** | 6.00 | No cumple (5.00 < 6) |

> Las evaluaciones #1 a #3 son de los CU 01, 25 y 26. Este CU solo usa la #4 y la #5. Ningún paso
> de este CU cambia datos.

## Casos de prueba

### Flujo principal

#### CP-28-01 · Abrir la pantalla (pasos 1 a 3)
1. En el menú, ir a **Orden de mérito**.

**Esperado:** botones **Imprimir reporte** (deshabilitado) y **Salir**, combo **Puesto** ("Todos
los puestos", con un nombre por puesto que tiene evaluaciones), campo **Empresa** y botones
**Buscar** y **Actualizar**. Todavía no se muestra ninguna evaluación.

#### CP-28-02 · Buscar el puesto (paso 4)
1. Puesto `CU28 Jefe de Operaciones` → **Buscar**.

**Esperado:** "Evaluaciones encontradas (2)" con la tabla **Evaluación**, **Puesto**, **Empresa**,
**Fecha** y **Completos**: #4 (4/8) y #5 (2/2), cada una con el botón **Seleccionar**.

| Puesto | Empresa | Esperado |
|--------|---------|----------|
| Todos los puestos | `logistica` | Las dos evaluaciones de CU28 (contiene, sin distinguir acentos ni mayúsculas). |
| `CU28 Jefe de Operaciones` | `zzz` | "Evaluaciones encontradas (0)" y "No se encontraron evaluaciones para el puesto y la empresa ingresados." |

#### CP-28-03 · Emitir el orden de mérito de la evaluación #4 (pasos 5 a 7)
1. En la evaluación **#4**, presionar **Seleccionar**.

**Esperado:** el botón pasa a **Seleccionada**, aparece "Calculando orden de mérito…" y después:
- Resumen: **Total evaluados** 8, **Cumplen mínimos** 3, **No cumplen / pendientes** 5.
- Datos de la evaluación: **Función o puesto** "C28-PUE-01 — CU28 Jefe de Operaciones",
  **Empresa**, **Fecha de evaluación** y **Fecha de emisión**, y "Competencias y ponderaciones
  mínimas exigidas": CU28 Gestión operativa (Mín: 7,00) y CU28 Liderazgo de equipos (Mín: 6,00).
- Tabla **"Candidatos que cumplen todas las competencias mínimas"** (3 candidatos):

| Posición | Apellido | Nombre | Puntaje total |
|----------|----------|--------|---------------|
| #1 | Quiroga | Andrés | 9,00 |
| #2 | Ramos | Beatriz | 8,00 |
| #3 | Sosa | Carlos | 8,00 |

- Tabla **"Candidatos que no cumplen los mínimos o están pendientes"** (5 candidatos), sin
  posición ("—"): Torres (7,25) y después, sin puntaje ("—"), Ulloa, Vega, Wagner y Zapata.

#### CP-28-04 · Orden por puntaje, con desempate por apellido
**Esperado (con la #4):** las posiciones siguen el puntaje total **de mayor a menor**. Ramos y Sosa
empatan en 8,00 y se ordenan alfabéticamente (Ramos #2, Sosa #3).

#### CP-28-05 · Detalle por competencia
1. En la fila de Torres, presionar **Ver detalle**.

**Esperado:** se abre la tabla **Competencia**, **Puntaje obtenido**, **Esperado** y **Diferencia**:
CU28 Gestión operativa 5,50 / 7,00 / -1,50 y CU28 Liderazgo de equipos 9,00 / 6,00 / +3,00. El
botón pasa a **Ocultar detalle**. En Ulloa, el detalle muestra "—" en puntaje y diferencia.

#### CP-28-06 · Completo pero sin alcanzar un mínimo
**Esperado (con la #4):** Torres tiene 7,25 de total pero 5,50 en Gestión operativa (< 7): queda en
la tabla de **no cumplen**, sin posición (requerimiento: mostrar también a quienes no alcanzaron
los mínimos).

#### CP-28-07 · Cambiar de evaluación
1. En la evaluación **#5**, presionar **Seleccionar**.

**Esperado:** "cumplen": Bravo, Josefina (#1, 8,50). "No cumplen": Aguirre, Ignacio (6,00; en el
detalle, CU28 Liderazgo de equipos 5,00 con diferencia -1,00). No aparece ningún candidato de la #4.

### Filtros de mérito (sobre el orden emitido)

#### CP-28-08 · Filtrar por puntaje total o por competencia
Con la #4 emitida:

| Competencia | Ponderación mínima | Esperado |
|-------------|--------------------|----------|
| Puntaje total | `8` | Cumplen: Quiroga, Ramos y Sosa. No cumplen: "Ningún candidato de este grupo alcanza el filtro aplicado." |
| CU28 Gestión operativa | `9` | Cumplen: solo Quiroga. |
| Puntaje total | `9,5` | "Ningún candidato que cumple los mínimos alcanza el filtro aplicado." |
| Puntaje total | `abc` o `123` | "La ponderación mínima debe ser un número de hasta 2 dígitos." |

**Esperado adicional:** con un filtro aplicado aparece **Quitar filtros**, que restablece las tablas.
El resumen no cambia con los filtros.

### Pasos 8 y 9: imprimir

#### CP-28-09 · Imprimir el reporte
1. Con la #4 emitida, presionar **Imprimir reporte**.

**Esperado:** se abre el diálogo de impresión. En la vista previa no aparecen los filtros ni los
botones: se ven el título "Orden de mérito", los datos de la evaluación y una tabla por estado,
en este orden: "Cuestionarios en estado Completo (4)", "En proceso (1)", "Activo (1)",
"Incompleto (1)" y "Sin contestar (1)". Cada tabla tiene **Posición**, **ID Candidato**,
**Apellido**, **Nombre**, **Puntaje total**, **Fecha inicio**, **Fecha fin**, **Último ingreso** y
**Accesos** (Ramos: 2; Wagner: 3). Al cerrar el diálogo, toast "Reporte impreso – El reporte fue
impreso correctamente.".

#### CP-28-10 · Imprimir con filtros
1. Aplicar el filtro Puntaje total `8` e imprimir.

**Esperado:** el reporte dice "Reporte emitido con filtros de mérito aplicados." y solo incluye a
Quiroga, Ramos y Sosa.

#### CP-28-11 · Imprimir sin orden emitido
**Esperado:** **Imprimir reporte** está deshabilitado mientras no haya un orden emitido o mientras
se está cargando.

#### CP-28-12 · Actualizar
1. Con la #4 emitida, presionar **Actualizar**.

**Esperado:** se vuelven a consultar las evaluaciones y el orden de mérito de la #4, con los mismos resultados.

### Rama 6.A: no hay evaluaciones

#### CP-28-13 · No hay evaluaciones en el sistema
Esta rama necesita una base **sin evaluaciones**, así que no se prueba con el seed. En una base
aparte (por ejemplo, solo con `db/01-schema.sql` y los consultores), abrir la pantalla.

**Esperado:** "Sin evaluaciones disponibles – Todavía no hay evaluaciones generadas para emitir un
orden de mérito.", el combo Puesto dice "No hay evaluaciones registradas" y **Buscar** e
**Imprimir reporte** están deshabilitados.

#### CP-28-14 · Evaluación inexistente (API)
1. `GET /api/evaluaciones/9999/orden-merito` con el token del consultor.

**Esperado:** 404 "No se encontró la evaluación solicitada."

### Rama 2.A: salir

#### CP-28-15
1. Presionar **Salir**.

**Esperado:** vuelve al inicio (`/`).

### Errores

| ID | Prueba | Esperado |
|----|--------|----------|
| CP-28-16 | API caída al cargar la pantalla | "Error al consultar evaluaciones" con la opción de reintentar. |
| CP-28-17 | API caída al emitir | "No pudimos emitir el orden de mérito" con la opción de reintentar. |
| CP-28-18 | Sesión vencida o consultor inactivo | "La sesión no es válida o venció". |

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-28-19 | `Shift+Tab` retrocede un campo | El foco vuelve al control anterior. |
| CP-28-20 | Click y `Enter` tienen el mismo efecto | `Enter` sobre **Buscar**, **Seleccionar** o **Imprimir reporte** actúa igual que el click. |

## Diferencias con el enunciado

- **Pasos 2 a 4:** la búsqueda es por Puesto (combo con los puestos que tienen evaluaciones) y
  Empresa; no hay búsqueda por código.
- **Paso 6:** se emite para **una** evaluación a la vez. **No** existe la opción **TODAS** ni la
  selección de varias evaluaciones de un mismo puesto (la #4 y la #5 se ven por separado).
- **Paso 7 y observación (2):** en pantalla, el resto de los candidatos queda en una sola tabla sin
  columna de estado ni fechas. El agrupamiento por estado y las columnas Fecha inicio, Fecha fin,
  Último ingreso y Accesos están en el **reporte impreso**.
- **2.A:** el botón para terminar el CU se llama **Salir**.
- Se agregan los filtros de mérito y el detalle por competencia.
