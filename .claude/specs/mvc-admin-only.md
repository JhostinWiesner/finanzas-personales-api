# Spec: Panel MVC solo para administradores y marca Squared²

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-only` |
| Módulo | M1 (MVC), más textos de Swagger y README |
| Responsable | Jhostin |
| Estado | Implementado |
| Última actualización | 2026-12-07 |
| Fuentes | Petición de Jhostin del 2026-12-07; `.claude/memory/prd.md`, `architecture.md`; `docs/modelo_datos.md` §1 (RF6, RF8); specs `personal-edition`, `user-profile`, `rest-docs`; spec `brand-theme` del frontend (nombre «Squared²») |

## 1. Contexto y objetivo

Las finanzas se usan desde la app web en React; el MVC solo sirve para administrar usuarios, roles y permisos. Hoy cualquier cuenta activa entra al MVC y ve una página sin nada que hacer, y además hay un segundo registro que duplica el de la API. Este feature deja el panel solo para administradores, deja el registro únicamente en la API y pone el nombre del producto, **Squared²**, en el MVC, Swagger y el README.

## 2. Actores y permisos

| Actor | Requisito | Qué puede hacer |
|-------|-----------|-----------------|
| ADMIN | Rol `ADMIN`, cuenta activa | Iniciar sesión en el panel y usar `/mvc/**`. Los permisos de cada pantalla no cambian. |
| Cuenta sin rol `ADMIN` | — | No puede iniciar sesión en el panel; usa la app web. Su acceso por la API no cambia. |
| Visitante | — | Ve el login del panel. Se registra desde la app web (API), no desde el MVC. |

Una cuenta con los roles `ADMIN` y `USER` entra al panel: lo que cuenta es tener `ADMIN`.

## 3. Historias de usuario

### HU-01: Solo los administradores entran al panel
Como administrador quiero que el panel sea exclusivo de mi rol para que nadie más abra sesión en la herramienta de administración.

**Criterios de aceptación**

- **CA-01** — Dada una cuenta activa con rol `ADMIN` (`admin@example.com`), cuando inicia sesión en `/mvc/auth/login` con credenciales válidas, entonces entra a `/mvc`, igual que hoy.
- **CA-02** — Dada una cuenta activa con rol `ADMIN` y además `USER`, cuando inicia sesión, entonces entra al panel.
- **CA-03** — Dada una cuenta activa sin rol `ADMIN` (`laura.perez@example.com`, `sin.permisos@example.com`), cuando inicia sesión con credenciales válidas, entonces vuelve a la pantalla de login con un mensaje que dice que el panel es solo para administradores, junto al enlace a la app web (CA-08). *(error)*
- **CA-04** — Dado el rechazo de CA-03, cuando con el mismo navegador se pide `/mvc` o cualquier ruta de `/mvc/admin/**`, entonces se redirige al login: no quedó ninguna sesión autenticada. *(error)*
- **CA-05** — Dadas credenciales erróneas o una cuenta inactiva, tenga o no el rol `ADMIN`, cuando se intenta iniciar sesión, entonces se muestra el mismo mensaje de hoy («Correo o contraseña incorrectos, o la cuenta está inactiva.»). *(error)*
- **CA-06** — Dada una sesión cuya cuenta no tiene el rol `ADMIN`, cuando pide `/mvc` o una ruta de `/mvc/admin/**`, entonces no ve el contenido: la sesión se cierra como en HU-05. *(error)*
- **CA-07** — Dada una cuenta sin rol `ADMIN`, cuando inicia sesión por `POST /rest/public/auth/login`, entonces recibe `200` con su token, como hoy: la restricción es solo del MVC.

### HU-02: El registro queda solo en la API
Como responsable del producto quiero un único registro para no mantener dos formularios con las mismas reglas.

**Criterios de aceptación**

- **CA-08** — Dada la pantalla de login del panel, cuando se muestra (con o sin mensajes), entonces no invita a registrarse en el MVC y, donde estaba «Regístrate», tiene un enlace a la app web.
- **CA-28** — Dada la variable `APP_WEB_URL`, cuando está definida, entonces el enlace de CA-08 apunta a ese valor; sin ella apunta a `http://localhost:5173/finanzas-personales-front/`.
- **CA-09** — Dado un visitante sin sesión, cuando pide `GET /mvc/auth/register`, entonces no recibe ningún formulario de registro: se le redirige al login. *(error)*
- **CA-10** — Dado un administrador con sesión, cuando pide `/mvc/auth/register`, entonces recibe `404`. *(error)*
- **CA-11** — Dado un envío a `POST /mvc/auth/register` con datos que antes eran válidos, cuando se procesa, entonces no se crea ninguna cuenta. *(error)*
- **CA-12** — Dado `POST /rest/public/auth/register`, cuando se usa, entonces se comporta igual que hoy (spec `personal-edition`, CA-01 a CA-08).
- **CA-13** — Dado un administrador en `/mvc/admin/users/new`, cuando crea una cuenta, entonces se crea igual que hoy (spec `mvc-admin-accounts`).

### HU-03: La marca es Squared²
Como persona que visita el proyecto quiero ver el mismo nombre en la app web, el panel y la documentación para reconocer que son un solo producto.

**Criterios de aceptación**

- **CA-14** — Dada cualquier pantalla del MVC, cuando se mira la pestaña del navegador, entonces el título es «<pantalla> · Squared²».
- **CA-15** — Dadas la barra de navegación y la pantalla de login, cuando se muestran, entonces la marca visible es «Squared²», con el «²» como superíndice, y no «Finanzas Personales»; en el login, debajo, dice «Panel de administración». Colores, fuente e ícono no cambian.
- **CA-16** — Dado el descriptor `/v3/api-docs` y Swagger UI, cuando se consultan, entonces el título es «Squared² API» y la descripción nombra Squared².
- **CA-17** — Dadas las rutas y los nombres técnicos (contexto `/finanzas-personales`, nombre del WAR, paquete `com.icesi`, base de datos), cuando se aplica la marca, entonces no cambian.

### HU-04: El README describe el panel como es
Como visitante del repositorio quiero que el README diga quién puede usar el panel y dónde se registra una persona para no probar algo que ya no existe.

**Criterios de aceptación**

- **CA-18** — Dado el título del README, cuando se lee, entonces usa «Squared²».
- **CA-19** — Dada la fila de la cadena 2 en «Three security filter chains», cuando se lee, entonces dice que todo `/mvc/**` salvo el login exige el rol `ADMIN`, comprobado en cada petición.
- **CA-20** — Dada la línea de registro de «Features», cuando se lee, entonces dice que el autorregistro es por la API y no desde el panel.
- **CA-21** — Dada la tabla de URLs de «Getting started», cuando se lee, entonces la del panel indica «administrators only».
- **CA-22** — Dada la sección «Deployment», cuando se compara con la actual, entonces no cambió.

### HU-05: Las sesiones abiertas siguen los cambios de la cuenta
Como administrador quiero que quitar el acceso o cambiar los permisos de una cuenta tenga efecto aunque tenga una sesión abierta, para no depender de que la cierre.

**Criterios de aceptación**

- **CA-23** — Dado un administrador con sesión abierta, cuando otro desactiva o elimina su cuenta, o le quita el rol `ADMIN`, entonces en su siguiente petición al panel la sesión se cierra, ve el login con el aviso «Tu sesión se cerró porque tu cuenta cambió. Inicia sesión de nuevo.» y la acción pedida no se ejecuta. *(error)*
- **CA-24** — Dado un administrador con sesión abierta, cuando su contraseña cambia (la restablece otro administrador o la cambia su titular por la API), entonces ocurre lo mismo que en CA-23. *(error)*
- **CA-25** — Dada una sesión cerrada por CA-23 o CA-24, cuando con el mismo navegador se pide otra vez una ruta protegida, entonces se redirige al login. *(error)*
- **CA-26** — Dado un administrador con sesión abierta, cuando cambian sus permisos y conserva el rol `ADMIN`, entonces la sesión sigue y desde la siguiente petición rigen los permisos nuevos; una acción que ya no puede hacer muestra «Acceso denegado» y no se ejecuta.
- **CA-27** — Dado un administrador con sesión abierta, cuando otro cambia su nombre, correo o foto, entonces la sesión sigue abierta.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Solo una cuenta activa con rol `ADMIN` puede tener sesión en el MVC. El criterio es el rol, no un permiso: un rol creado en el MVC con `USER_READ` o `ROLES_READ` no basta. | Petición de Jhostin, 2026-12-07; extiende RF8 |
| RN-02 | El rechazo por falta de rol no deja una sesión autenticada. | Petición de Jhostin, 2026-12-07 |
| RN-03 | El único autorregistro es `POST /rest/public/auth/register`. Las cuentas `ADMIN` las sigue creando otro administrador. | Petición de Jhostin; RF6 |
| RN-04 | La restricción no cambia la API, sus permisos ni el contenido del JWT. | Petición de Jhostin (solo MVC) |
| RN-05 | El nombre visible es «Squared²», con el carácter `²` (U+00B2) en texto plano. | `brand-theme` del frontend, RN-02 |
| RN-06 | El panel comprueba el estado, los roles, los permisos y la contraseña vigentes de la cuenta en cada petición, no los del momento del login. | C-01 |
| RN-07 | Cierran la sesión: cuenta desactivada o eliminada, pérdida del rol `ADMIN` y contraseña cambiada o restablecida. Un cambio de permisos o de datos de la cuenta no la cierra. | C-02, C-03, C-05 |
| RN-08 | El aviso de sesión cerrada no detalla el motivo. | C-04 |
| RN-09 | La URL de la app web se configura con `APP_WEB_URL`, independiente de `CORS_ALLOWED_ORIGINS`. | C-07 |

**Reemplaza** (en lo que toca al MVC o al nombre):

- `personal-edition`: CA-04, y las partes de CA-12 y CA-23 sobre el registro del MVC. La creación de cuentas por el administrador sigue vigente.
- `user-profile`: la no regresión del registro del MVC.
- `rest-docs`: el título «Finanzas Personales API» del descriptor, y CA-14 para las cuentas sin `ADMIN`, que ya no entran al panel.
- `prd.md`: la decisión de «dos logins y dos registros»; quedan dos logins y un registro.

## 5. Datos calculados

No aplica.

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Iniciar sesión en el panel (cambia) | Solo para el rol `ADMIN` | HU-01 |
| Ver y enviar el registro del MVC (se elimina) | El registro queda en la API | HU-02 |
| Consultar Swagger (cambia el texto) | Marca Squared² | HU-03 |

## 7. Dependencias

- **Necesita de:** `personal-edition`, `mvc-admin-accounts`, `rest-docs` (ya implementados).
- **Ofrece a:** la spec de despliegue, que documentará la sección «Deployment» del README, incluida la variable `APP_WEB_URL`.

## 8. Fuera de alcance

- Sección «Deployment» del README (spec de despliegue).
- Cambios en el frontend.
- Logo, favicon, paleta y fuente de la app web en el panel.
- Sesiones de la API: refresh tokens, e invalidar el JWT al cambiar o restablecer la contraseña. Queda pendiente para otra spec.
- Cambiar el tiempo de inactividad de la sesión del panel.
- Renombrar identificadores técnicos, el repositorio o la colección de Postman («Finanzas Personales API»).
- Cambios a las pantallas de usuarios, roles y permisos más allá de la marca de la barra y el título.

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-12-07

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Cuándo pierde el acceso una sesión abierta? | A) En la siguiente petición · B) En el próximo login | A: se revisa la cuenta en cada petición. Se descartaron los refresh tokens (el panel usa sesiones de servidor) y cerrar sesiones desde cada acción (fácil de olvidar). | HU-05, CA-23, RN-06 |
| C-02 | Además de quitar el acceso, ¿qué cierra la sesión? | A) Restablecer contraseña · B) Cambiar el correo · C) Nada más | A. | CA-24, CA-27, RN-07 |
| C-03 | ¿Qué pasa si cambian los permisos y sigue siendo `ADMIN`? | A) Aplican sin cerrar · B) Cerrar · C) Próximo login | A. | CA-26, RN-07 |
| C-04 | ¿Qué ve la persona cuya sesión se cierra? | A) Login con aviso · B) Sin aviso · C) Aviso con motivo | A. | CA-23, RN-08 |

**Cambios aplicados a la spec**

- HU-05, CA-23 a CA-27 y RN-06 a RN-08 agregadas; CA-06 y CA-19 reescritos.
- Fuera de alcance: sesiones de la API y tiempo de inactividad.

### Ronda 2 — 2026-12-07

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-05 | ¿El cambio de la propia contraseña por la API cierra la sesión del panel? | A) Sí · B) Solo el restablecimiento por otro administrador | A: quien cambia una contraseña filtrada expulsa a los demás. | CA-24, RN-07 |
| C-06 | ¿Cuándo sale el mensaje de «solo administradores»? | A) Con credenciales correctas · B) Siempre que no sea `ADMIN` | A: no revela qué correos existen. | CA-03, CA-05 |
| C-07 | ¿De dónde sale la URL de la app web? | A) `APP_WEB_URL` · B) Origen de CORS · C) Fija en la plantilla | A: permite incluir la ruta base de la app. | CA-28, RN-09 |
| C-08 | ¿Cuándo aparece el enlace a la app web? | A) Siempre · B) Solo al rechazar | A: reemplaza a «Regístrate». | CA-03, CA-08 |
| C-09 | ¿Cuánta identidad de la app web se aplica? | A) Solo el nombre · B) Con logo y favicon · C) Completa | A. | CA-15 |
| C-10 | ¿Qué texto va bajo la marca en el login? | A) «Panel de administración» · B) «Tus cuentas, cuadradas.» | A: avisa antes de intentar entrar. | CA-15 |

**Cambios aplicados a la spec**

- CA-28 y RN-09 agregadas; CA-03, CA-05, CA-08, CA-15, CA-24 y RN-07 ajustados.
- La URL por defecto incluye `/finanzas-personales-front/`, la ruta base del frontend (`vite.config.js`).
- Reemplaza también CA-14 de `rest-docs` para cuentas sin `ADMIN`; identidad visual fuera de alcance.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- ~~`prd.md`: backlog, un solo registro y panel solo para `ADMIN`.~~ Aplicado el 2026-12-07 con confirmación de Jhostin.
- `architecture.md` (se actualiza al implementar): la cadena `@Order(2)` ya no es «No tocar» para este feature y comprueba la cuenta en cada petición.
