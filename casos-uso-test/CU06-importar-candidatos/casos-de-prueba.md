# CU 006 – Importar candidatos: plan de pruebas

- **Actor:** consultor (`ADMIN` / `admin123`)
- **Pantalla:** `/candidatos` → **Importar candidatos** (diálogo de 3 pasos: *Seleccionar archivo → Revisar filas → Resultado*)
- **API:** `POST /api/candidatos/previsualizar`, `POST /api/candidatos/importar`, `GET /api/candidatos`
- **Implementación:** completa. Agrega una previsualización antes de confirmar.

## Datos del seed para este CU

| N.º | Candidato | Documento | Uso |
|-----|-----------|-----------|-----|
| 601 | Castro, Mariano | DNI `30600601` | Se **actualiza** con `alta-actualiza-baja.csv`. |
| 602 | Díaz, Paula | DNI `30600602` | Se **da de baja** con `alta-actualiza-baja.csv`. |
| 603 | Romero, Ezequiel | DNI `30600603` | Dueño del documento que provoca "El documento pertenece a otro número de candidato." |
| 604 | Molina, Rocío | DNI `30600604` | Se actualiza con `actualizar-por-numero.csv`. |

## Archivos de prueba (en esta carpeta)

| Archivo | Contenido |
|---------|-----------|
| `alta-actualiza-baja.csv` | Alta de 6001 Fernández Lucía, actualización de 601 (nombre "Mariano José", escolaridad Posgrado) y baja de 602. |
| `actualizar-por-numero.csv` | 604 con nombre "Rocío Belén", otro email y escolaridad Posgrado. |
| `errores-por-fila.csv` | 1 fila válida (6101) y una fila inválida por cada regla de validación. |
| `todas-rechazadas.csv` | 2 filas, las dos inválidas. |
| `solo-encabezado.csv` | Solo la fila de encabezado. |
| `encabezado-invalido.csv` | Encabezado y filas separados por `,`. |
| `vacio.csv` | Archivo de 0 bytes. |
| `no-es-csv.txt` | Extensión incorrecta. |

Todos están en UTF-8, separados por `;` y con el encabezado
`Nro candidato;Apellido;Nombre;Nro documento;Tipo documento;Fecha de nacimiento;Género;Nacionalidad;Email;Escolaridad;Eliminado`.

## Casos de prueba

### Flujo principal

#### CP-06-01 · Importación con alta, actualización y baja (pasos 1 a 6)
1. Ir a **Candidatos**, buscar Apellido `castro` y verificar que 601 se llama "Mariano". Limpiar.
2. Presionar **Importar candidatos** (paso 2).
3. Seleccionar `alta-actualiza-baja.csv` (paso 3).

**Esperado:** la previsualización muestra Altas 1, Actualizaciones 1, Bajas 1, Rechazadas 0.

4. Presionar **Finalizar importación**.

**Esperado:**
- Mientras procesa se ve "Importando…" y "Guardando las filas válidas. Esperá a que termine." (indicador de avance).
- Paso *Resultado*: "Importación completada" con Altas = 1, Actualizaciones = 1 y Bajas = 1 (paso 4).
- Toast "Importación completada – 3 filas procesadas correctamente."
5. **Cerrar** (paso 5).

**Esperado (paso 6):** en la grilla aparece Fernández, Lucía (6001), Castro figura como "Mariano
José" y Díaz, Paula ya no se lista. En la base, 602 queda con baja lógica:
```sql
SELECT nro_candidato, nombre, escolaridad, eliminado FROM candidato WHERE nro_candidato IN (601, 602, 6001);
```

#### CP-06-02 · El n.º de candidato es la clave única (observación)
1. Importar `actualizar-por-numero.csv`.

**Esperado:** 1 actualización, 0 altas. El 604 pasa a "Rocío Belén" con el email
`rocio.belen@cu06.test`. No se crea otro candidato.

#### CP-06-03 · Importar otro archivo desde el resultado
1. Terminar una importación y presionar **Importar otro archivo**.

**Esperado:** vuelve a *Seleccionar archivo* con el diálogo limpio.

### Cancelar (observación: en cualquier paso se puede cancelar)

#### CP-06-04 · Cancelar antes de elegir archivo
**Esperado:** se cierra el diálogo y no hay llamadas a `/importar`.

#### CP-06-05 · Cancelar en la previsualización
1. Cargar `alta-actualiza-baja.csv` y, en *Revisar filas*, presionar **Cancelar**.

