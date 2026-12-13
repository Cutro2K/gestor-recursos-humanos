# CU 025 – Evaluar a candidatos: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/evaluaciones`, asistente de 3 pasos: **Candidatos a evaluar → Función o puesto → Confirmación y claves**
- **API:**
  - `GET /api/candidatos` (búsqueda)
  - `POST /api/evaluaciones/verificacion-candidatos` (paso 6 / 6.A: 204 o 409)
  - `GET /api/evaluaciones/puestos` (paso 8)
  - `GET /api/evaluaciones/puestos/{id}/competencias` (paso 9 / 9.A)
  - `POST /api/evaluaciones` (pasos 12 y 13)
  - `GET /api/evaluaciones/{id}/claves` (pasos 15 a 17, Excel `.xls`)
- **Implementación:** completa.

## Datos del seed para este CU

### Puestos

| Puesto | Competencias (mínimo) | ¿Evaluable? |
|--------|-----------------------|-------------|
| **CU25 Coordinador de Proyectos** (`C25-PUE-01`, Consultora CU25) | CU25 Planificación de proyectos (6.5): factor Cronogramas con 2 preguntas y factor Presupuestos con 1. CU25 Comunicación efectiva (5): factor Expresión oral con 2 preguntas. | **Sí** |
| **CU25 Arquitecto de Software** (`C25-PUE-02`, Consultora CU25) | CU25 Planificación de proyectos (7), CU25 Arquitectura de sistemas (8): sin factores. CU25 Ética profesional (6): su único factor tiene 1 pregunta. | **No** (rama 9.A) |

### Candidatos (cada uno se usa en una sola prueba que genera cuestionarios)

| N.º | Candidato | Situación | Se usa en |
|-----|-----------|-----------|-----------|
| 2501 | Gómez, Valentina | Sin cuestionarios | CP-25-01 (flujo principal) |
| 2502 | Herrera, Tomás | Sin cuestionarios | CP-25-01 |
| 2506 | Luna, Diego (PP `PP250006`) | Cuestionario **COMPLETO**: se puede volver a evaluar | CP-25-01 |
| 2503 | Ibarra, Lucía | Sin cuestionarios. **Nunca se llega a Finalizar con ella.** | Ramas 4.A, 5.A, 9.A, 10.A |
| 2504 | Juárez, Pedro | Cuestionario **ACTIVO** (clave `CU25ACT4`) | Rama 6.A |
| 2505 | Kramer, Elena | Cuestionario **EN_PROCESO** (clave `CU25PRC5`) | Rama 6.A |
| 2507 | Méndez, Camila | Sin cuestionarios | Rama 14.A |
| 2508 | Navarro, Bruno | Sin cuestionarios | Rama 16.A |
| 2509 | Ortiz, Abril | Sin cuestionarios | Rama 12.A (Cancelar) |
| 2510 | Paz, Joaquín | Sin cuestionarios | Revalidación al finalizar (CP-25-10) |
| 2511 | Zárate, Inés | Dada de baja | No debe aparecer en la búsqueda |

Para listar todos: en el paso 1, buscar N.º de candidato o Apellido. Los apellidos de este CU
empiezan con G…P y Z.

Navegador: Chrome o Edge, para probar el selector "Guardar como" (en Firefox y Safari el archivo se
descarga directamente).

## Casos de prueba

### Flujo principal

#### CP-25-01 · Evaluación completa con exportación a Excel (pasos 1 a 18)
1. En el menú, ir a **Evaluaciones** (paso 1).

**Esperado (paso 2):** paso "Candidatos a evaluar" con los filtros **Apellido**, **Nombre** y
**N.º de candidato**.

2. Buscar Apellido `gómez` (paso 3), tildar **Gómez, Valentina** y presionar **Agregar** (paso 4).

**Esperado (paso 5):** pasa a la grilla **Candidatos a evaluar**.

3. Repetir con Apellido `herrera` (Herrera, Tomás) y N.º de candidato `2506` (Luna, Diego).
4. **Siguiente** (paso 6).

**Esperado:** "Verificando…" y se avanza al paso "Función o puesto" (paso 7). Luna no se rechaza:
su cuestionario anterior está COMPLETO.

5. Elegir **CU25 Coordinador de Proyectos** (paso 8).

**Esperado (pasos 8 y 9):** el nombre del puesto, la empresa Consultora CU25 y la tabla de
**Competencias requeridas**: CU25 Comunicación efectiva (5) y CU25 Planificación de proyectos (6.5).
No aparece el diálogo de 9.A.

6. **Siguiente** (paso 10).

