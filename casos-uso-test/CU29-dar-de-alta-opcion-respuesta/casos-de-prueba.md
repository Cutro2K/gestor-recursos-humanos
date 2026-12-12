# CU 029 – Dar de alta opción de respuesta: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/opciones-respuesta` → **Nueva opción de respuesta**
- **API:** `POST /api/opciones-respuesta`
- **Implementación:** completa. Los textos se pasan a mayúsculas.

## Datos del seed para este CU

| Opción | Ítems | Uso |
|--------|-------|-----|
| `CU29_EXISTENTE` | Sí, No | Nombre duplicado. |

Cada alta exitosa crea una opción: usar `CU29_NUEVA_1`, `CU29_NUEVA_2`, … o recargar el seed.

## Casos de prueba

### Flujo principal

#### CP-29-01 · Alta exitosa y "No"
1. **Nueva opción de respuesta**. Verificar **Nombre \*** (50), **Descripción \*** (1000) y la grilla
   de ítems con **Orden \*** y **Descripción \*** (150), y el botón **Agregar opción**.
2. Nombre `cu29_nivel`, Descripción `NIVEL DE DOMINIO`, ítems 1 `BÁSICO`, 2 `INTERMEDIO`, 3 `AVANZADO` → guardar.

**Esperado:** "La opción CU29_NIVEL se ha creado correctamente. ¿Desea cargar otra?" con **Sí** y
**No** (el nombre queda en mayúsculas). **No** cierra el diálogo y la opción aparece al buscar `cu29`.

#### CP-29-02 · "Sí" a cargar otra
1. Alta de `CU29_NUEVA_2` con ítems `A` y `B`. Responder **Sí**.

**Esperado:** el formulario vuelve vacío.

### Validaciones

#### CP-29-03 · Nombre duplicado
1. Nombre `CU29_EXISTENTE` (o `cu29_existente`), ítems `SÍ` / `NO`.

**Esperado:** "Ya existe una opción de respuesta activa con el nombre 'CU29_EXISTENTE'."

#### CP-29-04 · Ítems
| Ítems cargados | Esperado |
|----------------|----------|
| Solo 1 ítem | "Debe ingresar al menos dos ítems de opción." |
| Órdenes 1 y 3 | "El orden de visualización debe ser consecutivo comenzando en 1 sin saltos ni repeticiones." |
| Órdenes 1 y 1 | "El número de orden está repetido." |
| Descripciones `ALTO` y `ALTO` | "La descripción del ítem de opción no puede repetirse." |

#### CP-29-05 · Obligatorios vacíos
1. Guardar sin nombre ni descripción.

**Esperado:** se marcan los dos campos obligatorios.

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-29-06 | Longitudes | Nombre > 50, descripción > 1000 o ítem > 150: se rechaza. |
| CP-29-07 | Mayúsculas | `cu29_minus` se guarda como `CU29_MINUS`. |
| CP-29-08 | Cancelar | Cargar `CU29_CANCELADA` → **Cancelar**: no se crea. |
