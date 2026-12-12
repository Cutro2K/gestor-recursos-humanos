# CU 009 – Dar de alta puesto o función: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/puestos` → **Nuevo puesto** → página `/puestos/nuevo` ("Nuevo puesto")
- **API:** `POST /api/puestos`, `GET /api/competencias`
- **Implementación:** completa.

## Datos del seed para este CU

| Tipo | Código | Nombre | Uso |
|------|--------|--------|-----|
| Puesto | `C09-PUE-01` | CU09 Puesto existente | Código y nombre duplicados (rama 2.B). |
| Competencia | `C09-COMP-01` | CU09 Negociación | Para agregar a la grilla de características. |
| Competencia | `C09-COMP-02` | CU09 Oratoria | Ídem. |
| Competencia | `C09-COMP-03` | CU09 Excel avanzado | Ídem. |

Cada alta exitosa crea un puesto nuevo. Usar un código y nombre distintos en cada prueba
(`C09-PUE-10`, `C09-PUE-11`, …) o recargar el seed.

## Casos de prueba

### Flujo principal

#### CP-09-01 · Alta exitosa y "No" a cargar otro (pasos 1 a 6)
1. Presionar **Nuevo puesto** (paso 1). Verificar la sección **Datos principales** (**Código \***,
   **Nombre del puesto \***, **Empresa \***, **Descripción \***) y la sección **Características del
   puesto** (Competencia, Ponderación, botones **Quitar** y **Agregar**, y la grilla), con
   **Cancelar** y **Aceptar**.
2. Código `C09-PUE-10`, Nombre `CU09 ANALISTA COMERCIAL`, Empresa `EMPRESA CU09`, Descripción
   `ATENCIÓN DE CUENTAS CLAVE`.
3. Agregar (botón **Agregar**) `C09-COMP-01 - CU09 Negociación` con ponderación `7` y
   `C09-COMP-02 - CU09 Oratoria` con `5.5`.
4. **Aceptar** (paso 2).

**Esperado (pasos 3 y 4):** diálogo "Puesto creado" con "El puesto se ha creado correctamente.
¿Desea cargar otro?", el detalle "Se registró el puesto **C09-PUE-10 - CU09 ANALISTA COMERCIAL**
con sus competencias." y los botones **No** y **Sí**.

5. **No** (paso 5).

**Esperado:** vuelve a `/puestos`. Buscar `cu09` muestra el puesto nuevo. En la base:
```sql
SELECT p.codigo, c.codigo, pc.ponderacion_minima FROM puesto p
JOIN puesto_competencia pc ON pc.puesto_id = p.id JOIN competencia c ON c.id = pc.competencia_id
WHERE p.codigo = 'C09-PUE-10';
```
Devuelve 2 filas (7.00 y 5.50).

#### CP-09-02 · Rama 5.A: "Sí" a cargar otro
1. Alta con `C09-PUE-11` / `CU09 ANALISTA DE PRECIOS` y una competencia. Responder **Sí**.

**Esperado:** se cierra el diálogo y el formulario queda vacío (paso 1).

### Rama 2.A: faltan datos

#### CP-09-03 · Todo vacío
1. Abrir la página de alta y presionar **Aceptar** sin completar nada.

**Esperado:** toast "Omisión de campos obligatorios – Revisá los campos marcados antes de
continuar." y, a la vez, "El código es obligatorio.", "El nombre del puesto es obligatorio.", "La
empresa es obligatoria.", "La descripción es obligatoria." y "El puesto debe tener al menos una
competencia." Los mensajes no tapan campos ni botones.

#### CP-09-04 · Falta un solo dato
1. Completar como en CP-09-01 (código `C09-PUE-12`) salvo Empresa.

**Esperado:** solo "La empresa es obligatoria.". El resto de los datos se conserva.

#### CP-09-05 · Agregar una competencia incompleta
| Acción | Esperado |
|--------|----------|
| **Agregar** sin elegir competencia | Toast "Omisión de campos obligatorios – Seleccioná una competencia." y el mismo mensaje en el campo. |
| Elegir `CU09 Excel avanzado` y **Agregar** sin ponderación | Toast "Omisión de campos obligatorios – La ponderación es obligatoria." y el mismo mensaje en el campo. |

### Rama 2.B: código o nombre existentes

#### CP-09-06 · Código duplicado
1. Código `C09-PUE-01`, Nombre `CU09 OTRO NOMBRE`, resto válido.

**Esperado:** toast "Código/nombre duplicado" y en Código: "Ya existe un puesto registrado con el
código 'C09-PUE-01'." Los datos se conservan.

#### CP-09-07 · Nombre duplicado
1. Código `C09-PUE-13`, Nombre `CU09 Puesto existente`.

**Esperado:** "Ya existe un puesto registrado con el nombre 'CU09 Puesto existente'."

#### CP-09-08 · Código y nombre duplicados a la vez
1. Código `C09-PUE-01`, Nombre `CU09 Puesto existente`.

**Esperado:** se informan **los dos** errores juntos, cada uno en su campo.

### Observaciones del enunciado

#### CP-09-09 · Cada competencia una sola vez por puesto
1. Agregar `CU09 Negociación` y volver a agregar `CU09 Negociación`.

**Esperado:** toast "Competencia repetida – Competencia repetida: ya figura en la grilla."

#### CP-09-10 · Ponderaciones entre 0 y 10 (con `CU09 Excel avanzado`)
| Ponderación | Esperado |
|-------------|----------|
| `0` | Se acepta. |
| `10` | Se acepta. |
| `10.5` o `-1` | "Ponderaciones fuera de rango – Ponderación fuera de rango: debe estar entre 0 y 10." |
| `7.555` | "Ingresá un número de hasta 2 decimales." |

#### CP-09-11 · Quitar competencias de la grilla
1. Agregar las 3 competencias CU09, tildar una y presionar **Quitar**.

**Esperado:** quedan 2. Con la casilla del encabezado (seleccionar todas) se pueden quitar todas.
**Quitar** está deshabilitado mientras no haya ninguna tildada.

### Requerimientos especiales

| ID | Requisito | Cómo verificar | Esperado |
|----|-----------|----------------|----------|
| CP-09-12 | `Shift+Tab` retrocede un campo | Desde Nombre, `Shift+Tab` | Vuelve a Código. |
| CP-09-13 | Click y `Enter` tienen el mismo efecto | Con el formulario completo, foco en **Aceptar** + `Enter` | Registra igual. |
| CP-09-14 | Literales en mayúsculas | Escribir `c09-pue-14` y `cu09 vendedor` con Bloq Mayús desactivado | El código se convierte a `C09-PUE-14` mientras se escribe. Nombre, empresa y descripción se guardan tal como se escriben. |
| CP-09-15 | Longitudes | Escribir más de 20, 75, 100 y 1000 caracteres en Código, Nombre, Empresa y Descripción | Los campos no aceptan más que el límite. |
| CP-09-16 | Cancelar | Cargar datos → **Cancelar** | Vuelve a `/puestos` sin guardar. |

## Diferencias con el enunciado

- El alta es una página propia, no un diálogo.
- **Mayúsculas:** solo el código se pasa a mayúsculas; el resto se guarda tal como se escribe.
