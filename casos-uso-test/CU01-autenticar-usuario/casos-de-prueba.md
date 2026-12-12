# CU 001 – Autenticar usuario: plan de pruebas

- **Actor:** usuario no autenticado (consultor o candidato)
- **Pantalla:** `/login` (pestañas **Consultor** y **Candidato**)
- **API:** `POST /api/auth/consultor`, `POST /api/auth/candidato`, `POST /api/auth/refresco`, `POST /api/auth/logout`
- **Implementación:** completa. El consultor se valida contra el LDAP y además debe existir activo en la tabla `consultor`.

## Datos del seed para este CU

Todos los cuestionarios son de la evaluación `SEED-CU01` (puesto `CU01 Puesto de autenticación`).

| Candidato | Documento | Clave | Estado | Para qué sirve |
|-----------|-----------|-------|--------|----------------|
| 101 Benítez, Lucas | DNI `30100101` | `CU01ACT1` | ACTIVO (99 accesos) | Login exitoso. Se puede repetir. |
| 102 Acosta, Sofía | DNI `30100102` | `CU01PRC2` | EN_PROCESO | Login exitoso que retoma el cuestionario. |
| 103 Ríos, Martín | PP `AB100103` | `CU01CMP3` | COMPLETO | Rama 3.A.2.1: cuestionario cerrado. |
| 104 Duarte, Carla | DNI `30100104` | `CU01MAX4` | ACTIVO con 3 de 3 accesos usados | Accesos superados. **Cambia el estado: se usa una vez.** |
| 105 Escobar, Nicolás (dado de baja) | DNI `30100105` | `CU01DEL5` | ACTIVO | Rama 3.A.2.1: candidato eliminado. |
| 106 Ferreyra, Julieta | LE `30100106` | `CU01INC6` | INCOMPLETO | Rama 3.A.2.1: cuestionario cerrado. |
| 107 Godoy, Ramiro | DNI `30100107` | — | Sin cuestionario | Rama 3.A.2.1: no hay cuestionario. |

Consultores: `ADMIN` / `admin123` (activo) y `CONSULTOR2` / `pass456` (inactivo en la base).

## Casos de prueba

Antes de cada prueba: sin sesión iniciada (ventana privada, o **Cerrar sesión**).

### Flujo principal: ingresar como consultor

#### CP-01-01 · Login de consultor exitoso (pasos 1 a 7)
1. Abrir `http://localhost:3000`. Sin sesión, el sistema redirige a `/login`.
2. Pestaña **Consultor**. Usuario `ADMIN`, contraseña `admin123`. Presionar el botón de ingreso.

**Esperado:** toast "Sesión iniciada – Bienvenido, ADMIN." y redirección a `/` con todas las
secciones del perfil Consultor en el menú: Candidatos, Puestos, Competencias, Factores, Preguntas,
Opciones de respuesta, Evaluaciones y Orden de mérito.

#### CP-01-02 · Usuario en minúsculas (requerimiento: identificador siempre en mayúsculas)
1. Usuario `admin`, contraseña `admin123`.

**Esperado:** ingresa igual que en CP-01-01. El usuario se normaliza a `ADMIN`.

### Rama 5.A: usuario o contraseña inválidos

#### CP-01-03 · Contraseña incorrecta
1. Usuario `ADMIN`, contraseña `incorrecta`.

**Esperado:** "El usuario o la contraseña no son válidos". El usuario sigue en `/login` (5.A.4).

#### CP-01-04 · Usuario inexistente
1. Usuario `NOEXISTE`, contraseña `cualquiera`.

**Esperado:** el mismo mensaje que CP-01-03. No revela si el usuario existe.

#### CP-01-05 · Consultor inactivo en la base pero válido en LDAP
1. Usuario `CONSULTOR2`, contraseña `pass456`.

**Esperado:** "El usuario o la contraseña no son válidos".

#### CP-01-06 · Campos vacíos (validación del cliente)
1. Dejar usuario y contraseña vacíos y enviar.

**Esperado:** "Ingresá tu usuario." y "Ingresá tu contraseña.". **No** se llama a la API
(pestaña Red del navegador).

#### CP-01-07 · Después del error se puede corregir y entrar (5.A.4 → paso 4)
1. Provocar CP-01-03 y después ingresar `ADMIN` / `admin123`.

**Esperado:** login exitoso.

### Rama 3.A: realizar cuestionario (candidato)

#### CP-01-08 · Candidato con cuestionario ACTIVO (3.A.1 → 3.A.3)
1. Pestaña **Candidato**. Tipo `DNI`, número `30100101`, clave `CU01ACT1`.

**Esperado:** toast "Sesión iniciada – Bienvenido, DNI 30100101." y redirección a
`/cuestionarios` (CU 026) con las instrucciones del cuestionario de "CU01 Puesto de autenticación".
En la base, `cantidad_accesos` sube en 1:
```sql
SELECT estado, cantidad_accesos, ultimo_ingreso FROM cuestionario WHERE clave_ingreso = 'CU01ACT1';
```

#### CP-01-09 · Candidato con cuestionario EN_PROCESO
1. `DNI` `30100102`, clave `CU01PRC2`.

