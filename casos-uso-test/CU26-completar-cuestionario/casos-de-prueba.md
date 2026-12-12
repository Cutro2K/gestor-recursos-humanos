# CU 026 – Completar cuestionario: plan de pruebas

- **Actor:** candidato
- **Pantalla:** `/cuestionarios` (instrucciones → bloques de preguntas → resultado)
- **API:** `GET /api/cuestionarios/actual`, `POST /api/cuestionarios/{id}/iniciar`,
  `GET /api/cuestionarios/{id}/bloque-actual`, `POST /api/cuestionarios/{id}/bloque`, `POST /api/cuestionarios/{id}/finalizar`
- **Implementación:** completa. Los vencimientos (1.A y 1.B) se aplican al abrir el cuestionario.

## Datos del seed para este CU

Todos los cuestionarios son de la evaluación `SEED-CU26`, puesto **CU26 Analista de Datos**
(Datos CU26 S.R.L.). El modelo tiene **6 preguntas**, que forman **3 bloques de 2**:

| Competencia (mínimo) | Factor | Preguntas: el enunciado empieza con el factor |
|----------------------|--------|-----------------------------------------------|
| CU26 Estadística (6) | CU26 Probabilidad | "Probabilidad: ¿cómo calculás…?", "Probabilidad: ¿cómo elegís…?" |
| CU26 Estadística (6) | CU26 Inferencia | "Inferencia: ¿cómo interpretás…?", "Inferencia: ¿cómo planteás…?" |
| CU26 Visualización de datos (5) | CU26 Gráficos | "Gráficos: ¿cómo elegís…?", "Gráficos: ¿cómo evitás…?" |

Todas usan la opción `CU26_ESCALA`: **Malo = 0**, **Bueno = 6**, **Excelente = 10**.

Cada candidato tiene un cuestionario para una sola prueba. Todos tienen DNI.

| Candidato | DNI | Clave | Estado inicial | Prueba |
|-----------|-----|-------|----------------|--------|
| 2601 Pereyra, Agustina | `32600001` | `CU26FLJ1` | ACTIVO | CP-26-01 (flujo principal) |
| 2602 Quinteros, Benjamín | `32600002` | `CU26PTS2` | ACTIVO | CP-26-02 (puntajes) |
| 2603 Ramírez, Celeste | `32600003` | `CU26RET3` | ACTIVO | CP-26-03 (mismo orden al volver) |
| 2604 Suárez, Damián | `32600004` | `CU26VNC4` | EN_PROCESO desde hace 3 días, con 60 minutos para resolver | CP-26-04 (rama 1.A) |
| 2605 Toledo, Emilia | `32600005` | `CU26SIN5` | ACTIVO, generado hace 3 días, con 1440 minutos en ACTIVO | CP-26-05 (rama 1.B) |
| 2606 Urquiza, Facundo | `32600006` | `CU26REA6` | EN_PROCESO con el bloque 1 respondido | CP-26-06 (rama 1.C) |
| 2607 Vallejos, Gabriela | `32600007` | `CU26CAN7` | ACTIVO | CP-26-07 (rama 2.A) |
| 2608 Werner, Hernán | `32600008` | `CU26VAL8` | EN_PROCESO, sin bloques respondidos | CP-26-08 a CP-26-10 (rama 6.A) |
| 2609 Yáñez, Irene | `32600009` | `CU26MAX9` | ACTIVO con 3 de 3 accesos usados | CP-26-11 (máximo de accesos) |

Salvo 2604, 2605 y 2609, los plazos y accesos son muy amplios (1 año, 99 accesos), así que no vencen
durante las pruebas.

## Casos de prueba

Para entrar como candidato: `/login` → pestaña **Candidato** → Tipo `DNI`, número y clave de la tabla.

### Flujo principal

#### CP-26-01 · Completar un cuestionario ACTIVO de punta a punta (pasos 1 a 9)
1. Entrar con `32600001` / `CU26FLJ1`.

**Esperado (paso 1):** pantalla "Cuestionario" con "Puesto: CU26 Analista de Datos", la sección
**Instrucciones** (el texto configurado), **Tiempo máximo** (en minutos), **Accesos** ("1 de 99": el
login ya contó este acceso), el aviso de que al aceptar empieza a correr el tiempo y los botones
**Cancelar** y **Aceptar**.

2. **Aceptar** (paso 2).

