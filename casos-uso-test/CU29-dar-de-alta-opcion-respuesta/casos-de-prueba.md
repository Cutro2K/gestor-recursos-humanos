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
2. Nombre `cu29_nivel`, Descripción `NIVEL DE DOMINIO`, ítems 1 `BÁSICO`, 2 `INTERMEDIO`, 3 `AVANZADO` (con **Agregar opción** para el tercero) → **Aceptar**.

**Esperado:** el nombre se convierte a `CU29_NIVEL` mientras se escribe. Diálogo "Opción de
respuesta registrada" con "La opción CU29_NIVEL se ha creado correctamente. ¿Desea cargar otra?" y
los botones **No** y **Sí**. **No** cierra el diálogo y la opción aparece al buscar `cu29`.

#### CP-29-02 · "Sí" a cargar otra
1. Alta de `CU29_NUEVA_2` con ítems `A` y `B`. Responder **Sí**.

**Esperado:** el formulario vuelve vacío.

### Validaciones

#### CP-29-03 · Nombre duplicado
1. Nombre `CU29_EXISTENTE` (o `cu29_existente`), ítems `SÍ` / `NO`.

**Esperado:** el diálogo sigue abierto con el aviso "No se pudo registrar la opción de respuesta":
"Ya existe una opción de respuesta activa con el nombre 'CU29_EXISTENTE'."

#### CP-29-04 · Ítems
| Ítems cargados | Esperado |
|----------------|----------|
| Solo 1 ítem | "Debe ingresar al menos dos ítems de opción." |
| Órdenes 1 y 3 | "El orden de visualización debe ser consecutivo comenzando en 1 sin saltos ni repeticiones." |
| Órdenes 1 y 1 | "El número de orden está repetido." |
| Descripciones `ALTO` y `ALTO` | "La descripción del ítem de opción no puede repetirse." |

#### CP-29-05 · Obligatorios vacíos
1. Guardar sin nombre ni descripción.

**Esperado:** "El nombre es obligatorio." y "La descripción es obligatoria."

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-29-06 | Longitudes | Nombre, descripción e ítems no aceptan más de 50, 1000 y 150 caracteres. |
| CP-29-07 | Mayúsculas | `cu29_minus` se guarda como `CU29_MINUS`. |
| CP-29-08 | Cancelar | Cargar `CU29_CANCELADA` → **Cancelar**: no se crea. |
