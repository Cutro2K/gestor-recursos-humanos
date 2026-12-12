# Casos de uso: planes de prueba

Esta carpeta tiene un plan de prueba manual (de punta a punta, desde la interfaz web) por cada
caso de uso del enunciado (`docs/Enunciado del TP 2026 ... v2026.4.1.pdf`) que **está
implementado** en el repositorio. Cada carpeta tiene un `casos-de-prueba.md` que recorre el flujo
principal y **todas las ramas alternativas** del enunciado, con los datos concretos del seed que
hay que usar en cada paso.

Cada plan termina con **"Diferencias con el enunciado"**: lo que el código hace distinto a la
especificación o no implementa. Si una prueba falla por uno de esos puntos, es un desvío conocido
y no una regresión.

## Datos de prueba: un juego de datos por caso de uso

El seed `db/02-data.sql` está armado para que **cada caso de uso tenga sus propios datos**. Ningún
dato se comparte entre casos de uso. Si una prueba cambia algo (da de baja un factor, completa un
cuestionario, importa candidatos), las pruebas de los demás casos de uso no se ven afectadas.

Convención para reconocer los datos de cada CU:

| Entidad | Formato | Ejemplo |
|---------|---------|---------|
| Código de puesto, competencia o factor | `C<nn>-PUE-xx`, `C<nn>-COMP-xx`, `C<nn>-FAC-xx` | `C16-FAC-02` |
| Nombre de puesto, competencia, factor o pregunta | empieza con `CU<nn> ` | `CU16 Empatía` |
| Opción de respuesta | `CU<nn>_...` | `CU24_FRECUENCIA` |
| N.º de candidato | el número de CU como prefijo | `2601` (CU 26) |
| Clave de cuestionario | `CU<nn>...` (8 caracteres) | `CU26FLJ1` |

Como las búsquedas son por "contiene", **buscar `CU16` en una grilla muestra solo los datos del
CU 16**.

> Dentro de un mismo CU, varias pruebas cambian datos (por ejemplo, la baja de un factor). Cada
> plan indica qué dato usar en cada prueba para que no se pisen. Para volver al estado inicial,
> recargar el seed.

## Casos de uso incluidos

| CU | Nombre | Implementación | Plan |
|----|--------|----------------|------|
| 001 | Autenticar usuario | Completa | [CU01](CU01-autenticar-usuario/casos-de-prueba.md) |
| 006 | Importar candidatos | Completa | [CU06](CU06-importar-candidatos/casos-de-prueba.md) |
| 008 | Gestionar puestos | Parcial: búsqueda y Nuevo (sin Modificar ni Eliminar) | [CU08](CU08-gestionar-puestos/casos-de-prueba.md) |
| 009 | Dar de alta puesto | Completa | [CU09](CU09-dar-de-alta-puesto/casos-de-prueba.md) |
| 012 | Gestionar competencias | Parcial: búsqueda y Nuevo (sin Modificar ni Eliminar) | [CU12](CU12-gestionar-competencias/casos-de-prueba.md) |
| 013 | Dar de alta competencia | Completa | [CU13](CU13-dar-de-alta-competencia/casos-de-prueba.md) |
| 016 | Gestionar factores | Completa | [CU16](CU16-gestionar-factores/casos-de-prueba.md) |
| 017 | Dar de alta factor | Completa | [CU17](CU17-dar-de-alta-factor/casos-de-prueba.md) |
| 018 | Modificar factor | Completa | [CU18](CU18-modificar-factor/casos-de-prueba.md) |
| 019 | Dar de baja factor | Parcial (sin cascada ni auditoría) | [CU19](CU19-dar-de-baja-factor/casos-de-prueba.md) |
| 020 | Gestionar preguntas | Completa | [CU20](CU20-gestionar-preguntas/casos-de-prueba.md) |
| 021 | Dar de alta pregunta | Completa, sin "Generar con IA" | [CU21](CU21-dar-de-alta-pregunta/casos-de-prueba.md) |
| 022 | Modificar pregunta | Completa | [CU22](CU22-modificar-pregunta/casos-de-prueba.md) |
| 023 | Dar de baja pregunta | Completa | [CU23](CU23-dar-de-baja-pregunta/casos-de-prueba.md) |
| 024 | Gestionar opciones de respuesta | Completa | [CU24](CU24-gestionar-opciones-respuesta/casos-de-prueba.md) |
| 025 | Evaluar a candidatos | Completa | [CU25](CU25-evaluar-candidatos/casos-de-prueba.md) |
| 026 | Completar cuestionario | Completa | [CU26](CU26-completar-cuestionario/casos-de-prueba.md) |
| 028 | Emitir orden de mérito | Completa (con otra forma de elegir la evaluación) | [CU28](CU28-emitir-orden-merito/casos-de-prueba.md) |
| 029 | Dar de alta opción de respuesta | Completa | [CU29](CU29-dar-de-alta-opcion-respuesta/casos-de-prueba.md) |
| 030 | Modificar opción de respuesta | Completa | [CU30](CU30-modificar-opcion-respuesta/casos-de-prueba.md) |
| 031 | Dar de baja opción de respuesta | Completa | [CU31](CU31-dar-de-baja-opcion-respuesta/casos-de-prueba.md) |

## Casos de uso excluidos (no implementados)

| CU | Nombre | Motivo |
|----|--------|--------|
| 002–005 | — | El enunciado los deja fuera del TP. |
| 007 | Exportar resultados | No hay pantalla ni endpoint. |
| 010 | Modificar puesto | `PuestoController` no expone `PUT` y la grilla no tiene botón Modificar. |
| 011 | Dar de baja puesto | Sin `DELETE` ni botón Eliminar. |
| 014 | Modificar competencia | `CompetenciaController` solo tiene alta y consulta. |
| 015 | Dar de baja competencia | Ídem. |
| 027 | Emitir reporte comparativo | No hay pantalla ni endpoint. |
| 032 | Finalizar cuestionarios (proceso batch) | No hay tarea programada. Los vencimientos se aplican cuando el candidato abre su cuestionario (ver CU 26). |
| 033 | Generar pregunta con IA | El alta de pregunta no tiene el botón "Generar con IA". |

## Entorno común

1. Levantar PostgreSQL y OpenLDAP: `docker compose up -d` (desde la raíz del repo).
2. Cargar el esquema y el seed. La primera vez lo hace Docker solo, al crear el volumen. Para
   **recargar el seed** (vuelve todo al estado inicial; el script vacía las tablas antes de insertar):
   ```bash
   docker exec -i gestor-recursos-humanos-postgres-1 psql -U postgres -d deso_db -v ON_ERROR_STOP=1 < db/02-data.sql
   ```
3. Levantar la API (`api/`, puerto 8080) y el frontend (`frontend/`, puerto 3000).
4. Abrir `http://localhost:3000`.

### Consultores (comunes a todos los CU)

| Usuario | Contraseña | Estado |
|---------|------------|--------|
| `ADMIN` | `admin123` | Activo: usarlo en todos los CU del consultor. |
| `CONSULTOR2` | `pass456` | Inactivo en la base: el login debe rechazarlo. |

### Convenciones de los planes

- **CP-XX-NN** identifica cada caso de prueba (XX = número de CU).
- Cada plan empieza con una tabla **"Datos del seed para este CU"** y cada prueba dice qué dato usar.
- "Rama" cita la numeración del flujo del enunciado (p. ej. `2.A`, `5.B.1`).
- Las verificaciones en la base usan SQL contra `deso_db`, por ejemplo con
  `docker exec -it gestor-recursos-humanos-postgres-1 psql -U postgres -d deso_db`.