**Esperado (paso 3):** el cuestionario pasa a `EN_PROCESO`, con `fecha_inicio` y 3 bloques de 2 preguntas:
```sql
SELECT estado, fecha_inicio FROM cuestionario WHERE clave_ingreso = 'CU26FLJ1';
SELECT b.numero, count(p.id) FROM bloque_cuestionario b
  JOIN pregunta_cuestionario p ON p.bloque_cuestionario_id = b.id
  JOIN cuestionario c ON c.id = b.cuestionario_id
 WHERE c.clave_ingreso = 'CU26FLJ1' GROUP BY b.numero ORDER BY 1;
```
**Esperado (paso 4):** "Bloque 1 de 3" con la barra de progreso y las 2 preguntas numeradas, con
las opciones Malo, Bueno y Excelente. El botón dice **Siguiente**.

3. Responder las 2 preguntas → **Siguiente** (pasos 5 a 7), y lo mismo en el bloque 2.

**Esperado (8.A):** se guarda cada bloque y aparece el siguiente. En el bloque 3 el botón dice **Finalizar**.

4. Responder → **Finalizar** (paso 8).

**Esperado:** toast "Cuestionario completo – El Cuestionario ha sido completado con éxito." En la
base `estado = 'COMPLETO'`, con `fecha_fin` y `puntaje_total`.

#### CP-26-02 · Observación (3): cálculo de puntajes
1. Entrar con `32600002` / `CU26PTS2` → **Aceptar**. Responder según el **comienzo del enunciado**
   (las preguntas salen mezcladas):

| Enunciado que empieza con | Respuesta |
|---------------------------|-----------|
| "Probabilidad:" (las 2) | **Excelente** (10) |
| "Inferencia:" (las 2) | **Bueno** (6) |
| "Gráficos: ¿cómo elegís…" | **Excelente** (10) |
| "Gráficos: ¿cómo evitás…" | **Malo** (0) |

2. **Finalizar** y consultar:
```sql
SELECT mc.nombre_snapshot, rc.puntaje_obtenido
FROM resultado_competencia rc JOIN modelo_competencia mc ON mc.id = rc.modelo_competencia_id
JOIN cuestionario c ON c.id = rc.cuestionario_id WHERE c.clave_ingreso = 'CU26PTS2';
SELECT puntaje_total FROM cuestionario WHERE clave_ingreso = 'CU26PTS2';
```
**Esperado** (factor = suma de ponderaciones / 2; competencia = promedio de sus factores; total =
promedio de las competencias):
- Probabilidad = (10 + 10) / 2 = **10**; Inferencia = (6 + 6) / 2 = **6**; CU26 Estadística = **8.00**
- Gráficos = (10 + 0) / 2 = **5**; CU26 Visualización de datos = **5.00**
- `puntaje_total` = (8 + 5) / 2 = **6.50**

#### CP-26-03 · Observación (1): preguntas al azar y presentación idéntica al volver
1. Entrar con `32600003` / `CU26RET3` → **Aceptar**. Anotar las 2 preguntas del bloque 1 y **Cerrar
   sesión** sin responder.
2. Volver a entrar con los mismos datos.

**Esperado:** se retoma en el bloque 1 con las **mismas preguntas en el mismo orden**. Comparado con
CP-26-01, el orden puede ser distinto (cada cuestionario se sortea por separado).

### Rama 1.A: se superó el tiempo máximo para completar

#### CP-26-04
1. Entrar con `32600004` / `CU26VNC4`.

**Esperado:** "El cuestionario quedó Incompleto" con el mensaje "Superó el tiempo máximo para
completar el cuestionario. El cuestionario quedó Incompleto." No se muestran preguntas. En la base:
```sql
SELECT estado, fecha_cambio_estado FROM cuestionario WHERE clave_ingreso = 'CU26VNC4';
```
`estado = 'INCOMPLETO'` y `fecha_cambio_estado` actualizada (1.A.1). Un nuevo login se rechaza.

### Rama 1.B: se superó el tiempo máximo en estado ACTIVO

#### CP-26-05
1. Entrar con `32600005` / `CU26SIN5`.

**Esperado:** "El cuestionario quedó Sin Contestar" con "El cuestionario superó el tiempo máximo
permitido en estado activo y quedó Sin Contestar." En la base, `estado = 'SIN_CONTESTAR'`.

### Rama 1.C: el actor ya había ingresado antes

