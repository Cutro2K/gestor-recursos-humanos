# CU 020 – Gestionar preguntas: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/preguntas` ("Gestión de Preguntas")
- **API:** `GET /api/preguntas` (filtros competencia, factor, nombre, estado, paginado), `GET /api/competencias`, `GET /api/factores/competencia/{competenciaId}`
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

**Esperado:** título "Gestión de Preguntas", botones **Nueva pregunta** y **Salir**, filtros
**Competencia** ("Todas"), **Factor** ("Todos", deshabilitado hasta elegir una competencia),
**Nombre** y **Estado** ("Todos"), y los botones **Buscar** y **Limpiar**. La grilla ya muestra la
primera página de todas las preguntas, con **Modificar** y **Eliminar** debajo.

#### CP-20-02 · Buscar por nombre (pasos 3 y 4)
1. Nombre `cu20` → **Buscar**.

**Esperado:** columnas **Sel**, **Competencia**, **Factor**, **Pregunta**, **Enunciado**, **Opción
de Respuesta** y **Estado** (Activa/Inactiva). Se ven 10 filas y, debajo, la paginación numerada
(flechas de página anterior y siguiente, y los botones 1 y 2).

#### CP-20-03 · Paginación
1. Con la búsqueda de CP-20-02, presionar **2** (o la flecha de página siguiente) y después **1**.

**Esperado:** la página 2 muestra las 4 filas restantes (con Estado "Todos"; con **Activas** serían
3) y la grilla conserva su alto. La página 1 vuelve a mostrar las primeras 10. Con una sola página
de resultados, la paginación no se muestra.

#### CP-20-04 · Filtrar por competencia y factor
| Competencia | Factor | Esperado |
|-------------|--------|----------|
| `CU20 Trabajo en equipo` | Todos | 10 preguntas (Colaboración y Comunicación grupal). |
| `CU20 Trabajo en equipo` | `CU20 Colaboración` | CU20 Ayuda a compañeros y CU20 Comparte información. |
| `CU20 Adaptabilidad` | `CU20 Flexibilidad` | Las 4 preguntas de Flexibilidad. |

**Esperado adicional:** al elegir una competencia, el combo Factor se habilita y solo ofrece sus
factores. Al cambiar de competencia, el factor elegido se borra.

#### CP-20-05 · Filtrar por estado
| Competencia | Estado | Esperado |
|-------------|--------|----------|
| `CU20 Adaptabilidad` | Activas | Cambios de prioridad, Pregunta a modificar y Pregunta a eliminar. |
| `CU20 Adaptabilidad` | Inactivas | Solo CU20 Pregunta inactiva. |

#### CP-20-06 · Requerimiento: criterio "contiene"
1. Nombre `relleno`.

**Esperado:** las 7 preguntas CU20 Relleno (texto intermedio, sin distinguir mayúsculas).

#### CP-20-07 · Sin coincidencias
1. Nombre `cu20 zzz` → **Buscar**.

**Esperado:** toast "No se encontraron preguntas para los criterios ingresados." y el mismo texto
en lugar de la grilla.

#### CP-20-08 · Limpiar
1. Después de CP-20-04, presionar **Limpiar**.

**Esperado:** los filtros vuelven a "Todas"/"Todos"/vacío y la grilla muestra la primera página de
todas las preguntas.

### Rama 3.A: Nueva pregunta

#### CP-20-09 · Nueva → CU 021 → la grilla se actualiza
1. **Nueva pregunta** (abre la página `/preguntas/nueva`): Competencia `CU20 Trabajo en equipo`,
   Factor `CU20 Colaboración`, Nombre `CU20 Pide ayuda`, Enunciado `¿Pedís ayuda cuando la
   necesitás?`, Opción `CU20_VF` con puntajes `10` y `0` → **Guardar pregunta**.
2. En el diálogo "Pregunta creada", responder **No**.
3. Buscar Nombre `pide ayuda`.

**Esperado:** se vuelve a `/preguntas` y la búsqueda muestra la pregunta nueva.

### Rama 5.A: Modificar

#### CP-20-10 · Seleccionar y Modificar → CU 022
1. Buscar `cu20` y seleccionar **CU20 Pregunta a modificar** (radio de la columna Sel o click en la fila).
2. **Modificar**.

**Esperado:** navega a `/preguntas/{id}/editar` ("Modificar Pregunta") con los datos de la
pregunta. Cambiar el enunciado a `¿Aceptás nuevas formas de trabajo en el equipo?` y presionar
**Aceptar**: toast "La operación ha culminado con éxito", vuelta a `/preguntas` y, al buscar `cu20`,
el enunciado nuevo.

### Rama 5.B: Eliminar

#### CP-20-11 · Seleccionar y Eliminar → CU 023
1. Seleccionar **CU20 Pregunta a eliminar** → **Eliminar**.

**Esperado:** navega a `/preguntas/{id}/baja` ("Dar de baja pregunta") con los datos en solo lectura.

2. **Confirmar baja** → **Sí**.

**Esperado:** toast "La pregunta ha sido dada de baja exitosamente.", vuelta a `/preguntas` y la
pregunta ya no figura.

#### CP-20-12 · Modificar o Eliminar sin selección
1. Sin seleccionar ninguna fila, presionar **Modificar** (y después **Eliminar**).

**Esperado:** toast "Debe seleccionar una pregunta de la grilla para continuar." y no se navega.

### Observaciones

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-20-13 | "Salir sin guardar" | En la edición de CU20 Cambios de prioridad, cambiar datos y presionar **Cancelar**: vuelve a `/preguntas` sin guardar. |
| CP-20-14 | Botón Salir | **Salir** abre el diálogo "Salir" con "¿Desea salir de la gestión de preguntas?". **No** lo cierra; **Sí** vuelve al inicio (`/`). |

## Diferencias con el enunciado

- Se agregan los filtros Competencia, Factor y Estado.
- Al abrir la pantalla, la grilla ya lista todas las preguntas, sin presionar Buscar.