**Esperado:** se cierra el diálogo y **no cambia nada** (601 sigue "Mariano", 602 sigue activo y
6001 no existe). El texto del pie dice "Todavía no se guardaron cambios.".
*(Si ya se hizo CP-06-01, recargar el seed antes.)*

### Validaciones del archivo completo

#### CP-06-06
| Archivo | Esperado |
|---------|----------|
| `no-es-csv.txt` | Toast "No se pudo procesar el archivo – El archivo debe tener extensión .csv." |
| Seleccionar dos archivos a la vez | "Seleccioná un solo archivo CSV por importación." |
| `vacio.csv` | "El archivo está vacío." |
| `solo-encabezado.csv` | Aviso "El archivo no contiene candidatos – Solo encontramos el encabezado…" |
| `encabezado-invalido.csv` | Error que indica que el encabezado debe tener cada columna una vez, separadas por `;`. |
| `alta-actualiza-baja.csv` guardado como ANSI/Latin-1 (con un editor) | "El archivo CSV debe estar codificado en UTF-8." |
| Cualquier archivo de más de 2 MiB | "El archivo supera el máximo de 2 MiB." |

### Errores por fila (la fila se rechaza y las demás se importan)

#### CP-06-07 · `errores-por-fila.csv`
1. Cargar `errores-por-fila.csv`.

**Esperado en la previsualización:** Altas 1 (6101) y el resto **Rechazadas**, con estos motivos
(pestaña *Rechazadas* y "Resumen de errores por campo"):

| Fila del CSV | Error | Mensaje esperado (campo – problema) |
|--------------|-------|-------------------------------------|
| 6102 Gil | 10 columnas | registro – "Se esperaban 11 columnas y se recibieron 10." |
| 6103 (sin apellido) | Apellido vacío | Apellido – "El campo es obligatorio." |
| `abc` Ruiz | N.º no numérico | Nro candidato – "Debe ser un entero positivo dentro del rango de Long." |
| 6105 Vera | Tipo `CI` | Tipo documento – "Debe ser DNI, LE, LC o PP." |
| 6106 Paz | Fecha `15/06/1994` | Fecha de nacimiento – "Debe ser una fecha válida con formato aaaa-mm-dd." |
| 6107 Rey | Género `X` | Género – "Debe ser H o M." |
| 6108 Sol | Eliminado `Si` | Eliminado – "Debe ser True o False." |
| 6109 Luz | Email `sin-arroba` | Email – "El email no es válido." |
| 6110 Mar (dos filas) | N.º repetido | Nro candidato – "El número está repetido en el CSV." (en las dos) |
| 6112 Cruz / 6113 Cruz | Mismo DNI `36100012` | Nro documento – "El tipo y número de documento están repetidos en el CSV." |
| 6199 Nadie | Baja de un n.º inexistente | Nro candidato – "No existe un candidato con ese número para eliminar." |
| 6114 Romero | DNI `30600603` (es de 603) | Nro documento – "El documento pertenece a otro número de candidato." |
| 6115 (apellido de 51 letras) | Longitud | Apellido – "Debe tener como máximo 50 caracteres." |

2. **Finalizar importación**.

**Esperado:** toast "Importación finalizada – 1 filas procesadas y N rechazadas.". El resultado
sale con variante informativa y la tabla **Errores por fila**. En la base solo se agrega 6101.

#### CP-06-08 · Todas las filas rechazadas
1. Importar `todas-rechazadas.csv`.

**Esperado:** "No se importaron candidatos". No cambia nada en la base.

## Grilla de candidatos (soporte del CU)

| ID | Prueba | Esperado |
|----|--------|----------|
| CP-06-09 | Apellido `omer` | Lista a Romero, Ezequiel (búsqueda por "contiene"). |
| CP-06-10 | N.º de candidato `abc` | Toast "Revisá el número de candidato – Ingresá un número de candidato entero y positivo." |
| CP-06-11 | Apellido `zzz` | "Sin coincidencias – No se encontraron resultados para los criterios ingresados." |

## Diferencias con el enunciado

- Se agrega una **previsualización** antes de importar y se informan también las **rechazadas**.
- La selección de "carpeta del sistema operativo" (paso 2) se hace con el selector de archivos del navegador o arrastrando el archivo.
- El botón "Aceptar" del paso 5 se llama **Cerrar**.
