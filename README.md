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
├── frontend/            # Aplicación Web en Next.js + TypeScript (Puerto 3000)
├── db/                  # Scripts SQL de creación de esquema y carga de datos (seed)
│   ├── 01-schema.sql    # Creación de tablas y relaciones
│   └── 02-data.sql      # Datos de prueba para todos los Casos de Uso
├── ldap/                # Configuración y usuarios iniciales para OpenLDAP (CU-01)
├── scripts/             # Scripts utilitarios (ej. generación de claves JWT RSA)
├── docker-compose.yml   # Orquestación de PostgreSQL y OpenLDAP
├── diagramas/           # Diagramas de Clases, Secuencia y Entidad-Relación
└── git-conventions/     # Guías de flujo de trabajo (Conventional Commits y Branches)
```

---

## Requisitos Previos

Asegúrese de tener instaladas las siguientes herramientas antes de levantar el proyecto:

* **Java JDK:** Versión 25 (o superior compatible con la configuración de `api/pom.xml`)
* **Maven:** Incluido mediante el wrapper `./mvnw` dentro de `/api` (no requiere instalación global)
* **Docker y Docker Compose:** *(Recomendado)* Para levantar automáticamente los servicios de base de datos (PostgreSQL 16) y directorio de usuarios (OpenLDAP).
* **OpenSSL:** Necesario para generar el par de claves RSA/JWT mediante el script provisto (incluido de forma estándar en Linux/macOS y en Git Bash para Windows).
* **PostgreSQL:** Versión 14 o superior (solo si opta por una instalación manual sin Docker, corriendo en el puerto `5432`).
* **Node.js:** Versión 22.12 o superior (junto con `npm`); se recomienda Node.js 24 para el frontend y ReactUILib.

---

## 1. Servicios de Base de Datos y Autenticación (Docker / PostgreSQL / OpenLDAP)

### Opción Recomendada: Levantar con Docker Compose

El repositorio provee una configuración completa en `docker-compose.yml` que levanta los dos servicios requeridos por el backend:

1. **PostgreSQL 16** (puerto `5432`): Base de datos relacional del sistema (`deso_db`). Al crearse el contenedor por primera vez, ejecuta automáticamente los scripts de inicialización `db/01-schema.sql` (tablas y restricciones) y `db/02-data.sql` (datos de prueba para todos los Casos de Uso).
2. **OpenLDAP** (puerto `389`): Directorio corporativo LDAP necesario para autenticar consultores (CU-01), precargado con los datos de `ldap/`.

Para iniciar ambos servicios en segundo plano, ejecute desde la raíz del proyecto:

```bash
docker compose up -d
```

#### Comandos útiles de Docker Compose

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

#### Datos de prueba por caso de uso

El seed `db/02-data.sql` arma **un juego de datos propio para cada caso de uso** (códigos `C<nn>-…`, nombres que empiezan con `CU<nn> `, claves de cuestionario `CU<nn>…`), así que las pruebas de un CU no afectan a las de otro. Los consultores son comunes a todos: `ADMIN` / `admin123` (activo) y `CONSULTOR2` / `pass456` (inactivo en la base).

En [`casos-uso-test/`](casos-uso-test/README.md) hay un plan de prueba manual por cada caso de uso implementado, con el flujo principal, las ramas alternativas, los datos del seed que hay que usar en cada paso y las diferencias conocidas con el enunciado.

### Opción Alternativa: Instalación Manual de PostgreSQL (Sin Docker)

Si prefiere utilizar una instancia local de PostgreSQL sin Docker:

1. Asegúrese de que el servicio de PostgreSQL esté activo y en ejecución.
2. Ingrese a la consola de PostgreSQL (`psql`) o a un cliente gráfico (pgAdmin / DBeaver) y cree la base de datos `deso_db`:

   ```sql
   CREATE DATABASE deso_db;
   ```

3. Ejecute el script de estructura de tablas (`01-schema.sql`) y el script de datos iniciales / *seed* (`02-data.sql`) ubicados en la carpeta `/db`:

   ```bash
   psql -U postgres -h localhost -d deso_db -f db/01-schema.sql
   psql -U postgres -h localhost -d deso_db -f db/02-data.sql
   ```

> **Nota:** Para el Caso de Uso de autenticación (CU-01), el backend requiere conectarse a un servidor LDAP en el puerto 389. Por esta razón se recomienda enfáticamente utilizar la opción de Docker Compose.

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

> **Nota:** Si su instalación local de PostgreSQL utiliza el usuario `postgres` con contraseña `postgres` en el puerto `5432`, **no necesita configurar ninguna variable de entorno**; la aplicación funcionará automáticamente con los valores por defecto.  
> Si utiliza credenciales personalizadas en su máquina, defina las variables de entorno antes de iniciar el servidor (sin modificar `application.properties`):
> ```bash
> export DB_USERNAME=mi_usuario
> export DB_PASSWORD=mi_contraseña
> ```

### Levantar el servidor Backend

Desde una terminal, sitúese en la carpeta `api/` y ejecute el wrapper de Maven:

```bash
cd api
./mvnw spring-boot:run
```
*(En Windows: `mvnw.cmd spring-boot:run`)*

* El servidor quedará escuchando en: **`http://localhost:8080`**

