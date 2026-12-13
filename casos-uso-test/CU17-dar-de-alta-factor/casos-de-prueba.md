# CU 017 – Dar de alta factor: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/factores` → **Nuevo factor** (diálogo "Dar de alta Factor")
- **API:** `POST /api/factores`, `GET /api/competencias`
- **Implementación:** completa.

## Datos del seed para este CU

| Tipo | Código | Nombre | Detalle |
|------|--------|--------|---------|
| Competencia | `C17-COMP-01` | CU17 Liderazgo | Órdenes 1 y 2 ocupados. |
| Factor | `C17-FAC-01` | CU17 Factor existente | Orden 1 de CU17 Liderazgo (duplicados). |
| Factor | `C17-FAC-02` | CU17 Motivación | Orden 2 de CU17 Liderazgo. |
| Competencia | `C17-COMP-02` | CU17 Competencia sin factores | Cualquier orden está libre. |
| Competencia | `C17-COMP-03` | CU17 Competencia eliminada | Dada de baja (no aparece en el combo). |

Cada alta exitosa crea un factor: usar `C17-FAC-10`, `C17-FAC-11`, … o recargar el seed.

## Casos de prueba

### Flujo principal

#### CP-17-01 · Alta exitosa y "No" (pasos 1 a 6)
1. **Nuevo factor** (paso 1). Verificar el diálogo "Dar de alta Factor" con **Competencia \***
   (selección), **Código \***, **Nombre \***, **Nro de orden \*** y **Descripción \***, con
   **Cancelar** y **Aceptar**.
2. Competencia `CU17 Competencia sin factores`, Código `C17-FAC-10`, Nombre `CU17 DELEGACIÓN`,
   Nro de orden `1`, Descripción `ASIGNACIÓN DE TAREAS`.
3. **Aceptar** (paso 2).

**Esperado (pasos 3 y 4):** "Factor registrado" con "El factor **CU17 DELEGACIÓN** se ha creado
correctamente." y "¿Desea cargar otro?" con **Sí** y **No**.

4. **No** (paso 5).

**Esperado:** se cierra el diálogo. Buscar factor `cu17` muestra CU17 DELEGACIÓN en la competencia
CU17 Competencia sin factores.

#### CP-17-02 · Rama 5.A: "Sí"
1. Alta de `C17-FAC-11` / `CU17 FEEDBACK` en CU17 Competencia sin factores con orden `2`. Responder **Sí**.

**Esperado:** el formulario vuelve vacío (paso 1).

### Rama 2.A: faltan datos

#### CP-17-03 · Todo vacío
1. **Aceptar** sin completar nada.

**Esperado:** a la vez, "Debe seleccionar una competencia.", "El código es obligatorio.", "El
nombre es obligatorio.", "El número de orden es obligatorio." y "La descripción es obligatoria.".

#### CP-17-04 · Orden inválido
| Nro de orden | Esperado |
|--------------|----------|
| `0`, `-1`, `1.5` o `abc` | "El número de orden debe ser un entero positivo." |

### Rama 2.B: código o nombre existentes

#### CP-17-05 · Código duplicado
1. Competencia `CU17 Competencia sin factores`, Código `C17-FAC-01`, Nombre `CU17 OTRO`, orden `5`.

**Esperado:** toast "No se pudo dar de alta el factor – El código del factor ya se encuentra
registrado." El diálogo conserva los datos.

#### CP-17-06 · Nombre duplicado
1. Código `C17-FAC-12`, Nombre `CU17 Factor existente`, orden `5`.

**Esperado:** "El nombre del factor ya se encuentra registrado."

### Rama 2.C: el orden ya existe en la competencia

#### CP-17-07 · Orden ocupado
1. Competencia `CU17 Liderazgo`, Código `C17-FAC-13`, Nombre `CU17 CARISMA`, orden `1`.

**Esperado:** "El orden 1 ya está en uso para esta competencia."

#### CP-17-08 · El mismo orden en otra competencia sí se permite
1. Competencia `CU17 Competencia sin factores`, Código `C17-FAC-14`, Nombre `CU17 VISIÓN`, orden `3`.

**Esperado:** alta exitosa.

### Otros

#### CP-17-09 · Competencia eliminada (API)
1. `CU17 Competencia eliminada` no aparece en el combo. Para probar la regla, obtener su id y llamar
   a la API con el token del consultor:
```sql
SELECT id FROM competencia WHERE codigo = 'C17-COMP-03';
```
```http
POST /api/factores
{ "competenciaId": <id>, "codigo": "C17-FAC-15", "nombre": "CU17 NO VA", "orden": 1, "descripcion": "X" }
```
**Esperado:** error "No se pueden agregar factores a una competencia eliminada."

### Requerimientos especiales

| ID | Requisito | Cómo verificar | Esperado |
|----|-----------|----------------|----------|
| CP-17-10 | `Shift+Tab` retrocede un campo | Desde Nombre, `Shift+Tab` | Vuelve a Código. |
| CP-17-11 | Click y `Enter` tienen el mismo efecto | Foco en **Aceptar** + `Enter` | Registra igual. |
| CP-17-12 | Literales en mayúsculas | Código `c17-fac-16`, Nombre `cu17 escucha` | Código, Nombre y Descripción se pasan a mayúsculas mientras se escriben y se guardan así. |
| CP-17-13 | Longitudes | Escribir más de 20 caracteres en Código y más de 50 en Nombre | Los campos no aceptan más que el límite. |
| CP-17-14 | Mecanismo para gestionar el orden | Observar el campo Nro de orden | Es un campo numérico libre: no sugiere ni lista los órdenes libres. La unicidad la controla la API (CP-17-07). |
| CP-17-15 | Cancelar | Datos cargados → **Cancelar** | No se crea. |

## Diferencias con el enunciado

- El enunciado define "Nro de orden (selección)". La implementación usa un campo numérico libre;
  la unicidad la controla la API (rama 2.C).
