# CU 028 – Emitir orden de mérito: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/orden-merito`
- **API:** `GET /api/evaluaciones` (evaluaciones con puesto y cantidad de completos), `GET /api/evaluaciones/{id}/orden-merito`
- **Implementación:** completa para el cálculo y la emisión. **La forma de elegir el puesto es
  distinta** (ver diferencias): se elige una evaluación de un desplegable.

## Datos del seed para este CU

Puesto **CU28 Jefe de Operaciones** (Logística CU28 S.A.). Competencias requeridas: **CU28 Gestión
operativa (mínimo 7)** y **CU28 Liderazgo de equipos (mínimo 6)**.

### Evaluación A (#4, hace 10 días): todos los casos del reporte

| Candidato | DNI | Estado | Gestión operativa | Liderazgo | Total | Resultado esperado |
|-----------|-----|--------|-------------------|-----------|-------|--------------------|
| 2801 Quiroga, Andrés | 32800001 | COMPLETO | 9.50 | 8.50 | 9.00 | Cumple, **#1** |
| 2802 Ramos, Beatriz | 32800002 | COMPLETO | 8.00 | 8.00 | 8.00 | Cumple, **#2** (empata con Sosa; va antes por apellido) |
| 2803 Sosa, Carlos | 32800003 | COMPLETO | 7.00 | 9.00 | 8.00 | Cumple, **#3** |
| 2804 Torres, Daniela | 32800004 | COMPLETO | **5.50** | 9.00 | 7.25 | **No cumple** (5.50 < 7), aunque su total supera a otros |
| 2805 Ulloa, Esteban | 32800005 | ACTIVO | — | — | — | Pendiente |
| 2806 Vega, Florencia | 32800006 | EN_PROCESO | — | — | — | Pendiente |
| 2807 Wagner, Gabriel | 32800007 | INCOMPLETO | — | — | — | No cumple |
| 2808 Zapata, Hilda | 32800008 | SIN_CONTESTAR | — | — | — | No cumple |

### Evaluación B (#5, hace 30 días): otra evaluación del mismo puesto

| Candidato | Estado | Gestión operativa | Liderazgo | Total | Resultado esperado |
|-----------|--------|-------------------|-----------|-------|--------------------|
| 2810 Bravo, Josefina | COMPLETO | 8.00 | 9.00 | 8.50 | Cumple, **#1** |
| 2809 Aguirre, Ignacio | COMPLETO | 7.00 | **5.00** | 6.00 | No cumple (5.00 < 6) |

