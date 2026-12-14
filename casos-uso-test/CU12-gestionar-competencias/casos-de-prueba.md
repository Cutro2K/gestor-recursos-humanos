# CU 012 – Gestión de competencias: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/competencias`
- **API:** `GET /api/competencias` (filtros), `GET /api/competencias/totales`, `GET /api/competencias/{id}`
- **Implementación:** **parcial**. Están la búsqueda (pasos 1 a 4) y la rama Nuevo (3.A → CU 013).
  **No** están las ramas 5.A (Eliminar → CU 015) ni 5.B (Modificar → CU 014).

## Datos del seed para este CU

| Código | Nombre | Tipo |
|--------|--------|------|
| `C12-COMP-01` | CU12 Comunicación oral | Actitudinal |
| `C12-COMP-02` | CU12 Comunicación escrita | Actitudinal |
| `C12-COMP-03` | CU12 Programación Java | Técnica |

> Los contadores Total/Técnicas/Actitudinales cuentan **todo** el catálogo (las competencias de
> todos los CU), así que en este CU se verifica que **cambien** al dar un alta, no su valor absoluto.

## Casos de prueba

### Flujo principal: búsqueda

#### CP-12-01 · Abrir la pantalla (pasos 1 y 2)
1. En el menú, ir a **Competencias**.

**Esperado:** criterio **Nombre** (además de Código y Tipo), los contadores **Total Competencias**,
**Técnicas** y **Actitudinales**, y el botón **Nueva competencia**.

#### CP-12-02 · Buscar por nombre (pasos 3 y 4)
1. Nombre `cu12` → **Buscar**.

**Esperado:** las 3 competencias CU12, con **Código** y **Nombre** (además de Tipo, Descripción y
el enlace **Ver factores**). El resumen dice "3 resultados".

#### CP-12-03 · Buscar sin nombre devuelve todas (paso 3)
1. Criterios vacíos → **Buscar** (o **Limpiar**).

**Esperado:** se lista todo el catálogo ("Mostrando todo el catálogo"), incluidas las 3 CU12.

#### CP-12-04 · Requerimiento: criterio "contiene"
1. Nombre `comunicación`.

**Esperado:** aparecen CU12 Comunicación oral y CU12 Comunicación escrita (texto intermedio, sin
distinguir mayúsculas). También puede aparecer "CU25 Comunicación efectiva", que contiene el mismo texto.

#### CP-12-05 · Sin coincidencias
1. Nombre `cu12 zzz`.

**Esperado:** "No se encontraron competencias – No se encontraron resultados para los criterios ingresados."

#### CP-12-06 · Criterios adicionales (no están en el enunciado)
| Criterio | Esperado |
|----------|----------|
| Código `C12-COMP-03` | Solo CU12 Programación Java. |
| Nombre `cu12` + Tipo **Técnicas** | Solo CU12 Programación Java. |
| Nombre `cu12` + Tipo **Actitudinales** | Las dos de Comunicación. |

### Rama 3.A: Nuevo

#### CP-12-07 · Nuevo → CU 013 → la grilla se actualiza (3.A.1 y 3.A.2)
1. Anotar el contador **Total Competencias**.
2. **Nueva competencia**: Código `C12-COMP-04`, Nombre `CU12 Presentaciones`, Tipo **Actitudinal** → **Dar de alta**.

**Esperado:** se cierra el diálogo. El total sube en 1, también el de Actitudinales, y buscar
`cu12` muestra 4 resultados.

### Ramas 5.A y 5.B: no implementadas

| ID | Rama | Resultado actual |
|----|------|------------------|
| CP-12-08 | 5.A Eliminar (CU 015) | Buscar `cu12`: la grilla no tiene botón **Eliminar**. |
| CP-12-09 | 5.B Modificar (CU 014) | La grilla no tiene botón **Modificar**. |

### Observaciones

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-12-10 | "Salir sin guardar" | En el alta, cargar `C12-COMP-05` y presionar **Cancelar**: no se crea (buscar `C12-COMP-05` no devuelve nada). |

## Diferencias con el enunciado

- Se agregan los criterios Código y Tipo, y la grilla muestra más columnas que código y nombre.
- Faltan los CU 014 y 015.
