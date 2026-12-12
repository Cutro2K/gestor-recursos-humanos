# CU 020 – Gestionar preguntas: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas`
- **API:** `GET /api/preguntas` (filtros competencia, factor, nombre, estado), `GET /api/competencias`, `GET /api/factores`
- **Implementación:** completa.

## Datos del seed para este CU

Opciones de respuesta: `CU20_VF` (Verdadero/Falso) y `CU20_ESCALA` (5 niveles).

| Competencia | Factor | Preguntas |
|-------------|--------|-----------|
| CU20 Trabajo en equipo | CU20 Colaboración | CU20 Ayuda a compañeros, CU20 Comparte información |
| CU20 Trabajo en equipo | CU20 Comunicación grupal | CU20 Reuniones efectivas (`CU20_ESCALA`), CU20 Relleno 01 … CU20 Relleno 07 |
| CU20 Adaptabilidad | CU20 Flexibilidad | CU20 Cambios de prioridad, **CU20 Pregunta a modificar**, **CU20 Pregunta a eliminar**, CU20 Pregunta inactiva (`activa = false`) |

En total 14 preguntas CU20: 13 activas y 1 inactiva. Las "Relleno" existen para que la grilla
(10 filas por página) tenga más de una página.

## Casos de prueba

### Flujo principal: búsqueda

#### CP-20-01 · Abrir la pantalla (pasos 1 y 2)
1. En el menú, ir a **Preguntas**.

**Esperado:** filtros **Competencia** ("Todas"), **Factor** ("Todos"), **Nombre** y **Estado**,
y el botón **Nueva pregunta**.

#### CP-20-02 · Buscar por nombre (pasos 3 y 4)
1. Nombre `cu20` → **Buscar**.

**Esperado:** columnas **Sel**, **Nombre**, **Enunciado**, **Competencia**, **Factor**, **Opción
de Respuesta** y **Estado**. Se ven 10 filas en la "Página 1" y **Siguiente** está habilitado.

#### CP-20-03 · Paginación
1. Con la búsqueda de CP-20-02, presionar **Siguiente** y después **Anterior**.

**Esperado:** "Página 2" con las filas restantes (4 si el filtro Estado incluye inactivas, 3 si
solo muestra activas). **Anterior** vuelve a la página 1.

#### CP-20-04 · Filtrar por competencia y factor
| Competencia | Factor | Esperado |
|-------------|--------|----------|
| `CU20 Trabajo en equipo` | Todos | 10 preguntas (Colaboración y Comunicación grupal). |
| `CU20 Trabajo en equipo` | `CU20 Colaboración` | CU20 Ayuda a compañeros y CU20 Comparte información. |
| `CU20 Adaptabilidad` | `CU20 Flexibilidad` | Las preguntas de Flexibilidad. |

**Esperado adicional:** al elegir una competencia, el combo Factor solo ofrece sus factores.

#### CP-20-05 · Filtrar por estado
| Competencia | Estado | Esperado |
|-------------|--------|----------|
| `CU20 Adaptabilidad` | Activas | Cambios de prioridad, Pregunta a modificar y Pregunta a eliminar. |
| `CU20 Adaptabilidad` | Inactivas | Solo CU20 Pregunta inactiva. |

#### CP-20-06 · Requerimiento: criterio "contiene"
1. Nombre `relleno`.

**Esperado:** las 7 preguntas CU20 Relleno (texto intermedio, sin distinguir mayúsculas).

#### CP-20-07 · Sin coincidencias
1. Nombre `cu20 zzz`.

**Esperado:** grilla vacía con el mensaje de sin resultados.

### Rama 3.A: Nueva pregunta

#### CP-20-08 · Nueva → CU 021 → la grilla se actualiza
1. **Nueva pregunta**: Factor `CU20 Colaboración`, Nombre `CU20 PIDE AYUDA`, Enunciado
   `¿PEDÍS AYUDA CUANDO LA NECESITÁS?`, Opción `CU20_VF` con ponderaciones `10` y `0` → guardar.
2. Buscar Nombre `pide ayuda`.

**Esperado:** toast "Pregunta registrada correctamente." y la pregunta nueva aparece en la grilla.

### Rama 5.A: Modificar

#### CP-20-09 · Seleccionar y Modificar → CU 022
1. Buscar `cu20`, seleccionar **CU20 Pregunta a modificar** (Sel).

**Esperado:** barra "Acciones sobre la pregunta seleccionada" con **Modificar** y **Eliminar**.

2. **Modificar**.

**Esperado:** navega a `/preguntas/{id}/editar` con los datos de la pregunta. Cambiar el
enunciado a `¿ACEPTÁS NUEVAS FORMAS DE TRABAJO EN EL EQUIPO?` y guardar: "La operación ha culminado
con éxito" y la grilla muestra el enunciado nuevo.

### Rama 5.B: Eliminar

#### CP-20-10 · Seleccionar y Eliminar → CU 023
1. Seleccionar **CU20 Pregunta a eliminar** → **Eliminar** → **Sí, dar de baja**.

**Esperado:** toast "La pregunta ha sido dada de baja exitosamente." y deja de figurar en la grilla.

#### CP-20-11 · Sin selección no hay acciones
**Esperado:** sin una pregunta seleccionada no se ven Modificar ni Eliminar.

### Observaciones

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-20-12 | "Salir sin guardar" | En la edición de CU20 Cambios de prioridad, cambiar datos y salir sin guardar: la grilla no cambia. |

## Diferencias con el enunciado

- Se agregan los filtros Competencia, Factor y Estado.
