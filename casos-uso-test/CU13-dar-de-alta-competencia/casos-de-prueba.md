# CU 013 – Dar de alta competencia: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/competencias` → **Nueva competencia** (diálogo "Dar de alta Competencia")
- **API:** `POST /api/competencias`
- **Implementación:** completa. Agrega el campo **Tipo** (Técnica/Actitudinal).

## Datos del seed para este CU

| Código | Nombre | Uso |
|--------|--------|-----|
| `C13-COMP-01` | CU13 Competencia existente | Código y nombre duplicados (rama 2.B). |

Cada alta exitosa crea una competencia nueva: usar `C13-COMP-10`, `C13-COMP-11`, … o recargar el seed.

## Casos de prueba

### Flujo principal

#### CP-13-01 · Alta exitosa (pasos 1 a 3)
1. **Nueva competencia** (paso 1). Verificar el diálogo "Dar de alta Competencia" con **Código \***,
   **Nombre \***, **Tipo de competencia \*** (Técnica marcada por defecto) y **Descripción
   (opcional)**, con **Cancelar** y **Dar de alta**.
2. Código `C13-COMP-10`, Nombre `CU13 LIDERAZGO`, Tipo **Actitudinal**, Descripción `CONDUCCIÓN DE EQUIPOS`.
3. **Dar de alta** (paso 2).

**Esperado:** toast "Competencia registrada – Se dio de alta exitosamente la competencia
C13-COMP-10 - CU13 LIDERAZGO.", se cierra el diálogo y buscar `cu13` muestra 2 competencias.

#### CP-13-02 · Pasos 4, 5 y 5.A: "¿Desea cargar otra?"
**Esperado según el enunciado:** "La competencia *Nombre* se ha creado correctamente ¿Desea cargar
otra?" con **SI** y **NO**.
**Resultado actual:** el diálogo se cierra con un toast, **sin** pregunta Sí/No (desvío). Para
cargar otra, hay que volver a presionar **Nueva competencia**.

### Rama 2.A: faltan datos

#### CP-13-03 · Obligatorios vacíos
1. Abrir el diálogo y presionar **Dar de alta** sin completar nada.

**Esperado:** a la vez, "El código es obligatorio." y "El nombre es obligatorio.", sin tapar
campos ni botones. No se llama a la API.

#### CP-13-04 · Falta un solo dato
1. Código `C13-COMP-11`, Nombre vacío.

**Esperado:** solo "El nombre es obligatorio.". El código se conserva.

### Rama 2.B: código o nombre existentes

#### CP-13-05 · Código duplicado
1. Código `C13-COMP-01`, Nombre `CU13 OTRA`.

**Esperado:** toast "Conflicto de datos – Ya existe una competencia registrada con el código
'C13-COMP-01'." y el mismo mensaje en el campo Código. El diálogo sigue abierto con los datos.

#### CP-13-06 · Nombre duplicado
1. Código `C13-COMP-12`, Nombre `CU13 Competencia existente`.

**Esperado:** "Ya existe una competencia registrada con el nombre 'CU13 Competencia existente'."

#### CP-13-07 · Código y nombre duplicados a la vez
1. Código `C13-COMP-01`, Nombre `CU13 Competencia existente`.

**Esperado:** se informa el código duplicado (la API corta en la primera validación). Cambiar el
código a `C13-COMP-13` y reintentar: ahora se informa el nombre.

### Requerimientos especiales

| ID | Requisito | Cómo verificar | Esperado |
|----|-----------|----------------|----------|
| CP-13-08 | `Shift+Tab` retrocede un campo | Desde Nombre, `Shift+Tab` | Vuelve a Código. |
| CP-13-09 | Click y `Enter` tienen el mismo efecto | Foco en **Dar de alta** + `Enter` | Registra igual. |
| CP-13-10 | Literales en mayúsculas | Código `c13-comp-14`, Nombre `cu13 empatía` sin Bloq Mayús | El código se guarda como `C13-COMP-14` (lo convierte la API). El nombre se guarda tal como se escribe. |
| CP-13-11 | Longitudes | Escribir más de 20, 75 y 1000 caracteres en Código, Nombre y Descripción | Los campos no aceptan más que el límite. |
| CP-13-12 | Cancelar | Cargar `C13-COMP-15` → **Cancelar** | No se crea. |

## Diferencias con el enunciado

- **Pasos 3 a 5:** no hay "¿Desea cargar otra?" con Sí/No.
- **"TODOS los datos":** la **Descripción es opcional**.
- Se agrega el campo **Tipo**, obligatorio.
- **Mayúsculas:** solo el código se pasa a mayúsculas (al guardarlo); el nombre y la descripción
  se guardan tal como se escriben.
