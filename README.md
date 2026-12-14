# Sistema de Gestión de Recursos Humanos — TP Desarrollo de Software 2026

Repositorio oficial del Trabajo Práctico de la cátedra **Desarrollo de Software (2026)**. El sistema implementa la gestión de puestos, competencias, factores, preguntas, evaluación de candidatos y emisión de orden de mérito mediante una arquitectura separada en **Backend REST API (Java + Spring Boot)** y **Frontend Web (Next.js + React)**.

---

## Integrantes del Grupo

* **Cutro Tomás Nehuén** — 29752 / tomascutro18@gmail.com
* **Gonzalez Bustamante Joaquin** — 29834 / joaquin200589@gmail.com
* **Yoris Bertschi Thiago** — 29976 / thiagoyorisbertschi@gmail.com
* **Pighin, José Pablo** — 29903 / josepighin311005@gmail.com

---

## Estructura del Repositorio

```text
gestor-recursos-humanos/
├── api/                 # Backend REST API en Java + Spring Boot (Puerto 8080)
├── casos-uso-test/      # Planes de prueba manual, uno por caso de uso
├── db/                  # Scripts SQL de creación de esquema y carga de datos (seed)
│   ├── 01-schema.sql    # Creación de tablas y relaciones
│   └── 02-data.sql      # Datos de prueba para todos los Casos de Uso
├── diagramas/           # Diagramas de clases, secuencia, entidad-relación, despliegue y API
├── frontend/            # Aplicación Web en Next.js + TypeScript (Puerto 3000)
├── git-conventions/     # Guías de flujo de trabajo (Conventional Commits y Branches)
├── ldap/                # Configuración y usuarios iniciales para OpenLDAP (CU-01)
├── scripts/             # Scripts utilitarios (ej. generación de claves JWT RSA)
├── scrum/               # Backlog del proyecto (importación a Jira)
└── docker-compose.yml   # Orquestación de PostgreSQL y OpenLDAP
```

---

## Requisitos Previos

Asegúrese de tener instaladas las siguientes herramientas antes de levantar el proyecto:

* **Java JDK:** Versión 25 (o superior compatible con la configuración de `api/pom.xml`)
* **Maven:** Incluido mediante el wrapper `./mvnw` dentro de `/api` (no requiere instalación global)
* **Docker y Docker Compose:** Para levantar los servicios de base de datos (PostgreSQL 16) y directorio de usuarios (OpenLDAP).
* **OpenSSL:** Necesario para generar el par de claves RSA/JWT mediante el script provisto (incluido de forma estándar en Linux/macOS y en Git Bash para Windows).
* **Node.js:** Versión 22.12 o superior (junto con `npm`); se recomienda Node.js 24 para el frontend y ReactUILib.

---

## Inicio rápido

Desde la raíz del proyecto, en este orden (cada paso se explica en su sección):

```bash
docker compose up -d                          # 1. PostgreSQL + OpenLDAP, con el seed cargado
./scripts/generar-claves-jwt.sh               # 2. Clave para firmar los JWT (solo la primera vez)
cd api && ./mvnw spring-boot:run              # 3. Backend en http://localhost:8080
cd frontend && npm install && npm run dev     # 4. Frontend en http://localhost:3000 (en otra terminal)
```

Para entrar al sistema en `http://localhost:3000`:

* **Consultor:** usuario `ADMIN`, contraseña `admin123`.
* **Candidato:** tipo `DNI`, número `30100101`, clave `CU01ACT1` (cuestionario activo del seed de CU 01).

---

## 1. Servicios de Base de Datos y Autenticación (Docker / PostgreSQL / OpenLDAP)

El repositorio provee una configuración completa en `docker-compose.yml` que levanta los dos servicios requeridos por el backend:

1. **PostgreSQL 16** (puerto `5432`): Base de datos relacional del sistema (`deso_db`). Al crearse el contenedor por primera vez, ejecuta automáticamente los scripts de inicialización `db/01-schema.sql` (tablas y restricciones) y `db/02-data.sql` (datos de prueba para todos los Casos de Uso).
2. **OpenLDAP** (puerto `389`): Directorio corporativo LDAP necesario para autenticar consultores (CU-01), precargado con los datos de `ldap/`.