#### CP-26-06
1. Entrar con `32600006` / `CU26REA6`.

**Esperado:** **no** se muestran las instrucciones. Se abre directamente el **bloque 2** (el
primero sin responder) y la barra muestra el avance. Responder los bloques 2 y 3 y **Finalizar**
deja el cuestionario `COMPLETO`.

### Rama 2.A: Cancelar en las instrucciones

#### CP-26-07
1. Entrar con `32600007` / `CU26CAN7` → **Cancelar**.

**Esperado:** aviso "Cancelaste el inicio del cuestionario" con "Podés volver a ingresar más tarde,
mientras te queden accesos y no venza el plazo." y el botón **Ver instrucciones**. El cuestionario
**sigue ACTIVO**, sin `fecha_inicio` y sin bloques:
```sql
SELECT estado, fecha_inicio, (SELECT count(*) FROM bloque_cuestionario b WHERE b.cuestionario_id = c.id)
FROM cuestionario c WHERE clave_ingreso = 'CU26CAN7';
```

### Rama 6.A: no respondió todas las preguntas (con `32600008` / `CU26VAL8`)

#### CP-26-08 · Ninguna respondida
1. Entrar (se abre el bloque 1 directamente) y presionar **Siguiente** sin marcar nada.

**Esperado:** "La pregunta 1 no ha sido respondida." y "La pregunta 2 no ha sido respondida."
(6.A.1). Sigue en el mismo bloque (6.A.2).

#### CP-26-09 · Se conserva lo ya respondido
1. Marcar la pregunta 1, dejar la 2 → **Siguiente**.

**Esperado:** solo se informa la pregunta 2 y la respuesta de la 1 sigue marcada.

#### CP-26-10 · Validación del servidor
1. Con el token de este candidato, enviar `POST /api/cuestionarios/{id}/bloque` con una sola respuesta.

**Esperado:** 4xx con "Debe responder todas las preguntas del bloque." y el detalle por pregunta.
No se guarda nada del bloque.

### Precondiciones del CU

| ID | Precondición | Cómo probar | Esperado |
|----|--------------|-------------|----------|
| CP-26-11 | Cantidad máxima de accesos | Entrar con `32600009` / `CU26MAX9` | "Superó la cantidad máxima de accesos permitidos: el cuestionario quedó incompleto" y estado `INCOMPLETO`. |
| CP-26-12 | Cuestionario activo o en proceso | Después de CP-26-01, entrar de nuevo con `32600001` / `CU26FLJ1` | El login se rechaza (está COMPLETO). |
| CP-26-13 | Actor autenticado | Abrir `/cuestionarios` sin sesión | Redirige a `/login`. |
| CP-26-14 | Solo su propio cuestionario | Con el token de `CU26VAL8`, llamar a `GET /api/cuestionarios/{id de CU26REA6}/bloque-actual` | 403 "No puede acceder al cuestionario de otro candidato." |

Para obtener los ids: `SELECT id, clave_ingreso FROM cuestionario WHERE clave_ingreso LIKE 'CU26%';`

### Robustez

| ID | Prueba | Esperado |
|----|--------|----------|
| CP-26-15 | Con el token de `CU26REA6` (antes de CP-26-06), reenviar el bloque 1 ya completado | "Solo puede responderse el bloque pendiente; los bloques completados no se modifican." |
| CP-26-16 | `POST /finalizar` con el token de `CU26VAL8` (bloques pendientes) | "Debe responder todos los bloques antes de finalizar el cuestionario." |
| CP-26-17 | `POST /finalizar` sobre `CU26FLJ1` después de CP-26-01 | Idempotente: devuelve el mensaje de completado sin recalcular. |
| CP-26-18 | `GET bloque-actual` con el token de `CU26CAN7` después de CP-26-07 (sigue ACTIVO) | "Debe aceptar las instrucciones para comenzar el cuestionario." |

### Requerimientos especiales

| ID | Requisito | Esperado |
|----|-----------|----------|
| CP-26-19 | Click y `Enter` tienen el mismo efecto | `Enter` sobre **Siguiente** / **Finalizar** / **Aceptar** actúa igual que el click. |
| CP-26-20 | `Shift+Tab` retrocede | El foco vuelve al control anterior (entre opciones y botones). |

## Diferencias con el enunciado

- **1.A / 1.B** se evalúan cuando el candidato abre el cuestionario. No hay proceso periódico (el
  CU 032 no está implementado).
