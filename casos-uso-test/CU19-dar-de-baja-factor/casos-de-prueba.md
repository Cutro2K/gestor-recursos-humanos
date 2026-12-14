# CU 019 – Dar de baja factor: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/factores` → seleccionar un factor → **Eliminar** (diálogo "Dar de baja Factor")
- **API:** `DELETE /api/factores/{id}`
- **Implementación:** **parcial**. La baja lógica funciona, pero **no** se registra auditoría ni se
  dan de baja las preguntas del factor (ver diferencias).

## Datos del seed para este CU

Competencia `C19-COMP-01` CU19 Seguridad informática:

| Código | Factor | Preguntas activas | Uso |
|--------|--------|-------------------|-----|
| `C19-FAC-01` | CU19 Factor sin preguntas | — | Baja simple (CP-19-01). |
| `C19-FAC-02` | CU19 Factor con preguntas | CU19 Contraseñas seguras, CU19 Phishing | Baja en cascada (CP-19-02). |
| `C19-FAC-03` | CU19 Factor para cancelar | CU19 Copias de seguridad | Rama Cancelar (CP-19-03). |

Para encontrarlos: en `/factores`, Nombre de factor `cu19` → **Buscar**.

## Casos de prueba

### Flujo principal

#### CP-19-01 · Baja de un factor sin preguntas (pasos 1 a 5)
1. Seleccionar **CU19 Factor sin preguntas** → **Eliminar** (paso 1).

**Esperado (paso 2):** "Dar de baja Factor" con "Los datos del factor CU19 Factor sin preguntas y
sus preguntas serán eliminados del sistema." y los botones **Cancelar** y **Eliminar**.

2. **Eliminar** (paso 3).

**Esperado:** toast "Factor eliminado – Los datos del factor CU19 Factor sin preguntas han sido
eliminados del sistema." y el factor deja de figurar. En la base:
```sql
SELECT codigo, eliminado FROM factor WHERE codigo LIKE 'C19-%' ORDER BY codigo;
```
`C19-FAC-01` queda con `eliminado = TRUE` (baja lógica).

#### CP-19-02 · Baja de un factor con preguntas (requerimiento especial)
1. Seleccionar **CU19 Factor con preguntas** → **Eliminar** → **Eliminar**.
2. Verificar:
```sql
SELECT p.nombre, p.eliminada FROM pregunta p JOIN factor f ON f.id = p.factor_id
WHERE f.codigo = 'C19-FAC-02';
```
**Esperado según el enunciado:** las dos preguntas con `eliminada = TRUE`.
**Resultado actual esperado:** siguen en `FALSE` (desvío conocido).

### Rama 3.A: Cancelar

#### CP-19-03 · Cancelar la baja
1. Seleccionar **CU19 Factor para cancelar** → **Eliminar** → **Cancelar**.

**Esperado:** se cierra el diálogo, el factor sigue en la grilla y `C19-FAC-03` sigue con
`eliminado = FALSE`. Su pregunta CU19 Copias de seguridad no cambia.

### Requerimientos especiales: auditoría

#### CP-19-04 · Auditoría de la baja del factor
1. Después de CP-19-01:
```sql
SELECT accion, entidad, entidad_id, fecha_hora FROM registro_auditoria ORDER BY id DESC LIMIT 5;
```
**Esperado según el enunciado:** un registro del factor con el consultor `ADMIN` y la fecha y
hora. **Resultado actual esperado:** no hay registro (el seed arranca con la tabla vacía).

#### CP-19-05 · Auditoría por cada pregunta dada de baja en cascada
1. Después de CP-19-02, la misma consulta.

**Esperado según el enunciado:** un registro por cada una de las 2 preguntas. **Resultado actual
esperado:** no se genera.

### Otros

#### CP-19-06 · Factor ya eliminado
1. Abrir el diálogo de baja de **CU19 Factor para cancelar**, eliminarlo desde otra pestaña y confirmar acá.

**Esperado:** toast "Error al eliminar – El factor ya se encuentra eliminado."
*(Este caso cambia el estado de C19-FAC-03: hacerlo al final o recargar el seed.)*

#### CP-19-07 · Impacto visible en Preguntas
1. Después de CP-19-02, ir a **Preguntas**, Competencia `CU19 Seguridad informática` → **Buscar**.

**Esperado según el enunciado:** no aparecen CU19 Contraseñas seguras ni CU19 Phishing. Si
aparecen, se confirma el desvío de CP-19-02.

## Diferencias con el enunciado

- `GestorFactores.eliminarLogicamente` solo marca `factor.eliminado`. **No hace la cascada** a las
  preguntas ni escribe en `registro_auditoria`.
- El paso 4 ("presiona cualquier tecla") se resuelve con un toast.
