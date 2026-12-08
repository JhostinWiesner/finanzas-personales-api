# Spec: Despliegue en producción (Render + Neon)

| Campo | Valor |
|-------|-------|
| Slug | `prod-deploy` |
| Módulo | Transversal (configuración, base de datos y despliegue) |
| Responsable | Jhostin |
| Estado | Implementado |
| Última actualización | 2026-12-07 |
| Fuentes | Petición de la persona, `.claude/memory/prd.md`, `.claude/memory/architecture.md`, `docs/modelo_datos.md`, configuración y semilla actuales (`application*.properties`, `data.sql`) |

## 1. Contexto y objetivo

El backend solo está pensado para desarrollo: `dev` usa H2 en memoria con datos de demo y el perfil `prod` apunta a una base local, deja que Hibernate modifique el esquema (`ddl-auto=update`) y no crea ni roles ni catálogos, así que sobre una base vacía no se puede registrar nadie. Este feature deja la aplicación lista para una instancia pública con datos persistentes: contenedor Docker en Render (plan gratis) y PostgreSQL en Neon (plan gratis). La instancia es de uso personal real y también la usan visitantes del portafolio, cada uno con su propia cuenta; no tiene cuentas de demo. No cambia ninguna regla de negocio ni el contrato de la API.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Persona que despliega | Acceso a Render y Neon | Configurar las variables de entorno, desplegar y obtener el primer administrador. |
| Plataforma de despliegue (Render) | Ninguno (sin token) | Comprobar que la aplicación está sana. |
| Visitante / `USER` | Los de siempre | Registrarse y usar sus finanzas; sus datos se conservan entre reinicios y despliegues. |
| Cuenta inicial (`ADMIN` + `USER`) | Los de ambos roles | Es la cuenta personal de quien despliega: entra al panel MVC, administra los catálogos globales y lleva sus finanzas. |

No se agregan roles ni permisos.

## 3. Historias de usuario

### HU-01: Base de datos creada y versionada por migraciones
Como persona que despliega quiero que la aplicación cree el esquema y los catálogos en una base PostgreSQL vacía para no ejecutar SQL a mano.

**Criterios de aceptación**

- **CA-01** — Dada una base vacía (PostgreSQL en `prod`, H2 en modo PostgreSQL en `dev`), cuando la aplicación arranca, entonces las migraciones crean todas las tablas de las entidades actuales con sus claves, restricciones de unicidad, `CHECK` e índices, y la aplicación queda disponible.
- **CA-02** — Dada una base de `prod` recién creada, cuando termina el arranque, entonces contiene exactamente los catálogos de RN-03 y ninguna cuenta de acceso (salvo el administrador de HU-02), movimiento, presupuesto, deuda ni plan.
- **CA-03** — Dada una base ya migrada con datos de usuarios, cuando la aplicación se reinicia o se vuelve a desplegar, entonces las migraciones no se repiten, los catálogos no se duplican y los datos se conservan.
- **CA-04** — Dado un esquema que no coincide con las entidades, cuando la aplicación arranca (en cualquier perfil), entonces el arranque falla indicando la diferencia y Hibernate no modifica la base. *(caso de error)*
- **CA-05** — Dada la base migrada, cuando una persona se registra, inicia sesión, elige moneda y usa cuentas, categorías, movimientos, recurrentes, presupuestos, deudas, ahorro y reportes, entonces cada operación responde en PostgreSQL con el mismo código y los mismos datos que en `dev`.
- **CA-06** — Dado el perfil `dev`, cuando la aplicación arranca, entonces usa H2 en memoria en modo PostgreSQL, aplica las mismas migraciones que `prod` y después `data.sql` carga solo los datos de demo; los datos se reinician en cada arranque y las cuentas de demo y su contenido son los de hoy. Los ids de categorías pueden cambiar; las pruebas y la colección de Postman se ajustan y quedan en verde.
- **CA-31** — Los catálogos de RN-03 se definen en un solo lugar (V2): `data.sql` no inserta roles, permisos, asignaciones, tipos de cuenta ni categorías globales.
- **CA-32** — Dado Docker en ejecución, cuando se corre `./mvnw clean test`, entonces una prueba levanta PostgreSQL con Testcontainers, migra una base vacía, valida el esquema contra las entidades y ejercita las consultas propias de los repositorios. Sin Docker, esa prueba se reporta como omitida y el resto de la suite corre igual.