### Ejecutar las Pruebas Unitarias (JUnit 5 + Mockito)

Para correr la suite de tests unitarios de la capa de servicio:

```bash
cd api
./mvnw test
```

Al terminar, JaCoCo deja el reporte de cobertura en `api/target/site/jacoco/index.html` (ver [sección 5](#5-cobertura-de-tests-unitarios-en-la-capa-de-servicio-requisito-10)).

### Patrones de diseño (Requisito 7)

Además del patrón DAO (`dao/` con interfaces e implementaciones en `dao/impl/`), el backend aplica estos patrones. El diagrama de clases está en `diagramas/02 - Diagramas de Clases/vista_7_patrones_diseno.puml` (y `.png`).

| Patrón | Tipo | Dónde | Qué resuelve |
| :--- | :--- | :--- | :--- |
| **State** | Comportamiento | `model/enums/EstadoCuestionario` (estados) y `model/entity/Cuestionario` (contexto) | Cada estado del cuestionario decide si está abierto, a qué estados puede pasar y a cuál pasa cuando vence su plazo (CU 26, flujos 1.A y 1.B). `Cuestionario.cambiarEstado` rechaza transiciones inválidas y la regla de los plazos vive en un único lugar. |
| **Strategy** | Comportamiento | `service/puntaje/EstrategiaPuntaje` y `PuntajePromedio` | `GestorCuestionario` delega el cálculo de puntajes del cuestionario completado (CU 26, observación 3) en la estrategia inyectada, sin conocer la fórmula. |
| **Builder** | Creacional | `service/cuestionario/CuestionarioBuilder` | Arma paso a paso los bloques del cuestionario al aceptar las instrucciones: modelo congelado, preguntas por factor, preguntas por bloque y generador aleatorio. |
| **Adapter** | Estructural | `service/planilla/ExportadorPlanilla` (interfaz objetivo) y `PlanillaXlsAdapter` | `GestorEvaluacion` arma una `Planilla` sin formato con las claves de ingreso (CU 25) y el adaptador la traduce a Apache POI para generar el `.xls`. |

`dao/DirectorioConsultores` + `dao/impl/DirectorioConsultoresLdap` sigue la misma idea de Adapter: el login (CU 01) valida contraseñas con una interfaz propia y la implementación la adapta a Spring LDAP.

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

### Layout y navegación base (PBI-03)

El inicio presenta los accesos al proceso de evaluación y los catálogos. La barra
lateral permite navegar a candidatos, puestos, competencias, factores, preguntas,
opciones de respuesta, evaluaciones, cuestionarios y orden de mérito. En pantallas
pequeñas se despliega con el botón de navegación; en escritorio, el botón **<** de la
barra la contrae para mostrar solo los iconos. Cada sección tiene una ruta
propia y una página base; las operaciones de negocio corresponden a los siguientes
PBIs y todavía no están implementadas. La navegación no aplica permisos por rol;
el acceso requiere iniciar sesión (ver **Inicio de sesión (CU-01)**).

- `src/components/layout/`: estructura compartida y páginas base de sección.
- `src/components/layout/app-shell.module.css`: posición de la navegación y
  distribución de las áreas en escritorio y móvil; no redefine controles.
- `src/components/ui/`: encabezados, enlaces de sección, iconos y mensajes de feedback.
- `src/config/sections.ts`: nombres, rutas, descripciones y relaciones entre secciones.
- `src/app/(sistema)/`: rutas del sistema. El grupo `(sistema)` no forma parte de la
  URL; su `layout.tsx` monta `AppShell` (navegación, encabezado y pie).
- `src/app/(sistema)/loading.tsx` y `error.tsx`, y `src/app/not-found.tsx`: estados
  comunes de navegación. `not-found` queda en la raíz para atrapar cualquier URL y
  también usa `AppShell`.
- `src/service/api.ts`: cliente HTTP con `fetch`, URL configurable mediante
  `NEXT_PUBLIC_API_URL` y valor por defecto `http://localhost:8080/api`.

Ejemplo para un futuro servicio de competencias:

```ts
import { apiRequest } from "@/service/api";

type Competencia = { id: number; nombre: string };
const competencias = await apiRequest<Competencia[]>("/competencias");
// POST: apiRequest<Competencia>("/competencias", { method: "POST", json: datos });
// Para archivos: { method: "POST", body: formData }, sin Content-Type manual.
// ApiError expone message, status y details; status 0 indica fallo de conexión.
// Las respuestas vacías (por ejemplo, HTTP 204) devuelven undefined.
```

Desde `frontend/`, ejecutá `npm test` para verificar JSON, errores HTTP, respuestas
vacías, carga de archivos y cancelación sin necesitar el backend; `npm run lint`
y `npm run build` validan el frontend. Para probar la API real, Spring Boot debe
estar iniciado; la API ya permite CORS desde `http://localhost:3000`
(`api/src/main/java/com/deso/api/config/WebConfig.java`).

### Inicio de sesión (CU-01)

`/login` es la pantalla inicial. `src/proxy.ts` (el Middleware de Next.js 16) corre
en el servidor antes de cada página: sin sesión redirige cualquier ruta a `/login`,
y con sesión redirige `/login` al inicio. La sesión se guarda en la cookie
`gestor-rrhh-sesion` para que el proxy pueda leerla; es un control optimista, la
validación real de credenciales la hace el backend.

- `src/components/auth/login-screen.tsx`: pantalla en dos columnas. A la izquierda,
  el formulario y el enlace **Entrar como invitado**; a la derecha (solo en pantallas
  anchas), un panel con el color de acento y una vista previa del sistema.
- `src/components/auth/login-form.tsx`: pestañas **Consultor** (usuario y contraseña)
  y **Candidato** (tipo y número de documento, y clave del cuestionario). Ambos grupos
  de campos ocupan la misma celda para que la altura no cambie entre pestañas.
- `src/components/auth/login-validation.ts`: validación antes de llamar a la API, con
  los límites del CU 01 y del esquema: usuario de hasta 15 caracteres, siempre en mayúsculas,
  y contraseña de hasta 20; DNI, LE y LC de 7 u 8 números
  (se aceptan puntos y espacios); pasaporte alfanumérico de hasta 20; clave de exactamente
  8 letras o números. Probada en `frontend/tests/login-validation.test.mjs` (`npm test`).
- `src/components/auth/session-provider.tsx`: estado de la sesión (`useSession`).
  Entrar como invitado equivale, por ahora, a estar autenticado.
- `src/components/auth/fade-up.ts`: variantes de `motion` para la entrada escalonada
  (fade hacia arriba) de cada bloque. Con "reducir movimiento" activado en el sistema
  operativo, la pantalla aparece sin animación.
- `public/login/vista-previa-claro.webp` y `vista-previa-oscuro.webp`: capturas del
  inicio usadas en la vista previa; se muestra la del tema activo. Si cambia el
  diseño del inicio, conviene volver a capturarlas.

### Componentes de interfaz (ReactUILib)

El frontend instala `react-ui-lib` desde `frontend/react-ui-lib-0.1.4.tgz`;
`npm install` dentro de `frontend/` también instala sus dependencias. El archivo
`.tgz` debe acompañar al proyecto para que la instalación funcione en otras máquinas.

`src/app/layout.tsx` importa el CSS compilado de la biblioteca antes de los estilos
de la aplicación. `src/app/providers.tsx` es un componente de cliente que configura
`UIProvider` con el tema y movimiento del sistema, y `ToastProvider` para las
notificaciones. Un botón temporal de sol/luna junto al avatar permite alternar
entre **Claro** y **Oscuro** para previsualizar los temas. Inicialmente se respeta
la preferencia del sistema si no hay una elección guardada. La preferencia se guarda en
`localStorage` con la clave `capital-humano-theme` y se sincroniza entre pestañas.
Si el almacenamiento está bloqueado, el cambio funciona durante la sesión de la
pestaña. El botón también está disponible en el encabezado móvil. Los componentes y
sus portales comparten el tema mediante `src/components/theme/theme-provider.tsx`.
El layout raíz permanece como componente de servidor y solo monta los providers;
`AppShell` lo monta `src/app/(sistema)/layout.tsx`, así `/login` queda sin navegación.

Los controles conservan la apariencia predeterminada de ReactUILib: `Sidebar`
para navegación, `Button` para el cambio de tema, `Surface` para tarjetas y paneles,
`Stack` para agrupación y espaciado. La marca junto al título usa el SVG
`frontend/public/brand/gestor-rrhh.svg`, diseñado en
[Figma](https://www.figma.com/design/yuMkPEz9GT1FyiyOu2vrka?node-id=2-5)
como símbolo de personas y crecimiento, con fondo transparente.
Los iconos SVG de entrada y salida del menú de cuenta también están diseñados en
[Figma](https://www.figma.com/design/yuMkPEz9GT1FyiyOu2vrka?node-id=7-26) y se
renderizan con `currentColor` en `src/components/ui/icon.tsx`. La opción
**Cerrar sesión** usa la variante `destructive` de la biblioteca, con texto e
icono blancos y pide confirmación en una ventana modal antes de cerrar la sesión.
Los mensajes en línea se componen con `Surface` y `Stack`, ya que la
biblioteca no ofrece un componente de alerta en línea. Los enlaces usan Next.js
`Link`; las grillas y la tipografía usan utilidades de Tailwind y los tokens
`--ui-*` de la biblioteca. `globals.css` sólo importa Tailwind, aplica la fuente
y sincroniza el esquema de color del navegador. Evitá redefinir bordes, sombras,
radios, colores o animaciones internos de los componentes de la biblioteca.

La página **`http://localhost:3000/ui`** permite probar botones, validación de un
campo, notificaciones y una ventana modal, sin necesitar el backend ni guardar
datos. Los componentes que usen estado, eventos o `useToast()` deben llevar
`"use client"` al principio de su archivo. Importá los controles desde
`react-ui-lib`, por ejemplo: `import { Button, TextField } from "react-ui-lib"`.

Para actualizar la biblioteca, copiá el nuevo `.tgz` a `frontend/`, ejecutá
`npm install ./react-ui-lib-<version>.tgz` desde esa carpeta y verificá
`npm run lint` y `npm run build`. Versioná el paquete, `package.json` y
`package-lock.json` juntos. Los estilos de la biblioteca cargan la fuente
Sansation desde Google Fonts; si no está disponible, se usa una fuente del sistema.

---

## 4. Casos de Uso y Endpoints de la API REST

A continuación se listan los Casos de Uso implementados y sus respectivos endpoints de ejemplo en el backend (`http://localhost:8080`):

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
| **CU 25:** Evaluar candidatos | `POST` | `/api/evaluaciones` | Genera la evaluación y un cuestionario con clave para cada candidato. |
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

---

## 5. Cobertura de tests unitarios en la capa de servicio (Requisito 10)

> *"El código deberá tener como mínimo un 80% de cobertura en 3 archivos diferentes con tests unitarios en la capa de servicio."*

La cobertura se mide con **JaCoCo** (`jacoco-maven-plugin` 0.8.14, configurado en `api/pom.xml`). El plugin instrumenta la JVM mientras corren los tests y, al terminar la fase `test`, genera el reporte en `api/target/site/jacoco/index.html`.

### Cómo reproducir la medición

Para medir **solo los tests unitarios de la capa de servicio** (se excluyen los `*IntegrationTests`, que levantan base de datos):

```bash
cd api
./mvnw test -Dtest='com/deso/api/service/**/*Tests,!*IntegrationTests' -Dsurefire.failIfNoSpecifiedTests=false
```

Luego abrir `api/target/site/jacoco/com.deso.api.service/index.html` en el navegador. Para la suite completa alcanza con `./mvnw test`; el reporte se genera igual.

### Archivos que cumplen el requisito

Los tres archivos elegidos como evidencia se prueban con **JUnit 5 + Mockito** (`@ExtendWith(MockitoExtension.class)`, con los DAO reemplazados por `@Mock`), de modo que la cobertura proviene exclusivamente de tests unitarios:

| Archivo de servicio | Clase de test | Tests | Líneas cubiertas | Ramas cubiertas |
| :--- | :--- | :---: | :---: | :---: |
| `service/GestorEvaluacion.java` (CU 25) | `GestorEvaluacionTests` | 16 | 192 / 196 — **98,0 %** | 50 / 56 — **89,3 %** |
| `service/GestorCuestionario.java` (CU 26) | `GestorCuestionarioTests` | 13 | 113 / 118 — **95,8 %** | 37 / 44 — **84,1 %** |
| `service/GestorPreguntas.java` (CU 20–23) | `GestorPreguntasTests` | 20 | 116 / 135 — **85,9 %** | 48 / 58 — **82,8 %** |

Los tres superan el 80 % tanto en líneas como en ramas.

### Resto de la capa de servicio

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

**Total del paquete `com.deso.api.service`:** 94 % de líneas (1112 / 1182), 93 % de instrucciones y 81 % de ramas.

### Evidencia

Corrida del 12/12/2026 sobre la rama `develop`, ejecutando solo los tests unitarios de servicio: **198 tests en 14 clases, 0 fallos, 0 errores**.

![Reporte de JaCoCo del paquete com.deso.api.service](api/docs/cobertura/jacoco-servicios.png)
