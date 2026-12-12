# CU 008 – Gestionar puestos o funciones: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/puestos`
- **API:** `GET /api/puestos` (filtros código, nombre, empresa), `GET /api/puestos/{id}`
- **Implementación:** **parcial**. Están la búsqueda (pasos 1 a 4) y la rama Nuevo (3.A → CU 009).
  **No** están las ramas 5.A (Modificar → CU 010) ni 5.B (Eliminar → CU 011).

## Datos del seed para este CU

| Código | Nombre del puesto | Empresa |
|--------|-------------------|---------|
| `C08-PUE-01` | CU08 Analista Contable | Contadores Asociados CU08 |
| `C08-PUE-02` | CU08 Auditor Interno | Contadores Asociados CU08 |
| `C08-PUE-03` | CU08 Tesorero | Finanzas del Litoral CU08 |

Los tres requieren la competencia `CU08 Análisis financiero`.

## Casos de prueba

### Flujo principal: búsqueda

#### CP-08-01 · Abrir la pantalla (pasos 1 y 2)
1. En el menú, ir a **Puestos**.

**Esperado:** criterios **Código**, **Nombre del puesto** y **Empresa**, y los botones
**Buscar**, **Limpiar** y **Nuevo puesto**.

#### CP-08-02 · Buscar por un criterio (pasos 3 y 4)
| Criterio | Valor | Esperado |
|----------|-------|----------|
| Código | `C08-PUE-02` | Solo CU08 Auditor Interno. |
| Nombre del puesto | `cu08` | Los 3 puestos. |
| Nombre del puesto | `contable` | Solo CU08 Analista Contable. |
| Empresa | `litoral cu08` | Solo CU08 Tesorero. |

**Esperado:** la grilla muestra **Código**, **Nombre del puesto**, **Empresa** y **Competencias
requeridas** (cada una como "nombre · ponderación"). Los criterios aplicados aparecen como fichas y
el resumen dice "3 resultados" (o "1 resultado").

#### CP-08-03 · Combinar criterios
| Nombre | Empresa | Esperado |
|--------|---------|----------|
| `auditor` | `asociados` | Solo CU08 Auditor Interno. |
| `tesorero` | `asociados` | "No se encontraron puestos – No se encontraron resultados para los criterios ingresados." |

#### CP-08-04 · Requerimiento: criterio "contiene"
1. Nombre del puesto `ditor` (texto intermedio, en minúsculas).

**Esperado:** CU08 Auditor Interno.

#### CP-08-05 · Quitar criterios
1. Después de CP-08-02, quitar la ficha del criterio o presionar **Limpiar**.

**Esperado:** "Mostrando todos los puestos".

### Rama 3.A: Nuevo sin haber buscado

#### CP-08-06 · Nuevo → CU 009 → la grilla se actualiza (3.A.1 y 3.A.2)
1. Entrar a **Puestos** sin buscar y presionar **Nuevo puesto** (abre la página `/puestos/nuevo`).
2. Cargar: Código `C08-PUE-04`, Nombre `CU08 CONTADOR GENERAL`, Empresa `CONTADORES ASOCIADOS CU08`,
   Descripción `LIQUIDACIÓN DE IMPUESTOS`, competencia `C08-COMP-01 - CU08 Análisis financiero` con
   ponderación `6` → **Agregar**. **Aceptar** y responder **No** en el diálogo "Puesto creado".
3. Buscar Nombre `cu08`.

**Esperado:** se vuelve a `/puestos` y la grilla incluye CU08 CONTADOR GENERAL (4 resultados).

#### CP-08-07 · Nuevo desde una búsqueda sin resultados
1. Buscar Nombre `zzz`.

**Esperado:** el estado vacío ofrece **Limpiar filtros**. El botón **Nuevo puesto** del encabezado
sigue disponible y abre la misma página de alta.

### Ramas 5.A y 5.B: no implementadas

| ID | Rama | Prueba | Resultado actual |
|----|------|--------|------------------|
| CP-08-08 | 5.A Modificar (CU 010) | Buscar `cu08` y tratar de seleccionar un puesto | No hay selección ni botón **Modificar**. |
| CP-08-09 | 5.B Eliminar (CU 011) | Ídem | No hay botón **Eliminar**. |

### Observaciones

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-08-10 | "Salir sin guardar" | En la página de alta, cargar datos y presionar **Cancelar**: vuelve a `/puestos` sin guardar y la grilla no cambia. |

## Diferencias con el enunciado

- **Paso 3 ("al menos un criterio"):** sin criterios la búsqueda lista **todos** los puestos.
- Faltan las ramas 5.A y 5.B (CU 010 y 011).
- El alta (CU 009) es una página propia (`/puestos/nuevo`), no un diálogo sobre la grilla.