**Esperado:** ingresa a `/cuestionarios` directamente en el bloque pendiente, sin instrucciones (CU 026, rama 1.C).

#### CP-01-10 · Documento con puntos
1. `DNI` `30.100.101`, clave `CU01ACT1`.

**Esperado:** ingresa (se quitan los puntos antes de enviar).

#### CP-01-11 · Rama 3.A.2.1: cuestionario COMPLETO
1. `PP` `AB100103`, clave `CU01CMP3`.

**Esperado:** "Los datos ingresados no son válidos o no existe un cuestionario para el Candidato".

#### CP-01-12 · Rama 3.A.2.1: cuestionario INCOMPLETO
1. `LE` `30100106`, clave `CU01INC6`.

**Esperado:** el mismo mensaje que CP-01-11.

#### CP-01-13 · Rama 3.A.2.1: la clave no corresponde
1. `DNI` `30100101`, clave `ZZZZ9999`.

**Esperado:** el mismo mensaje que CP-01-11.

#### CP-01-14 · Rama 3.A.2.1: la clave existe pero es de otro candidato
1. `DNI` `30100102`, clave `CU01ACT1` (es la clave de Benítez).

**Esperado:** el mismo mensaje que CP-01-11.

#### CP-01-15 · Rama 3.A.2.1: tipo de documento incorrecto
1. `LE` `30100101`, clave `CU01ACT1` (Benítez tiene DNI).

**Esperado:** el mismo mensaje que CP-01-11.

#### CP-01-16 · Rama 3.A.2.1: candidato dado de baja
1. `DNI` `30100105`, clave `CU01DEL5`.

**Esperado:** el mismo mensaje que CP-01-11, aunque el cuestionario está ACTIVO.

#### CP-01-17 · Rama 3.A.2.1: candidato sin cuestionario
1. `DNI` `30100107`, clave `CU01ACT1`.

**Esperado:** el mismo mensaje que CP-01-11.

#### CP-01-18 · Validaciones de formato del candidato (cliente)
| Entrada | Esperado |
|---------|----------|
| Número vacío | "Ingresá tu número de documento." |
| `DNI` `30AB` | "Debe tener 7 u 8 números." |
| `PP` `AB-100` | "El pasaporte solo puede tener letras y números." |
| Clave vacía | "Ingresá la clave del cuestionario." |
| Clave `CU01` | "Debe tener exactamente 8 letras o números." |

En todos los casos **no** se llama a la API.

#### CP-01-19 · Precondición del CU 026: se superó la cantidad máxima de accesos
1. `DNI` `30100104`, clave `CU01MAX4` (ya usó 3 de 3 accesos).

**Esperado:** "Superó la cantidad máxima de accesos permitidos: el cuestionario quedó incompleto".
En la base el estado pasa a `INCOMPLETO`:
```sql
SELECT estado, fecha_cambio_estado FROM cuestionario WHERE clave_ingreso = 'CU01MAX4';
```
Un segundo intento con los mismos datos devuelve el mensaje de CP-01-11.

## Requerimientos especiales y observaciones

| ID | Requisito | Cómo verificar | Esperado |
|----|-----------|----------------|----------|
| CP-01-20 | Contraseña y clave con asteriscos | Escribir `admin123` y `CU01ACT1` | Se ven enmascarados. |
| CP-01-21 | Usuario de 15 caracteres como máximo, contraseña de 20 | Escribir `ABCDEFGHIJKLMNOP` (16) y una contraseña de 21 | El campo no acepta más que el límite. |
| CP-01-22 | `Shift+Tab` retrocede un campo | Desde Contraseña, `Shift+Tab` | El foco vuelve a Usuario. |
| CP-01-23 | Siempre se puede volver a elegir Usuario o Cuestionario | Alternar las pestañas Consultor/Candidato en cualquier momento, aun con errores visibles | Cambia el formulario. |
| CP-01-24 | Botón Salir | Con sesión de `ADMIN`: perfil de usuario → **Cerrar sesión** | Vuelve a `/login`. La sesión queda invalidada en la API. |
| CP-01-25 | Toda funcionalidad es extensión de este CU | Sin sesión, navegar a `/puestos` | Redirige a `/login`. |
| CP-01-26 | El candidato solo ve su cuestionario | Con la sesión de CP-01-08, navegar a `/puestos` | Redirige a `/cuestionarios`. |
| CP-01-27 | El consultor no ve la sección del candidato | Con sesión de `ADMIN`, navegar a `/cuestionarios` | Redirige a `/`. |
| CP-01-28 | Con sesión, `/login` lleva al inicio | Con sesión de `ADMIN`, abrir `/login` | Redirige a `/`. |

## Diferencias con el enunciado

- **5.A.3 / 3.A.2.4 (blanquear los campos):** el formulario muestra el error pero **no vacía** los campos.
- **5.A.2 / 3.A.2.3 (cerrar la pantalla de error):** el error aparece en línea, no en un diálogo.
- El mensaje de accesos superados (CP-01-19) sale de la precondición del CU 026.