Para iniciar ambos servicios en segundo plano, ejecute desde la raíz del proyecto:

```bash
docker compose up -d
```

### Comandos útiles de Docker Compose

* **Ver el estado de los contenedores:**
  ```bash
  docker compose ps
  ```
* **Ver logs de los servicios:**
  ```bash
  docker compose logs -f
  ```
* **Detener los servicios (conservando los datos):**
  ```bash
  docker compose down
  ```
* **Reiniciar y restablecer la base de datos desde cero:**
  ```bash
  docker compose down -v
  docker compose up -d
  ```
  *(El flag `-v` elimina el volumen persistente de PostgreSQL, forzando la re-ejecución de los scripts de seed).*
* **Recargar solo el seed, con el contenedor ya creado** (vuelve todos los datos al estado inicial; el script vacía las tablas antes de insertar):
  ```bash
  docker exec -i gestor-recursos-humanos-postgres-1 psql -U postgres -d deso_db -v ON_ERROR_STOP=1 < db/02-data.sql
  ```

El contenido del seed se describe en la [sección 6](#6-datos-de-prueba-por-caso-de-uso).

---

## 2. Configuración y Ejecución del Backend (`/api`)

### Generación obligatoria de Claves JWT (Pre-requisito de arranque)

Antes de iniciar el backend por primera vez, **es indispensable generar la clave privada RSA** que utiliza Spring Boot (`ClaveFirma`) para firmar los tokens JWT en la sesión de los consultores (CU-01).

Dado que el directorio `api/keys/` está ignorado en Git por motivos de seguridad, cada desarrollador debe generar su clave localmente ejecutando el script provisto desde la raíz del proyecto:

```bash
./scripts/generar-claves-jwt.sh
```
*(En Windows: ejecutar desde Git Bash o terminal WSL)*.

Este script creará la clave RSA en `api/keys/jwt-private.pem`.

> **Importante:** Si omite este paso, Spring Boot fallará al iniciar con el siguiente error:  
> `NoSuchFileException: keys/jwt-private.pem`  
> `UnsatisfiedDependencyException: Error creating bean with name 'claveFirma'`

### Aviso importante sobre Variables de Entorno

El archivo [`api/src/main/resources/application.properties`](api/src/main/resources/application.properties) está configurado utilizando variables de entorno con **valores por defecto**:

| Variable de Entorno | Descripción | Valor por Defecto (si no se define) |
| :--- | :--- | :--- |
| `DB_URL` | URL JDBC de conexión a PostgreSQL | `jdbc:postgresql://localhost:5432/deso_db` |
| `DB_USERNAME` | Usuario del motor PostgreSQL | `postgres` |
| `DB_PASSWORD` | Contraseña del usuario PostgreSQL | `postgres` |

> **Nota:** El contenedor de PostgreSQL de `docker-compose.yml` se crea con las mismas variables `DB_USERNAME` y `DB_PASSWORD` (por defecto `postgres` / `postgres`) y publica el puerto `5432`, así que con los valores por defecto **no hace falta configurar ninguna variable de entorno**.  
> Si quiere otras credenciales, defínalas antes de crear el contenedor y en la terminal donde inicie el backend (sin modificar `application.properties`). Si el contenedor ya existía, recréelo con `docker compose down -v` para que tome el usuario nuevo:
> ```bash
> export DB_USERNAME=mi_usuario
> export DB_PASSWORD=mi_contraseña
> docker compose up -d
> ```

### Levantar el servidor Backend

Desde una terminal, sitúese en la carpeta `api/` y ejecute el wrapper de Maven:

```bash
cd api
./mvnw spring-boot:run
```
*(En Windows: `mvnw.cmd spring-boot:run`)*

* El servidor quedará escuchando en: **`http://localhost:8080`**

### Ejecutar los tests (JUnit 5 + Mockito)

Para correr la suite completa:

```bash
cd api
./mvnw clean test
```

La suite incluye los tests unitarios de servicio, los de controladores y algunos tests de integración (`ApiApplicationTests` y los `*IntegrationTests`) que se conectan a PostgreSQL, así que **los contenedores tienen que estar levantados** (`docker compose up -d`).

Al terminar, JaCoCo deja el reporte de cobertura en `api/target/site/jacoco/index.html`. Para medir solo los tests unitarios de la capa de servicio (sin base de datos), usar el comando de la [sección 5.2](#52-cobertura-de-tests-unitarios-en-la-capa-de-servicio-requisito-10).

### Generación de preguntas con IA (opcional)

El botón **Generar con IA** del alta de pregunta (CU 21, [GENERAR CON IA] en el TP1) completa el nombre, el enunciado, la descripción y los puntajes con un **borrador** redactado por un modelo de lenguaje local servido por [Ollama](https://ollama.com), a través de Spring AI. Se habilita al elegir el factor y la opción de respuesta. El borrador no se guarda: el consultor lo revisa y lo guarda con el alta normal, que vuelve a validar todo. Sin Ollama la API arranca y funciona igual; solo falla la generación (el botón muestra "Generación con IA no disponible").

Endpoint: `POST /api/preguntas/borrador` con `{ "factorId", "opcionRespuestaId" }`. Requiere sesión de consultor y devuelve un `PreguntaDTO` sin `id`, con ponderaciones que suman 10. Errores: 401 sin sesión, 404 si el factor o la opción no existen, 422 si el modelo no generó una pregunta válida en `IA_INTENTOS` intentos y 503 si Ollama no responde o no tiene el modelo.

| Modelo | Uso | Memoria aprox. | Tiempo por pregunta* |
| :--- | :--- | :--- | :--- |
| `qwen3.5:4b` | Por defecto. Pensado para servidores modestos. | ~4,5 GB | ~5 s |
| `qwen3.5:9b-nvfp4` | Opcional. Más preciso en preguntas técnicas. | ~8 GB | ~7,5 s |

\* Medido en una Mac con Apple Silicon (memoria unificada). En una PC, la memoria es VRAM si el modelo corre en la GPU o RAM si corre en CPU (más lento, pero funciona). Las etiquetas `nvfp4` solo corren en Mac; en Windows o Linux use las variantes GGUF, por ejemplo `qwen3.5:9b-q4_K_M`.

```bash
ollama pull qwen3.5:4b
```

Variables de entorno:

| Variable | Valor por defecto | Descripción |
| :--- | :--- | :--- |
| `OLLAMA_URL` | `http://localhost:11434` | Dirección de Ollama. Puede estar en otra máquina. |
| `IA_MODELO` | `qwen3.5:4b` | Modelo a usar. |
| `IA_TEMPERATURA` | `0.7` | Variedad de las respuestas. |
| `IA_INTENTOS` | `3` | Propuestas que se piden hasta que una cumpla las reglas del alta. |

**Ollama en otra máquina:** Ollama no tiene autenticación, así que **no exponga el puerto 11434 a internet**. Conecte las dos máquinas por una red privada (por ejemplo Tailscale), inicie Ollama en el servidor con `OLLAMA_HOST=0.0.0.0` y apunte `OLLAMA_URL` a la IP privada de esa máquina.

Para evaluar la calidad del modelo contra los datos de ejemplo (no corre en el build normal):

```bash
cd api
./mvnw test -Dtest=GeneracionPreguntasEvaluacionTests -Dia.evaluar=true -Dia.modelo=qwen3.5:4b
```

El resultado queda en `api/target/ia-evaluacion-<modelo>.md`.

---

## 3. Configuración y Ejecución del Frontend (`/frontend`)

1. Abra una nueva terminal y sitúese en la carpeta `frontend/`:

   ```bash
   cd frontend
   ```

2. Instale las dependencias de Node.js (solo necesario la primera vez o cuando cambie `package.json`):

   ```bash
   npm install
   ```

   Además de Next.js, React y Tailwind CSS, el frontend usa `react-ui-lib`
   (componentes de interfaz, instalada desde `react-ui-lib-0.1.4.tgz`) y
   [`motion`](https://motion.dev) (animaciones; es la continuación de framer-motion
   y se importa desde `motion/react`). `react-ui-lib` también depende de `motion`:
   mantené ambas en la misma versión para que npm instale una sola copia.

3. *(Opcional)* Si el backend no corre en la URL por defecto (`http://localhost:8080/api`), puede crear un archivo `.env.local` dentro de `frontend/` definiendo:

   ```env
   NEXT_PUBLIC_API_URL=http://localhost:8080/api
   ```

4. Inicie el servidor de desarrollo de Next.js:

   ```bash
   npm run dev
   ```

* La aplicación web estará disponible en el navegador en: **`http://localhost:3000`**

---

## 4. Casos de Uso y Endpoints de la API REST

A continuación se listan los Casos de Uso implementados y sus respectivos endpoints en el backend (`http://localhost:8080`):

| Caso de Uso | Método HTTP | Endpoint | Descripción |
| :--- | :---: | :--- | :--- |
| **CU 01:** Autenticar consultor | `POST` | `/api/auth/consultor` | Valida usuario y contraseña de un consultor (LDAP + tabla `consultor`). |
| **CU 01:** Autenticar candidato | `POST` | `/api/auth/candidato` | Valida tipo y número de documento y la clave del cuestionario. |
| **CU 01:** Refrescar sesión | `POST` | `/api/auth/refresco` | Emite un nuevo token de acceso a partir del token de refresco. |
| **CU 01:** Cerrar sesión | `POST` | `/api/auth/logout` | Invalida la sesión actual. |
| **CU 01:** Claves públicas | `GET` | `/api/auth/jwks.json` | Claves públicas (JWKS) para verificar los tokens. |
| **CU 06:** Previsualizar candidatos | `POST` | `/api/candidatos/previsualizar` | Recibe el CSV multipart y clasifica las filas sin guardar cambios. |
| **CU 06:** Importar candidatos | `POST` | `/api/candidatos/importar` | Confirma el CSV multipart, importa filas válidas e informa rechazos. |
| **CU 06 / CU 25:** Listar candidatos | `GET` | `/api/candidatos` | Lista candidatos activos con filtros y paginación por cursor. |
| **CU 08:** Listar puestos | `GET` | `/api/puestos` | Lista puestos activos con sus competencias (filtros código, nombre y empresa). |
| **CU 08:** Consultar puesto | `GET` | `/api/puestos/{id}` | Detalle de un puesto activo con sus competencias. |
| **CU 09:** Dar de alta puesto | `POST` | `/api/puestos` | Registra un nuevo puesto con sus características. |
| **CU 12:** Listar competencias | `GET` | `/api/competencias` | Lista competencias con filtros (nombre, código y tipo). |
| **CU 12:** Totales de competencias | `GET` | `/api/competencias/totales` | Total de competencias, técnicas y actitudinales. |
| **CU 12:** Consultar competencia | `GET` | `/api/competencias/{id}` | Detalle de una competencia. |
| **CU 13:** Dar de alta competencia | `POST` | `/api/competencias` | Registra una nueva competencia. |
| **CU 16:** Listar factores | `GET` | `/api/factores` | Lista factores activos con filtros (nombre de factor y de competencia) y paginación. |
| **CU 16:** Consultar factor | `GET` | `/api/factores/{id}` | Detalle de un factor. |
| **CU 16 / CU 20:** Factores de una competencia | `GET` | `/api/factores/competencia/{competenciaId}` | Factores activos de una competencia, ordenados por número de orden. |
| **CU 17:** Dar de alta factor | `POST` | `/api/factores` | Registra un nuevo factor asociado a una competencia. |
| **CU 18:** Modificar factor | `PUT` | `/api/factores/{id}` | Actualiza competencia, nombre, orden y descripción de un factor. |
| **CU 19:** Dar de baja factor | `DELETE` | `/api/factores/{id}` | Baja lógica de un factor. |
| **CU 20:** Gestionar preguntas | `GET` | `/api/preguntas` | Lista y filtra las preguntas (competencia, factor, nombre, estado) con paginación. |
| **CU 22 / CU 23:** Consultar pregunta | `GET` | `/api/preguntas/{id}` | Detalle de una pregunta con sus ponderaciones. |
| **CU 21:** Dar de alta pregunta | `POST` | `/api/preguntas` | Crea una nueva pregunta para un factor. |
| **CU 21:** Generar con IA | `POST` | `/api/preguntas/borrador` | Borrador de pregunta redactado por un modelo local (no se guarda). Requiere sesión de consultor. |
| **CU 22:** Modificar pregunta | `PUT` | `/api/preguntas/{id}` | Actualiza los datos de una pregunta existente. |
| **CU 23:** Dar de baja pregunta | `DELETE` | `/api/preguntas/{id}` | Baja lógica de una pregunta, con registro de auditoría. |
| **CU 24:** Gestionar opciones de respuesta | `GET` | `/api/opciones-respuesta` | Lista las opciones de respuesta activas (filtro por nombre). |
| **CU 24:** Consultar opción de respuesta | `GET` | `/api/opciones-respuesta/{id}` | Detalle de una opción con sus ítems. |
| **CU 24 / CU 31:** Verificar uso | `GET` | `/api/opciones-respuesta/{id}/uso` | Indica si alguna pregunta activa usa la opción. |
| **CU 29:** Dar de alta opción de respuesta | `POST` | `/api/opciones-respuesta` | Crea una nueva opción de respuesta con sus ítems. |
| **CU 30:** Modificar opción de respuesta | `PUT` | `/api/opciones-respuesta/{id}` | Actualiza la descripción y los ítems (sin altas ni bajas de ítems). |
| **CU 31:** Dar de baja opción de respuesta | `DELETE` | `/api/opciones-respuesta/{id}` | Baja lógica de una opción sin uso, con registro de auditoría. |
| **CU 25:** Verificar candidatos | `POST` | `/api/evaluaciones/verificacion-candidatos` | Rechaza a los candidatos con cuestionarios activos o en proceso. |
| **CU 25:** Puestos evaluables | `GET` | `/api/evaluaciones/puestos` | Funciones o puestos que se pueden elegir para evaluar. |
| **CU 25:** Competencias del puesto | `GET` | `/api/evaluaciones/puestos/{puestoId}/competencias` | Competencias requeridas, indicando cuáles no pueden evaluarse. |
| **CU 25:** Generar claves de ingreso | `POST` | `/api/evaluaciones/claves` | Genera una clave por candidato para mostrarla antes de Finalizar (paso 11). No guarda nada. |
| **CU 25:** Evaluar candidatos | `POST` | `/api/evaluaciones` | Guarda la evaluación y un cuestionario por candidato con la clave generada en el paso 11. |
| **CU 25:** Exportar claves | `GET` | `/api/evaluaciones/{evaluacionId}/claves` | Descarga el Excel (`.xls`) con las claves de ingreso. |
| **CU 26:** Completar cuestionario | `GET` | `/api/cuestionarios/actual` | Estado e instrucciones del cuestionario del candidato en sesión (aplica los plazos). |
| **CU 26:** Completar cuestionario | `POST` | `/api/cuestionarios/{id}/iniciar` | Acepta las instrucciones, sortea las preguntas y arma los bloques. |
| **CU 26:** Completar cuestionario | `GET` | `/api/cuestionarios/{id}/bloque-actual` | Devuelve el bloque pendiente del cuestionario. |
| **CU 26:** Completar cuestionario | `POST` | `/api/cuestionarios/{id}/bloque` | Guarda las respuestas del bloque; si es el último, calcula los puntajes. |
| **CU 26:** Completar cuestionario | `POST` | `/api/cuestionarios/{id}/finalizar` | Finaliza el cuestionario cuando no quedan bloques (idempotente). |
| **CU 28:** Listar evaluaciones | `GET` | `/api/evaluaciones` | Evaluaciones con puesto, empresa, cantidad de candidatos y de completos. |
| **CU 28:** Emitir orden de mérito | `GET` | `/api/evaluaciones/{evaluacionId}/orden-merito` | Calcula y emite el orden de mérito de los candidatos de una evaluación. |

El login guarda la sesión en las cookies `access_token` y `refresh_token`. Los endpoints que necesitan saber quién opera leen la cookie `access_token`: los del candidato (`/api/cuestionarios/...`, con la sesión del login de candidato) y, con la sesión del consultor, los de evaluaciones y orden de mérito y las bajas de preguntas y de opciones de respuesta (que registran auditoría). Para probarlos con `curl`, guardar las cookies del login con `-c cookies.txt` y enviarlas con `-b cookies.txt`:

```bash
curl -c cookies.txt -H "Content-Type: application/json" \
     -d '{"usuario":"ADMIN","contrasena":"admin123"}' http://localhost:8080/api/auth/consultor
curl -b cookies.txt http://localhost:8080/api/evaluaciones
```

El contrato de los endpoints de candidatos y ejemplos con `curl` están en
[api/docs/cu06-csv.md](api/docs/cu06-csv.md#endpoints-http).

### Documentación interactiva con Swagger UI

La API genera su documentación OpenAPI 3 automáticamente con `springdoc-openapi` (dependencia en `api/pom.xml`, configuración en [`OpenApiConfig`](api/src/main/java/com/deso/api/config/OpenApiConfig.java)). No hay que instalar nada aparte: con el backend en ejecución (`./mvnw spring-boot:run`) se puede abrir:

| Qué | URL |
| :--- | :--- |
| **Swagger UI** (documentación navegable y para probar los endpoints) | `http://localhost:8080/swagger-ui/index.html` |
| **Especificación OpenAPI en JSON** (para importar en Postman, Insomnia, etc.) | `http://localhost:8080/v3/api-docs` |

En Swagger UI los endpoints aparecen agrupados por controlador. Cada uno muestra los parámetros, el cuerpo que espera, las respuestas posibles y, para los errores `4xx` y `5xx`, el formato común de `ErrorResponseDTO`.

**Cómo probar un endpoint desde Swagger UI:**

1. Desplegar el endpoint y presionar **Try it out**.
2. Completar los parámetros o el cuerpo JSON y presionar **Execute**. Abajo aparecen la respuesta, el código HTTP y el comando `curl` equivalente.

**Endpoints que necesitan sesión** (los marcados con el candado, que usan el esquema `cookieAuth`): primero hay que iniciar sesión desde la misma Swagger UI. Con **Try it out** en `POST /api/auth/consultor` y el cuerpo `{"usuario": "ADMIN", "contrasena": "admin123"}` (o en `POST /api/auth/candidato` para los de `/api/cuestionarios`), el navegador guarda la cookie `access_token` y la manda sola en las llamadas siguientes, porque Swagger UI y la API están en el mismo origen (`localhost:8080`). El botón **Authorize** no hace falta: la cookie es `HttpOnly` y el navegador la gestiona.

---

## 5. Requisitos propuestos

Cómo cumple el sistema los requisitos técnicos del enunciado sobre patrones de diseño, cobertura de tests y documentación del código.

### 5.1. Patrones de diseño (Requisito 7)

Además del patrón DAO (`dao/` con interfaces e implementaciones en `dao/impl/`), el backend aplica estos patrones. El diagrama de clases está en `diagramas/02 - Diagramas de Clases/vista_7_patrones_diseno.puml` (y `.png`).

| Patrón | Tipo | Dónde | Qué resuelve |
| :--- | :--- | :--- | :--- |
| **State** | Comportamiento | `model/enums/EstadoCuestionario` (estados) y `model/entity/Cuestionario` (contexto) | Cada estado del cuestionario decide si está abierto, a qué estados puede pasar y a cuál pasa cuando vence su plazo (CU 26, flujos 1.A y 1.B). `Cuestionario.cambiarEstado` rechaza transiciones inválidas y la regla de los plazos vive en un único lugar. |
| **Strategy** | Comportamiento | `service/puntaje/EstrategiaPuntaje` y `PuntajePromedio` | `GestorCuestionario` delega el cálculo de puntajes del cuestionario completado (CU 26, observación 3) en la estrategia inyectada, sin conocer la fórmula. |
| **Builder** | Creacional | `service/cuestionario/CuestionarioBuilder` | Arma paso a paso los bloques del cuestionario al aceptar las instrucciones: modelo congelado, preguntas por factor, preguntas por bloque y generador aleatorio. |
| **Adapter** | Estructural | `service/planilla/ExportadorPlanilla` (interfaz objetivo) y `PlanillaXlsAdapter` | `GestorEvaluacion` arma una `Planilla` sin formato con las claves de ingreso (CU 25) y el adaptador la traduce a Apache POI para generar el `.xls`. |

`dao/DirectorioConsultores` + `dao/impl/DirectorioConsultoresLdap` sigue la misma idea de Adapter: el login (CU 01) valida contraseñas con una interfaz propia y la implementación la adapta a Spring LDAP.

### 5.2. Cobertura de tests unitarios en la capa de servicio (Requisito 10)

> *"El código deberá tener como mínimo un 80% de cobertura en 3 archivos diferentes con tests unitarios en la capa de servicio."*

La cobertura se mide con **JaCoCo** (`jacoco-maven-plugin` 0.8.14, configurado en `api/pom.xml`). El plugin instrumenta la JVM mientras corren los tests y, al terminar la fase `test`, genera el reporte en `api/target/site/jacoco/index.html`.

#### Cómo reproducir la medición

Para medir **solo los tests unitarios de la capa de servicio** (se excluyen los `*IntegrationTests`, que levantan base de datos):

```bash
cd api
./mvnw clean test -Dtest='com/deso/api/service/**/*Tests,!*IntegrationTests' -Dsurefire.failIfNoSpecifiedTests=false
```

El `clean` importa: JaCoCo acumula los datos de las corridas anteriores en `target/jacoco.exec`, y sin borrarlos los porcentajes salen más altos que los de esta corrida.

Luego abrir `api/target/site/jacoco/com.deso.api.service/index.html` en el navegador. Para la suite completa alcanza con `./mvnw clean test` (necesita los contenedores levantados); el reporte se genera igual.

#### Archivos que cumplen el requisito

Los tres archivos elegidos como evidencia se prueban con **JUnit 5 + Mockito** (`@ExtendWith(MockitoExtension.class)`, con los DAO reemplazados por `@Mock`), de modo que la cobertura proviene exclusivamente de tests unitarios:

| Archivo de servicio | Clase de test | Tests | Líneas cubiertas | Ramas cubiertas |
| :--- | :--- | :---: | :---: | :---: |
| `service/GestorEvaluacion.java` (CU 25) | `GestorEvaluacionTests` | 17 | 197 / 199 — **99,0 %** | 50 / 56 — **89,3 %** |
| `service/GestorCuestionario.java` (CU 26) | `GestorCuestionarioTests` | 18 | 115 / 118 — **97,5 %** | 37 / 44 — **84,1 %** |
| `service/GestorPreguntas.java` (CU 20–23) | `GestorPreguntasTests` | 30 | 135 / 135 — **100,0 %** | 54 / 58 — **93,1 %** |

Los tres superan el 80 % tanto en líneas como en ramas.

#### Resto de la capa de servicio

El requisito pide tres archivos, pero la mayoría de los servicios también lo superan:

| Archivo de servicio | Líneas cubiertas | Ramas cubiertas |
| :--- | :---: | :---: |
| `GestorFactores` (CU 16–19) | 100,0 % | 97,2 % |
| `GestorReportes` (CU 28) | 99,2 % | 100,0 % |
| `GestorPuestos` (CU 08–09) | 98,4 % | 80,8 % |
| `GestorOpcionesRespuesta` (CU 24, 29) | 98,3 % | 83,3 % |
| `GestorCompetencias` (CU 12–13) | 97,8 % | 70,0 % |
| `GestorCandidatos` (CU 06) | 95,1 % | 92,3 % |
| `cuestionario/CuestionarioBuilder` (patrón Builder) | 98,4 % | 90,9 % |
| `puntaje/PuntajePromedio` (patrón Strategy) | 100,0 % | 100,0 % |
| `planilla/PlanillaXlsAdapter` (patrón Adapter) | 94,4 % | 100,0 % |
| `GestorAutenticacion` (CU 01) | 66,2 % | 41,7 % |

**Total de `com.deso.api.service` y sus subpaquetes:** 96,2 % de líneas (1281 / 1331), 95,4 % de instrucciones y 83,8 % de ramas.

#### Evidencia

Corrida del 13/12/2026 sobre `develop` más el refactor de Swagger y SOLID (#40), ejecutando solo los tests unitarios de servicio: **214 tests en 14 clases, 0 fallos, 0 errores**.

![Reporte de JaCoCo del paquete com.deso.api.service](api/docs/cobertura/jacoco-servicios.png)

### 5.3. Javadoc, diseño SOLID y genéricos (PBI-18)

* **Principios SOLID (Inversión de Dependencias):** Todos los controladores dependen por constructor de interfaces de servicio (`Servicio*` en `com.deso.api.service`), y los servicios dependen por constructor de interfaces DAO (`*DAO` en `com.deso.api.dao`).
* **Java Moderno y Genéricos:** [`GenericDAO<T, ID>`](api/src/main/java/com/deso/api/dao/GenericDAO.java) y [`AbstractJpaDAO<T, ID>`](api/src/main/java/com/deso/api/dao/impl/AbstractJpaDAO.java) centralizan el acceso genérico sobre JPA con `Optional<T>`, interfaces funcionales (`Function`, `Predicate`, `Supplier`) y `java.time` (`LocalDateTime`, `Duration`, `Instant`).
* **Javadoc:** Las capas `service` y `dao` (interfaces e implementaciones) están documentadas con comentarios `/** ... */`.

La documentación de los endpoints con Swagger está en la [sección 4](#documentación-interactiva-con-swagger-ui).

---

## 6. Datos de prueba por caso de uso

El seed `db/02-data.sql` arma **un juego de datos propio para cada caso de uso** (códigos `C<nn>-…`, nombres que empiezan con `CU<nn> `, claves de cuestionario `CU<nn>…`), así que las pruebas de un CU no afectan a las de otro. Los consultores son comunes a todos: `ADMIN` / `admin123` (activo) y `CONSULTOR2` / `pass456` (inactivo en la base).

En [`casos-uso-test/`](casos-uso-test/README.md) hay un plan de prueba manual por cada caso de uso implementado, con el flujo principal, las ramas alternativas, los datos del seed que hay que usar en cada paso y las diferencias conocidas con el enunciado.

---

## 7. Diagramas

Los diagramas están en [`diagramas/`](diagramas/). Los `.puml` (PlantUML), `.mmd` (Mermaid) y `.drawio` son la fuente y los `.png` / `.svg` su versión renderizada.

| Carpeta | Contenido |
| :--- | :--- |
| `01 - Diseño de Interfaces` | Diseño de las pantallas (`TP1-Disenio-CORRECCION.pdf`). |
| `02 - Diagramas de Clases` | Diagrama general (`diagrama_clases_entrega3_simple`), DAO y DTO (`diagrama_clases_dao_dto`) y vistas por capa: catálogos (`vista_1`), evaluación y cuestionario (`vista_2`), gestores y DTO (`vista_3` y `vista_4`), DAO (`vista_5` y `vista_6`) y patrones de diseño (`vista_7`). |
| `04 - Diagrama Entidad Relación` | Modelo de la base de datos (`der_corregido`). |
| `05 - Diagrama de Despliegue` | Contenedores y servicios del sistema (`diagrama_despliegue`, con su `README_despliegue.md`). |
| `06 - Diagramas de Secuencia` | Autenticación de usuarios, CU 01 (`cu01-autenticacion.html`). |
| `07 - Diseño API` | Mapa de los endpoints REST (`api_endpoints.canvas`, de Obsidian). |
