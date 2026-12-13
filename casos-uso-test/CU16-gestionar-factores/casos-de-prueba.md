# CU 016 – Gestión de factores: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/factores` (también desde Competencias → ver factores, con `?competenciaId=`)
- **API:** `GET /api/factores` (filtros nombre de competencia y nombre de factor, paginado), `GET /api/factores/{id}`
- **Implementación:** completa.

## Datos del seed para este CU

| Código | Factor | Competencia | Orden | Uso |
|--------|--------|-------------|-------|-----|
| `C16-FAC-01` | CU16 Escucha activa | CU16 Atención al cliente | 1 | Búsqueda |
| `C16-FAC-02` | CU16 Empatía | CU16 Atención al cliente | 2 | Búsqueda |
| `C16-FAC-03` | CU16 Cierre de ventas | CU16 Ventas | 1 | Búsqueda |
| `C16-FAC-04` | CU16 Prospección | CU16 Ventas | 2 | Búsqueda |
| `C16-FAC-05` | CU16 Factor a modificar | CU16 Ventas | 3 | Rama 5.B (Modificar) |
| `C16-FAC-06` | CU16 Factor a eliminar | CU16 Ventas | 4 | Rama 5.A (Eliminar) |

## Casos de prueba

### Flujo principal: búsqueda

#### CP-16-01 · Abrir la pantalla (pasos 1 y 2)
1. En el menú, ir a **Factores**.

**Esperado:** criterios **Nombre de factor** y **Nombre de competencia** (vacíos), **Buscar**,
**Limpiar** y **Nuevo factor**.

#### CP-16-02 · Buscar por nombre de factor (pasos 3 y 4)
1. Nombre de factor `cu16` → **Buscar**.

**Esperado:** los 6 factores CU16 (el resumen dice "6 mostrados"). Columnas: **Código**,
**Nombre** y **Competencia** (además de Orden y Descripción).

#### CP-16-03 · Paso 4: ordenados por nombre de factor
**Esperado (con la búsqueda de CP-16-02):** CU16 Cierre de ventas, CU16 Empatía, CU16 Escucha
activa, CU16 Factor a eliminar, CU16 Factor a modificar, CU16 Prospección.

#### CP-16-04 · Buscar por nombre de competencia
1. Nombre de competencia `cu16 atención`.

**Esperado:** solo CU16 Empatía y CU16 Escucha activa.

#### CP-16-05 · Combinar los dos filtros
1. Factor `ventas`, Competencia `cu16 ventas`.

**Esperado:** solo CU16 Cierre de ventas.

#### CP-16-06 · Requerimiento: criterio "contiene"
1. Factor `pecci` (texto intermedio).

**Esperado:** CU16 Prospección.

#### CP-16-07 · Sin coincidencias
1. Factor `cu16 zzz`.

**Esperado:** "Sin coincidencias – No se encontraron resultados para los criterios ingresados."

### Rama 3.A: Nuevo

#### CP-16-08 · Nuevo → CU 017 → la grilla se actualiza (3.A.1 y 3.A.2)
1. **Nuevo factor**: Competencia `CU16 Atención al cliente`, Código `C16-FAC-07`, Nombre
   `CU16 Cortesía`, Nro de orden `3`, Descripción `TRATO AMABLE`. **Aceptar** → **No**.
2. Buscar `cu16`.

**Esperado:** aparece CU16 CORTESÍA (7 factores). El alta pasa Código, Nombre y Descripción a
mayúsculas mientras se escriben.

### Rama 5.B: Modificar

#### CP-16-09 · Seleccionar y Modificar → CU 018 (paso 5, 5.B.1 y 5.B.2)
1. Buscar `cu16` y seleccionar **CU16 Factor a modificar** (radio o click en la fila).

**Esperado:** barra de acciones con **Limpiar selección**, **Modificar** y **Eliminar**.

2. **Modificar** → Descripción `DESCRIPCIÓN MODIFICADA EN CU16` → **Aceptar**.

**Esperado:** se abre "Modificar Factor". Al confirmar, la grilla se recarga con la nueva
descripción y se limpia la selección.

### Rama 5.A: Eliminar

#### CP-16-10 · Seleccionar y Eliminar → CU 019 (5.A.1 y 5.A.2)
1. Seleccionar **CU16 Factor a eliminar** → **Eliminar** → **Eliminar**.

**Esperado:** deja de figurar en la grilla (5 factores CU16 del seed más el de CP-16-08, si se hizo).

#### CP-16-11 · Sin selección no hay acciones
**Esperado:** sin un factor seleccionado no se ven Modificar ni Eliminar. **Limpiar selección**
oculta la barra.

### Observaciones

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-16-12 | "Salir sin guardar" | En Nuevo y en Modificar (sobre CU16 Empatía), cambiar datos y presionar **Cancelar**: no se guarda nada. |
| CP-16-13 | Paginación | Buscar sin filtros. Si el catálogo supera el tamaño de página, aparece **Cargar más factores**. |
| CP-16-14 | Acceso desde Competencias | En `/competencias`, buscar `cu16` y presionar **Ver factores** en CU16 Ventas: se abre `/factores?competenciaId=<id>`, pero la grilla **no** se filtra (muestra todos los factores activos). Desvío conocido. |

## Diferencias con el enunciado

- La grilla muestra además Orden y Descripción.
- El enlace **Ver factores** de Competencias no filtra la grilla de factores: `/factores` ignora el
  parámetro `competenciaId`.