### HU-02: Cuenta inicial (administrador y personal) por variables de entorno
Como persona que despliega quiero crear con variables de entorno mi cuenta, a la vez de administrador y personal, para entrar al panel y usar mis finanzas sin escribir en la base ni dejar credenciales en el repositorio.

**Criterios de aceptación**

- **CA-07** — Dado que no existe ninguna cuenta con rol `ADMIN`, las variables `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `ADMIN_NAME` son válidas y ninguna cuenta usa ese correo, cuando la aplicación arranca, entonces existe una cuenta activa con esos datos, la contraseña de `ADMIN_PASSWORD` y los roles `ADMIN` y `USER`, con la que se puede iniciar sesión en el panel MVC y en la API.
- **CA-08** — Dado que ya existe una cuenta con rol `ADMIN`, activa o desactivada, cuando la aplicación arranca (con las mismas variables, con otras o sin ellas), entonces no se crea ni se modifica ninguna cuenta: no cambian roles, contraseña, nombre, estado ni moneda. Si ningún `ADMIN` está activo, se registra un aviso.
- **CA-09** — Dado que no existe ningún `ADMIN` y `ADMIN_EMAIL`, `ADMIN_PASSWORD` o `ADMIN_NAME` falta, está en blanco o es inválida (correo mal formado, contraseña que no cumple la política), cuando la aplicación arranca, entonces no crea ninguna cuenta, registra un aviso que dice qué variable falla y queda disponible. `ADMIN_CURRENCY` es opcional y no entra en esta regla. *(caso de error)*
- **CA-10** — En ningún arranque la contraseña del administrador aparece en los registros, ni en claro ni como hash.
- **CA-33** — Dado que no existe ningún `ADMIN`, las tres variables obligatorias son válidas y `ADMIN_EMAIL` (sin distinguir mayúsculas) ya es de una cuenta existente, activa o desactivada, cuando la aplicación arranca, entonces no se toca esa cuenta (ni roles, ni contraseña, ni estado, ni ningún otro dato), no se crea otra y la aplicación queda disponible. *(caso de error)*
- **CA-34** — En el caso de CA-33 se registra un aviso que dice que el correo ya está en uso y explica cómo resolverlo desde la consola de Neon.
- **CA-36** — Dado el caso de CA-07 con `ADMIN_CURRENCY` válida (un código de `GET /rest/public/currencies`), cuando la aplicación arranca, entonces la cuenta nace con esa moneda base.
- **CA-37** — Dado el caso de CA-07 sin `ADMIN_CURRENCY` (o en blanco), cuando la aplicación arranca, entonces la cuenta nace sin moneda: las operaciones financieras responden 409 hasta que la elige, una sola vez, con `PUT /rest/me/settings`.
- **CA-38** — Dado el caso de CA-07 con una `ADMIN_CURRENCY` que no está en la lista, cuando la aplicación arranca, entonces registra un aviso y crea la cuenta sin moneda, como en CA-37. *(caso de error)*
- **CA-39** — La cuenta inicial queda resuelta antes de que la aplicación acepte peticiones: nadie puede registrar `ADMIN_EMAIL` mientras arranca el primer despliegue con las variables configuradas.

### HU-03: Configuración por entorno y segura
Como persona que despliega quiero configurar la instancia solo con variables de entorno para no editar archivos ni publicar secretos.

**Criterios de aceptación**

- **CA-11** — Dadas `DB_URL` (con `sslmode=require` en Neon), `DB_USER` y `DB_PASSWORD`, cuando la aplicación arranca en `prod`, entonces se conecta a esa base.
- **CA-35** — Dado el perfil `prod` sin `DB_URL`, `DB_USER` o `DB_PASSWORD`, cuando la aplicación arranca, entonces falla con un mensaje que nombra la variable que falta. *(caso de error)*
- **CA-12** — Dada la variable `PORT`, cuando la aplicación arranca, entonces escucha en ese puerto; sin ella, en el 8080.
- **CA-13** — Dado el perfil `prod` sin `JWT_SECRET` (o con una clave no Base64 o de menos de 256 bits), cuando la aplicación arranca, entonces el arranque falla con un mensaje que nombra el problema; nunca usa una clave por defecto. En `dev` sigue funcionando sin la variable. *(caso de error)*
- **CA-14** — Dadas `CORS_ALLOWED_ORIGINS` y `APP_WEB_URL`, cuando la aplicación arranca, entonces CORS y el enlace del login del panel usan esos valores, con el comportamiento actual de `rest-cors` y `mvc-admin-only`.
- **CA-15** — Dado el perfil `prod`, cuando se pide `/finanzas-personales/h2-console/**`, entonces no hay consola y la ruta se rechaza como cualquier ruta desconocida (403); en `dev` la consola sigue disponible. *(caso de error)*
- **CA-16** — Dado el perfil `prod`, cuando la aplicación atiende peticiones, entonces los registros no muestran las sentencias SQL; en `dev` se siguen mostrando formateadas.

### HU-04: Imagen Docker que cabe en el plan gratis
Como persona que despliega quiero construir una imagen desde el repositorio para desplegarla en Render sin instalar nada más.

**Criterios de aceptación**

- **CA-17** — Dado un clon limpio del repositorio y solo Docker, cuando se construye la imagen, entonces compila con el Maven Wrapper y JDK 17 y produce una imagen que ejecuta el WAR con un JRE 17.
- **CA-18** — Dado un contenedor limitado a 512 MB de RAM, cuando arranca y atiende el recorrido de CA-05 y el panel MVC, entonces no se reinicia por falta de memoria.
- **CA-19** — Las opciones de la JVM se pueden cambiar con `JAVA_TOOL_OPTIONS` sin reconstruir la imagen.
- **CA-20** — La imagen conserva el context path `/finanzas-personales`.
- **CA-21** — El contexto de construcción excluye lo que no se necesita (`target/`, registros, historial de git) y cualquier archivo con secretos.
- **CA-22** — Dado un contenedor ejecutado sin indicar perfil, cuando arranca, entonces usa `prod`: no carga datos de demo ni expone la consola H2.
- **CA-23** — Dado el panel MVC detrás del HTTPS de Render, cuando se inicia sesión, se cierra sesión o se redirige, entonces el navegador permanece en `https://`.

### HU-05: Comprobación de salud
Como plataforma de despliegue quiero consultar la salud de la aplicación para saber cuándo enviarle tráfico y cuándo reiniciarla.

**Criterios de aceptación**

- **CA-24** — Dada la aplicación disponible, cuando se consulta `GET /finanzas-personales/actuator/health` sin token ni sesión, entonces responde 200 con estado `UP`. La respuesta no depende de la base de datos ni la consulta.
- **CA-25** — La respuesta de salud solo trae el estado: sin componentes, versiones, configuración, variables de entorno ni datos de la base.
- **CA-26** — Ningún otro endpoint de Actuator es accesible y el health check no abre sin token ninguna otra ruta: lo protegido sigue respondiendo 401 o 403 como hoy. *(caso de error)*

### HU-06: Documentación del despliegue
Como persona que clona el repositorio quiero instrucciones completas para desplegar mi propia instancia.

**Criterios de aceptación**

- **CA-27** — La sección Deployment del README explica, paso a paso, cómo construir y probar la imagen Docker, crear la base en Neon, crear el servicio en Render y configurar el health check.
- **CA-28** — El README lista cada variable de entorno con su propósito, si es obligatoria y su valor por defecto, sin secretos reales.
- **CA-29** — El README explica cómo se crea la cuenta inicial (roles `ADMIN` y `USER`, `ADMIN_CURRENCY` opcional), que las variables del administrador deben configurarse **antes del primer despliegue** para que la cuenta exista antes de que el registro público esté disponible, qué pasa si ya existe un administrador y cómo resolver desde la consola de Neon que `ADMIN_EMAIL` ya esté en uso.
- **CA-30** — El README deja claro que ambos perfiles usan las mismas migraciones de Flyway; que `dev` corre sobre H2 con datos de demo y `prod` sobre PostgreSQL sin ellos.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | En `dev` y `prod` el esquema y los catálogos cambian solo mediante migraciones versionadas de Flyway: V1 crea el esquema y V2 inserta los catálogos. Hibernate únicamente valida (`ddl-auto=validate`). Una migración ya aplicada en `prod` no se edita. | Petición de la persona, C-01 |
| RN-02 | `dev` conserva H2 en memoria (en modo PostgreSQL) y usa `data.sql` solo para los datos de demo. | C-01 |
| RN-03 | Catálogos de producción: roles `ADMIN` y `USER`; permisos `USER_READ`, `USER_WRITE`, `FINANCE_READ`, `FINANCE_WRITE`, `SAVINGS_MANAGE`, `ROLES_READ`, `ROLES_WRITE`, `PERMISSIONS_WRITE` y `CATALOG_ADMIN`, con sus descripciones actuales; `ADMIN` → `USER_READ`, `USER_WRITE`, `ROLES_READ`, `ROLES_WRITE`, `PERMISSIONS_WRITE`, `CATALOG_ADMIN`; `USER` → `FINANCE_READ`, `FINANCE_WRITE`, `SAVINGS_MANAGE`; tipos de cuenta `Efectivo`, `Cuenta Bancaria`, `Billetera Digital`; categorías globales `Alimentación`, `Transporte`, `Vivienda`, `Entretenimiento` (gasto) y `Nómina / Salario` (ingreso). | `data.sql`, `backend-admin-permissions` |
| RN-04 | Producción no contiene cuentas ni datos de demo; los visitantes se registran por la API. | Petición de la persona |
| RN-05 | La cuenta inicial se crea solo si no existe **ninguna** cuenta con rol `ADMIN` (una desactivada también cuenta), las tres variables obligatorias son válidas y `ADMIN_EMAIL` no está en uso. Nace activa y con los roles `ADMIN` y `USER`: es la cuenta personal de quien despliega. El arranque nunca modifica una cuenta existente. | Petición de la persona, C-04, C-05, C-06, C-10 |
| RN-06 | La cuenta inicial cumple las reglas de cualquier cuenta: correo válido y único (guardado en minúsculas), nombre obligatorio, política de contraseña vigente y contraseña guardada con hash. Su moneda base sale de `ADMIN_CURRENCY` si es válida; si no, queda pendiente y se elige una sola vez. | Reglas actuales del módulo 1, `personal-edition`, C-10 |
| RN-07 | Ningún secreto de producción vive en el repositorio ni en la imagen. | Petición de la persona |
| RN-08 | La imagen Docker ejecuta `prod` por defecto. | Derivada de RN-04: el perfil por defecto de la aplicación es `dev`, que publicaría cuentas con contraseña conocida |
| RN-09 | Si `ADMIN_EMAIL` ya pertenece a una cuenta, no se le cambia nada (ni roles, ni contraseña, ni estado) y se avisa cómo resolverlo desde la consola de Neon. Motivo: el correo de quien despliega es público y el registro está abierto; promover la cuenta daría `ADMIN` a quien la hubiera registrado primero. | C-04 (nueva) |
| RN-10 | La salud indica que la aplicación está viva; no comprueba la base, para no impedir que Neon se suspenda. | C-03 |

## 5. Datos calculados

No aplica.

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| `GET /actuator/health` (sin token) | Health check de Render | HU-05 |

No cambia ningún endpoint de la API ni del panel.

## 7. Dependencias

- **Necesita de:** `personal-edition` (registro abierto, moneda base), `backend-admin-permissions` (matriz de permisos), `mvc-admin-only` (panel solo `ADMIN`, `APP_WEB_URL`), `rest-cors` (`CORS_ALLOWED_ORIGINS`), `auth-jwt` (`JWT_SECRET`).
- **Ofrece a:** el despliegue del frontend (spec propia): URL pública de la API con datos persistentes.
- **Sustituye:** para bases creadas desde Flyway, `docs/migracion_permisos_admin.sql` no hace falta (V2 ya trae el estado final).

## 8. Fuera de alcance

- El frontend (tendrá su propia spec).
- Dominio propio.
- Respaldos automáticos de la base.
- Cambios de negocio, del modelo de datos o del contrato de la API.
- Migrar datos de una base `prod` creada antes de este feature: se asume que la base de Neon empieza vacía.
- Límite de intentos de login y de registros (riesgo conocido; iría en una spec propia).

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-12-07

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Flyway también en `dev` y cómo no duplicar los catálogos? (P-01, P-04) | A) Solo `prod`, con prueba que compare · B) También en `dev` · C) Solo `prod`, sin prueba | B: V1 se prueba en cada arranque y los catálogos quedan una sola vez; se aceptan los cambios de ids en semilla, pruebas y Postman. | HU-01, CA-01, CA-04, CA-06, CA-31, RN-01, RN-02 |
| C-02 | ¿Prueba contra PostgreSQL con Testcontainers? (P-02) | A) Esquema y consultas, se omite sin Docker · B) Docker obligatorio · C) Solo esquema · D) Sin Testcontainers | A: cubre migraciones y consultas sin obligar a tener Docker para las pruebas. | CA-05, CA-32 |
| C-03 | ¿Qué usa el health check? (P-03) | A) Actuator sin base · B) Actuator con base · C) Endpoint existente | A: confirma que la aplicación está viva sin despertar a Neon. | CA-24 a CA-26, RN-10 |
| C-04 | ¿Qué pasa si `ADMIN_EMAIL` ya es de una cuenta? (P-05) | A) No tocar y avisar · B) Darle rol `ADMIN` · C) Fallar el arranque | **A** (cambiada en la ronda 4; antes B): el correo es público en GitHub y con B quien lo registrara primero quedaría como administrador, con su propia contraseña, al reiniciar. | CA-29, CA-33, CA-34, RN-09 |

### Ronda 2 — 2026-12-07

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-05 | ¿Y si las variables del administrador están incompletas o son inválidas? (P-06) | A) Avisar y arrancar · B) Fallar el arranque · C) `ADMIN_NAME` opcional | A: las tres son obligatorias y la API sigue disponible para los visitantes. | CA-09, RN-05 |
| C-06 | ¿Un `ADMIN` desactivado cuenta como existente? (P-07) | A) Sí · B) No | A: recuperar el acceso se hace desde la consola de Neon. | CA-08, RN-05 |
| C-07 | ¿Las variables de la base son obligatorias en `prod`? (P-08) | A) Obligatorias · B) Valores locales por defecto | A: un olvido falla con un mensaje claro. | CA-35 |
| C-08 | ¿Límite de intentos de login y registro? (P-09) | A) Fuera de alcance · B) Incluirlo | A: se anota como riesgo conocido. | §8 |

### Ronda 3 — 2026-12-07

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-09 | ¿Y si la cuenta que usa `ADMIN_EMAIL` está desactivada? | A) No tocar y avisar · B) Promover sin reactivar · C) Promover y reactivar | **Absorbida por la nueva C-04:** ninguna cuenta existente se toca, activa o no. | CA-33, RN-09 |

### Ronda 4 — 2026-12-07

Ajustes pedidos por la persona después de la ronda 3.

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-10 | ¿La cuenta personal y la de administrador son distintas? ¿Con qué moneda nace? | A) Cuenta solo `ADMIN` · B) Una sola cuenta `ADMIN` + `USER`, con `ADMIN_CURRENCY` opcional | B: son la misma cuenta; sin `ADMIN_CURRENCY` válida queda con moneda pendiente. | HU-02, CA-07, CA-09, CA-36 a CA-38, RN-05, RN-06 |
| C-11 | ¿Se mantiene la promoción de una cuenta existente (C-04)? | A) No tocar y avisar · B) Darle rol `ADMIN` | A: reemplaza la decisión de C-04 y absorbe C-09. | CA-08, CA-29, CA-33, CA-34, RN-05, RN-09 |

**Cambios aplicados a la spec**

- Flyway pasa a `dev` (CA-01, CA-04, CA-06, CA-30, RN-01, RN-02) y los catálogos quedan solo en V2 (CA-31).
- Nuevos CA-32 (Testcontainers), CA-33 y CA-34 (cuenta existente) y CA-35 (variables de la base).
- Ronda 4: la cuenta inicial es `ADMIN` + `USER` (CA-07, CA-36 a CA-38, RN-05, RN-06), no se modifica ninguna cuenta existente (CA-08, CA-33, CA-34, RN-09), CA-29 pide configurar las variables antes del primer despliegue y CA-39 exige resolver la cuenta antes de aceptar peticiones.
- Precisados CA-07 a CA-09, CA-24 a CA-26 y CA-29; nuevas RN-09 y RN-10.

**Cambios pendientes fuera de la spec** (al implementar)

- `.claude/memory/architecture.md`: perfiles (Flyway y `validate` en ambos), health check, despliegue en Render y que `docs/migracion_permisos_admin.sql` ya no se usa en bases nuevas.
- `.claude/memory/conventions.md`: un cambio de esquema o de catálogo se hace con una migración nueva.