**Esperado (paso 11):** paso "Confirmación y claves" con la lista ordenada por apellido (Gómez,
Herrera, Luna): Apellido, Nombre, Tipo de documento, N.º de documento y Clave de ingreso. Botones
**Volver**, **Cancelar** y **Finalizar**.

7. **Finalizar** (paso 12).

**Esperado (paso 13):** "Generando cuestionarios…" y después el diálogo "Evaluación generada" con
"Se generaron 3 cuestionarios en estado activo. ¿Desea exportar la lista de candidatos con sus
claves a un archivo Excel?" y los botones **No** y **Sí, exportar**. La tabla ya muestra las claves.

8. **Sí, exportar** (paso 14).

**Esperado (paso 15):** selector "Guardar como" con el nombre sugerido
`aaaa-mm-dd-hh-mm-CU25CoordinadorDeProyectos.xls` (fecha y hora de la generación; el puesto sin
acentos ni espacios y con cada palabra en mayúscula inicial).

9. Elegir una carpeta y **Guardar** (pasos 16 y 17).

**Esperado (paso 18):** toast "Cuestionarios generados correctamente – Las claves se guardaron en
el archivo …xls." y vuelta a `/`. El `.xls` tiene la función o puesto (con la empresa), la fecha de
generación y las columnas Apellido, Nombre, Tipo de documento, Nro. de documento y Clave de ingreso
para los 3 candidatos.

**Verificación en la base:**
```sql
SELECT ca.nro_candidato, c.clave_ingreso, c.estado, c.cantidad_accesos
FROM cuestionario c JOIN candidato ca ON ca.id = c.candidato_id
WHERE c.evaluacion_id = (SELECT max(id) FROM evaluacion) ORDER BY 1;

SELECT mc.codigo_snapshot, mf.codigo_snapshot, count(mp.id) AS preguntas
FROM evaluacion e JOIN modelo_evaluacion me ON me.evaluacion_id = e.id
JOIN modelo_competencia mc ON mc.modelo_evaluacion_id = me.id
LEFT JOIN modelo_factor mf ON mf.modelo_competencia_id = mc.id
LEFT JOIN modelo_pregunta mp ON mp.modelo_factor_id = mf.id
WHERE e.id = (SELECT max(id) FROM evaluacion) GROUP BY 1, 2 ORDER BY 1, 2;
```
- 3 cuestionarios (2501, 2502 y 2506), `ACTIVO` y con `cantidad_accesos = 0`.
- El modelo congelado tiene `C25-COMP-01` con **solo** `C25-FAC-01` (Presupuestos, con 1 pregunta,
  queda afuera) y `C25-COMP-02` con `C25-FAC-03`, cada uno con 2 preguntas.

#### CP-25-02 · Requerimiento: formato de la clave
**Esperado:** cada clave de CP-25-01 tiene **8 caracteres**, con **letras y dígitos** y sin I, O, 0
ni 1. Las claves no se repiten.

#### CP-25-03 · Las claves generadas sirven para entrar
1. En `/login` → **Candidato**: `DNI` `32500001` con la clave de Gómez.

**Esperado:** ingresa a `/cuestionarios` con las instrucciones de CU25 Coordinador de Proyectos.

### Rama 4.A: no se seleccionaron candidatos (con 2503 Ibarra)

#### CP-25-04 · Agregar sin selección
1. Buscar `ibarra` y, sin tildar, presionar **Agregar**.

**Esperado:** toast "No hay candidatos seleccionados – Debe seleccionar uno o más candidatos.". El
asistente sigue en el paso 4.

#### CP-25-05 · Siguiente con la grilla "Candidatos a evaluar" vacía
**Esperado:** toast "No hay candidatos para evaluar – Debe seleccionar al menos un candidato de la
grilla para continuar."

#### CP-25-06 · Candidato dado de baja
1. Buscar Apellido `zárate`.

**Esperado:** no aparece Zárate, Inés (2511).

### Rama 5.A: quitar candidatos

#### CP-25-07
1. Agregar a Ibarra (2503) y a Ortiz (2509). Tildar a Ortiz en **Candidatos a evaluar** → **Quitar**.

**Esperado:** Ortiz sale de la grilla (5.A.1) y se puede seguir agregando (5.A.2).

#### CP-25-08 · Quitar sin selección
1. Con Ibarra en la grilla **Candidatos a evaluar** y sin tildar a nadie, presionar **Quitar**.

**Esperado:** toast "No hay candidatos seleccionados – Seleccioná uno o más candidatos de la grilla
Candidatos a evaluar para quitarlos."

### Rama 6.A: candidatos con cuestionarios activos o en proceso

#### CP-25-09 · Un candidato
1. Agregar a **Juárez, Pedro** (2504) → **Siguiente**.