> El desplegable también muestra las evaluaciones de los CU 01, 25 y 26 (#1 a #3). Este CU solo usa
> la #4 y la #5. Ningún paso de este CU cambia datos.

## Casos de prueba

### Flujo principal

#### CP-28-01 · Emitir el orden de mérito de una evaluación (pasos 1 a 7)
1. En el menú, ir a **Orden de mérito** (paso 1).

**Esperado (pasos 2 a 4):** un desplegable **Evaluación / Función o puesto** con una opción por
evaluación, por ejemplo "#4 — CU28 Jefe de Operaciones (Logística CU28 S.A.) · 4/8 completos ·
<fecha>" y "#5 — CU28 Jefe de Operaciones (Logística CU28 S.A.) · 2/2 completos · <fecha>". Botones
**Actualizar** e **Imprimir orden de mérito**.

2. Elegir la evaluación **#4** (pasos 5 y 6).

**Esperado (paso 7):**
- Encabezado con el puesto, la empresa, la fecha y las **competencias requeridas con su mínimo**
  (CU28 Gestión operativa 7, CU28 Liderazgo de equipos 6).
- Tabla **"Candidatos que cumplen todas las competencias mínimas"**, en este orden:

| Posición | Candidato | Puntaje total |
|----------|-----------|---------------|
| #1 | Quiroga, Andrés | 9.00 |
| #2 | Ramos, Beatriz | 8.00 |
| #3 | Sosa, Carlos | 8.00 |

  Cada fila con documento (DNI y número), estado Completo y el detalle por competencia marcado como aprobado.
- Tabla **"Candidatos que no cumplen los mínimos o están pendientes"**: Torres, Daniela (Completo,
  7.25, con CU28 Gestión operativa 5.50 marcada como **no aprobada**) y después, sin puntaje ni
  posición, Ulloa (Activo), Vega (En proceso), Wagner (Incompleto) y Zapata (Sin contestar).
- Por candidato, la columna **Último ingreso**.

#### CP-28-02 · Orden por puntaje, con desempate por apellido
**Esperado (con la #4):** las posiciones siguen el puntaje total **de mayor a menor**. Ramos y Sosa
empatan en 8.00 y se ordenan alfabéticamente (Ramos #2, Sosa #3).

#### CP-28-03 · Completo pero sin alcanzar un mínimo
**Esperado (con la #4):** Torres tiene 7.25 de total, más que el mínimo de cada competencia en
promedio, pero 5.50 en Gestión operativa (< 7): queda en la tabla de **no cumplen**, sin posición
(requerimiento: mostrar también a quienes no alcanzaron los mínimos).

#### CP-28-04 · El resto agrupado por estado
**Esperado según el enunciado:** los que no están en el orden de mérito aparecen **agrupados por
estado**. **Verificar** con la #4 que la columna Estado distinga Activo, En proceso, Incompleto y Sin
contestar. Hoy se ordenan por cumplimiento, puntaje y apellido, no por grupo de estado.

#### CP-28-05 · Cambiar de evaluación
1. Elegir la evaluación **#5**.

**Esperado:** "cumplen": Bravo, Josefina (#1, 8.50). "No cumplen": Aguirre, Ignacio (Completo, 6.00,
CU28 Liderazgo de equipos 5.00 no aprobada). No aparece ningún candidato de la #4.

#### CP-28-06 · Pasos 8 y 9: imprimir
1. Con la #4 emitida, presionar **Imprimir orden de mérito**.

**Esperado:** se abre el diálogo de impresión. En la vista previa **no** aparecen el selector ni
los botones, solo el encabezado y las tablas.

#### CP-28-07 · Imprimir sin orden emitido
**Esperado:** **Imprimir orden de mérito** está deshabilitado mientras no haya un orden emitido o
mientras se está cargando.

#### CP-28-08 · Actualizar
1. Con la #4 emitida, presionar **Actualizar**.

**Esperado:** se vuelven a consultar las evaluaciones y el orden de mérito, con los mismos resultados.

### Rama 6.A: no hay evaluaciones

#### CP-28-09 · No hay evaluaciones en el sistema
Esta rama necesita una base **sin evaluaciones**, así que no se prueba con el seed. En una base
aparte (por ejemplo, solo con `db/01-schema.sql` y los consultores), abrir la pantalla.

**Esperado:** "Sin evaluaciones disponibles – Todavía no hay evaluaciones generadas para emitir un
orden de mérito.", el desplegable dice "No hay evaluaciones registradas" y **Imprimir** está deshabilitado.

#### CP-28-10 · Evaluación inexistente (API)
1. `GET /api/evaluaciones/9999/orden-merito`.

**Esperado:** 404 "No se encontró la evaluación solicitada."

### Rama 2.A: Cancelar

#### CP-28-11
**Esperado según el enunciado:** botón **Cancelar** que termina el CU.
**Resultado actual:** no hay botón Cancelar; se sale navegando a otra sección. Registrar como desvío.

### Observación (2): datos adicionales

#### CP-28-12
**Esperado según el enunciado:**
- Completos: Fecha de inicio, Fecha de fin y Cantidad de accesos (por ejemplo, Ramos: 2 accesos).
- Incompletos: Fecha de inicio, Último ingreso y Cantidad de accesos (Wagner: 3 accesos).

**Resultado actual:** la tabla muestra solo **Último ingreso**. La API sí devuelve `fechaInicio`,
`fechaFin` y `cantidadAccesos` (verificar en la respuesta de `/api/evaluaciones/4/orden-merito`).
Registrar como desvío de interfaz.

### Errores

| ID | Prueba | Esperado |
|----|--------|----------|
| CP-28-13 | API caída al cargar la pantalla | "Error al consultar evaluaciones" con la opción de reintentar. |
| CP-28-14 | API caída al emitir | "No pudimos emitir el orden de mérito" con **Actualizar** para reintentar. |
| CP-28-15 | Sesión vencida o consultor inactivo | "La sesión no es válida o venció". |

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-28-16 | `Shift+Tab` retrocede un campo | El foco vuelve al control anterior. |
| CP-28-17 | Click y `Enter` tienen el mismo efecto | `Enter` sobre **Imprimir** o **Actualizar** actúa igual que el click. |

## Diferencias con el enunciado

- **Pasos 2 a 4:** no hay búsqueda por Código, Nombre del puesto y Empresa con grilla de puestos.
  Se elige la evaluación desde un desplegable que ya muestra puesto, empresa, candidatos y completos.
- **Paso 6:** se emite para **una** evaluación a la vez. **No** existe la opción **TODAS** ni la
  selección de varias evaluaciones de un mismo puesto (la #4 y la #5 se ven por separado).
- **2.A:** no hay botón Cancelar.
- **Observación (2):** faltan Fecha de inicio, Fecha de fin y Cantidad de accesos en la tabla.
- **Paso 7 ("agrupar por estado"):** el resto de los candidatos queda en una sola tabla con la columna Estado.