**Esperado:** el diálogo "Cuestionarios activos existentes" dice "El candidato Juárez, Pedro posee
un cuestionario activo o en proceso y no puede ser evaluado nuevamente.", la indicación "Quitá a
esos candidatos de la grilla Candidatos a evaluar para continuar." y el botón **Aceptar**. Al
cerrarlo, el asistente sigue en el paso 4 (6.A.2).

#### CP-25-10 · Varios candidatos
1. Agregar a Juárez (2504), Kramer (2505) e Ibarra (2503) → **Siguiente**.

**Esperado:** "Los siguientes candidatos poseen cuestionarios activos o en proceso y no pueden ser
evaluados nuevamente: Juárez, Pedro; Kramer, Elena." Ibarra no figura.

#### CP-25-11 · Revalidación al finalizar
1. Pestaña A: agregar a **Paz, Joaquín** (2510), elegir CU25 Coordinador de Proyectos y llegar al paso 11 sin finalizar.
2. Pestaña B: hacer la misma evaluación para Paz y **Finalizar** (responder **No** a exportar).
3. Volver a la pestaña A y presionar **Finalizar**.

**Esperado:** toast "No se pueden evaluar los candidatos" con el mensaje de 6.A para Paz, Joaquín.
La pestaña A no genera nada (solo existe la evaluación de la pestaña B).

### Rama 9.A: competencias sin factores evaluables

#### CP-25-12
1. Con Ibarra (2503), avanzar al paso "Función o puesto" y elegir **CU25 Arquitecto de Software**.

**Esperado:** el diálogo "Competencias que no pueden ser evaluadas" dice que el puesto tiene
competencias sin ningún factor con al menos 2 preguntas activas y lista **CU25 Arquitectura de
sistemas** y **CU25 Ética profesional** (9.A.1). CU25 Planificación de proyectos **no** figura
(su factor Cronogramas tiene 2 preguntas). Al presionar **Aceptar** (9.A.2), el diálogo se cierra,
el asistente sigue en el paso "Función o puesto" con el combo en "Seleccionar función o puesto…" y
Ibarra sigue en la lista de candidatos. Escape o un clic fuera del diálogo tienen el mismo efecto
que **Aceptar**.

2. Elegir **CU25 Coordinador de Proyectos**.

**Esperado:** se muestran sus competencias con la ponderación requerida, sin el diálogo de 9.A, y
se puede seguir con **Siguiente**.

> El caso "un puesto deja de ser evaluable por la baja de una pregunta" se prueba en el CU 023
> (CP-23-02), con sus propios datos.

### Rama 10.A: no se seleccionó función

#### CP-25-13
1. Con Ibarra, en el paso "Función o puesto", presionar **Siguiente** sin elegir puesto.

**Esperado:** "Debe seleccionar una función o puesto." y el asistente sigue en el paso 8.

### Rama 12.A: Cancelar

#### CP-25-14
1. Agregar a **Ortiz, Abril** (2509), elegir CU25 Coordinador de Proyectos y, en "Confirmación y
   claves", presionar **Cancelar**.

**Esperado:** vuelve a `/` y no se crea ninguna evaluación:
```sql
SELECT count(*) FROM cuestionario c JOIN candidato ca ON ca.id = c.candidato_id WHERE ca.nro_candidato = 2509;
```
devuelve 0.

#### CP-25-15 · Volver entre pasos
**Esperado:** **Volver** en los pasos 2 y 3 regresa al paso anterior y conserva lo seleccionado.

### Rama 14.A: no exportar

#### CP-25-16
1. Evaluar a **Méndez, Camila** (2507) para CU25 Coordinador de Proyectos → **Finalizar** → **No**.

**Esperado:** toast "Evaluación generada – Se generó 1 cuestionario para CU25 Coordinador de
Proyectos.". Las claves quedan a la vista con los botones **Ir al inicio** y **Exportar a Excel**.
La evaluación ya está guardada.

### Rama 16.A: cancelar el "Guardar como"

#### CP-25-17
1. Evaluar a **Navarro, Bruno** (2508) → **Finalizar** → **Sí, exportar** y, en el selector de
   archivos, **Cancelar**.

**Esperado:** vuelve a la pregunta de exportación (paso 14) sin errores. Se puede volver a elegir
**Sí, exportar** o **No**.

## Diferencias con el enunciado

- **Paso 11:** las claves se ven recién **después** de Finalizar, porque se generan al guardar.
- La rama 14.A no termina el CU automáticamente: quedan las claves a la vista con **Ir al inicio**.
- **Rama 9.A.3:** el CU no finaliza. Al aceptar el aviso se deselecciona el puesto para que el
  actor elija otro, así no se pierden los candidatos ya elegidos (PR #37).
