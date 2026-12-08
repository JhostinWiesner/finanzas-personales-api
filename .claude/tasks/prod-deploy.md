# Tasks: Despliegue en producción (Render + Neon)

| Campo | Valor |
|-------|-------|
| Slug | `prod-deploy` |
| Plan | [`plan/prod-deploy.md`](../plan/prod-deploy.md) |
| Responsable | Jhostin |
| Rama | `feature/prod-deploy` |
| Estado | Implementado |
| Bloqueos externos | Docker Desktop encendido para T03, T09, T11 y T14 (sin él las pruebas de PostgreSQL se omiten y esas tareas no se pueden dar por verificadas) |

Los mensajes de commit son la propuesta por tarea; el agente solo commitea si la persona lo autoriza para este feature.

## Progreso

- [x] T01 — Flyway: V1, V2 y semilla de `dev` solo con la demo
- [x] T02 — Configuración por perfil y variables obligatorias en `prod`
- [x] T03 — Pruebas de esquema y consultas sobre PostgreSQL
- [x] T04 — Consultas para la cuenta inicial
- [x] T05 — Servicio de la cuenta inicial
- [x] T06 — Crear la cuenta inicial al arrancar
- [x] T07 — Consola H2 solo en `dev` [P]
- [x] T08 — Health check con Actuator
- [x] T09 — Recorrido completo sobre PostgreSQL
- [x] T10 — Postman: ids de la semilla y salud
- [x] T11 — Imagen Docker para 512 MB
- [x] T12 — README: despliegue y perfiles [P]
- [x] T13 — Memoria del proyecto [P]
- [x] T14 — Verificación final

---

## T01 — Flyway: V1, V2 y semilla de `dev` solo con la demo

**Cubre:** HU-01, CA-01, CA-06, CA-31, RN-01, RN-02, RN-03
**Depende de:** —

Va en un solo commit porque ninguna de sus partes arranca sin las otras.

**Archivos**

- `[modificar]` `pom.xml`
- `[nuevo]` `src/main/resources/db/migration/V1__create_schema.sql`
- `[nuevo]` `src/main/resources/db/migration/V2__insert_catalogs.sql`
- `[nuevo]` `src/main/java/com/icesi/config/FlywayDevConfig.java`
- `[modificar]` `src/main/resources/application.properties`
- `[modificar]` `src/main/resources/application-dev.properties`
- `[modificar]` `src/main/resources/data.sql`
- `[modificar]` `src/test/java/com/icesi/repository/DemoSeedIntegrationTest.java`

**Cambios**

- Agregar `spring-boot-starter-flyway` y `flyway-database-postgresql` (runtime).
- V1: exportar el esquema con Hibernate y el dialecto de PostgreSQL (exportación temporal, no se commitea) y ordenarlo: 17 tablas, 9 `CHECK`, 3 `UNIQUE` con nombre, 2 índices, claves foráneas y `UNIQUE` restantes con nombres `fk_...` / `uq_...` (plan §5).
- V2: catálogos de RN-03 en el orden del plan, sin ids a mano.
- `FlywayDevConfig` (`@Profile("dev & !prod")`): `clean()` y `migrate()`.
- Común: `spring.jpa.hibernate.ddl-auto=validate`.
- `dev`: URL con `MODE=PostgreSQL` (sin `DATABASE_TO_LOWER`), `spring.flyway.clean-disabled=false`; quitar `ddl-auto` y `defer-datasource-initialization`.
- `data.sql`: quitar los catálogos y renumerar en una sola pasada 4→6, 5→7, 6→4, 7→5 en presupuestos, recurrentes y movimientos, incluidos los `INSERT ... SELECT`.
- Casos nuevos en `DemoSeedIntegrationTest`: la semilla no inserta catálogos; hay 5 categorías globales y las 2 propias, y cada movimiento conserva su categoría (por nombre).

**Validación**

- `./mvnw clean test` en verde, sin editar otras pruebas (el ensayo del plan dio 2024 en verde).
- `./mvnw spring-boot:run` arranca y el registro muestra las dos migraciones aplicadas.

**Commit:** `feat(prod-deploy): add flyway migrations and keep only demo data in data.sql (prod-deploy T01)`

---

## T02 — Configuración por perfil y variables obligatorias en `prod`

**Cubre:** HU-03, CA-11 a CA-14, CA-16, CA-35, RN-07
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/config/ProdEnvironmentCheck.java`
- `[modificar]` `src/main/resources/application.properties`
- `[modificar]` `src/main/resources/application-dev.properties`
- `[modificar]` `src/main/resources/application-prod.properties`
- `[nuevo]` `src/test/java/com/icesi/config/ProdEnvironmentCheckTest.java`

**Cambios**

- `server.port=${PORT:8080}`.
- Mover `show-sql`, `format_sql` y `app.jwt.secret` (con su clave de desarrollo) a `dev`.
- `prod`: las propiedades del plan §7 (variables sin valor por defecto, `spring.sql.init.mode=never`, cabeceras reenviadas, hilos y pool); quitar `ddl-auto=update` y la URL fija.
- `ProdEnvironmentCheck`: falla antes de crear el origen de datos, nombrando todas las variables que faltan o están en blanco.
- `CORS_ALLOWED_ORIGINS` y `APP_WEB_URL` no cambian.

**Validación**

- `./mvnw clean test` en verde (`ProdEnvironmentCheckTest` y las pruebas existentes de JWT y CORS).
- Arrancar con `--spring.profiles.active=prod` sin variables falla y el mensaje nombra las cuatro.

**Commit:** `feat(prod-deploy): configure profiles by environment and require prod variables (prod-deploy T02)`

---

## T03 — Pruebas de esquema y consultas sobre PostgreSQL

**Cubre:** CA-01 a CA-04, CA-32
**Depende de:** T02 · Docker encendido

**Archivos**

- `[modificar]` `pom.xml`
- `[nuevo]` `src/test/java/com/icesi/postgres/PostgresTestBase.java`
- `[nuevo]` `src/test/java/com/icesi/postgres/PostgresSchemaTest.java`
- `[nuevo]` `src/test/java/com/icesi/postgres/PostgresRepositoryQueriesTest.java`

**Cambios**

- Agregar `testcontainers-postgresql` y `testcontainers-junit-jupiter` (test).
- `PostgresTestBase`: perfil `prod`, `@Testcontainers(disabledWithoutDocker = true)`, contenedor `postgres:17-alpine` estático y compartido que arranca en `@DynamicPropertySource`.
- `PostgresSchemaTest`: validación al arrancar, catálogos exactos y ninguna cuenta, restricciones e índices por nombre, segunda migración sin cambios, arranque fallido sobre una base con una columna borrada.
- `PostgresRepositoryQueriesTest`: ejecuta por reflexión todos los métodos declarados en los repositorios dentro de una transacción revertida; falla si un tipo de parámetro no tiene muestra.
- Si PostgreSQL revela un fallo, corregirlo aquí (V1, V2 o la consulta) sin cambiar el contrato; si exige cambiar el contrato, detenerse y volver al plan.

**Validación**

- `./mvnw clean test` en verde con Docker: las dos clases **se ejecutan**, no aparecen omitidas.
- Con Docker apagado la suite sigue en verde y las dos clases salen como omitidas.

**Commit:** `test(prod-deploy): verify migrations and repository queries on postgresql (prod-deploy T03)`

---

## T04 — Consultas para la cuenta inicial

**Cubre:** CA-08, CA-33, RN-05, RN-09
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IAccessAccountRepository.java`
- `[modificar]` `src/test/java/com/icesi/repository/AccessAccountAuthoritiesRepositoryTest.java`

**Cambios**

- Agregar `existsByRoles_Name`, `existsByRoles_NameAndStatus` y `existsByEmailIgnoreCase`.
- Casos con la semilla: hay `ADMIN` activo; un rol sin cuentas activas devuelve `false`; correo con otras mayúsculas.

**Validación**

- `./mvnw clean test` en verde, incluida `PostgresRepositoryQueriesTest`, que toma las consultas nuevas sola.

**Commit:** `feat(prod-deploy): add admin and email existence queries (prod-deploy T04)`

---

## T05 — Servicio de la cuenta inicial

**Cubre:** CA-07 a CA-10, CA-33, CA-34, CA-36 a CA-38, RN-05, RN-06, RN-09
**Depende de:** T04

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/IInitialAccountService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/InitialAccountServiceImpl.java`
- `[nuevo]` `src/main/java/com/icesi/service/result/InitialAccountOutcome.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/InitialAccountServiceImplTest.java`

**Cambios**

- Implementar los pasos 1 a 4b del plan §6, validando todo antes de llamar a otros servicios.
- Reutilizar `createAdminAccount`, `assignRole` y `chooseCurrency`; no duplicar reglas.
- Avisos en inglés, sin contraseña, hash ni correo; el de correo ocupado explica la salida desde Neon.

**Validación**

- `./mvnw clean test` en verde con los casos de `InitialAccountServiceImplTest` del plan §8.

**Commit:** `feat(prod-deploy): add initial account service (prod-deploy T05)`

---

## T06 — Crear la cuenta inicial al arrancar

**Cubre:** HU-02, CA-02, CA-07, CA-37, CA-39
**Depende de:** T05

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/config/InitialAccountInitializer.java`
- `[modificar]` `src/main/resources/application.properties`
- `[nuevo]` `src/test/java/com/icesi/config/InitialAccountIntegrationTest.java`
- `[modificar]` `src/test/java/com/icesi/postgres/PostgresSchemaTest.java`

**Cambios**

- Propiedades `app.admin.email|password|name|currency` desde `ADMIN_*`, vacías por defecto.
- `InitialAccountInitializer` (`SmartInitializingSingleton`).
- Prueba de integración del plan §8 (H2 propio sin `data.sql`).
- `PostgresTestBase` define `ADMIN_*`, así que `PostgresSchemaTest` pasa a esperar exactamente una cuenta: la inicial.

**Validación**

- `./mvnw clean test` en verde.
- En `dev`, el arranque no crea ninguna cuenta ni emite avisos (ya hay un `ADMIN`).

**Commit:** `feat(prod-deploy): create initial account before serving requests (prod-deploy T06)`

---

## T07 — Consola H2 solo en `dev` [P]

**Cubre:** CA-15
**Depende de:** T02

**Archivos**

- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[nuevo]` `src/test/java/com/icesi/security/H2ConsoleDisabledIntegrationTest.java`

**Cambios**

- En la cadena `@Order(3)`, aplicar las reglas de `/h2-console/**`, su exclusión de CSRF y `frameOptions.sameOrigin()` solo con `spring.h2.console.enabled=true`.
- Sin tocar las cadenas `@Order(1)` y `@Order(2)`.

**Validación**

- `./mvnw clean test` en verde: `/h2-console/` responde 403 con la consola deshabilitada.
- En `dev`, la consola carga en el navegador o con `curl` (200, incluidos sus marcos).

**Commit:** `feat(prod-deploy): expose h2 console rules only when enabled (prod-deploy T07)`

---

## T08 — Health check con Actuator

**Cubre:** E1, HU-05, CA-24 a CA-26, RN-10
**Depende de:** T07 (mismo archivo de seguridad)

**Archivos**

- `[modificar]` `pom.xml`
- `[modificar]` `src/main/resources/application.properties`
- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[nuevo]` `src/test/java/com/icesi/security/HealthEndpointIntegrationTest.java`

**Cambios**

- Agregar `spring-boot-starter-actuator` y las propiedades `management.*` del plan §7.
- `permitAll` solo para la ruta exacta `/actuator/health`.
- Pruebas del plan §8.

**Validación**

- `./mvnw clean test` en verde (también `OpenApiDocsIntegrationTest`: Actuator no aparece en Swagger).
- `curl` sin token a `/finanzas-personales/actuator/health` devuelve exactamente `{"status":"UP"}`.

**Commit:** `feat(prod-deploy): add public health endpoint (prod-deploy T08)`

---

## T09 — Recorrido completo sobre PostgreSQL

**Cubre:** CA-05, CA-11, CA-23
**Depende de:** T06 · Docker encendido

**Archivos**

- `[nuevo]` `src/test/java/com/icesi/postgres/PostgresJourneyTest.java`

**Cambios**

- Recorrido del plan §8 con JWT real, comprobando montos calculados; búsqueda de cuentas del panel; redirección `https` con `X-Forwarded-Proto`.
- Fechas relativas con `BusinessClock.ZONE`.
- Un fallo propio de PostgreSQL se corrige aquí con la misma condición de T03.

**Validación**

- `./mvnw clean test` en verde con Docker y la clase **ejecutada**.

**Commit:** `test(prod-deploy): cover the full api journey on postgresql (prod-deploy T09)`

---

## T10 — Postman: ids de la semilla y salud

**Cubre:** CA-06, CA-24, plan §10
**Depende de:** T01, T08

**Archivos**

- `[nuevo]` `src/test/postman/apply-prod-deploy.cjs`
- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- Script idempotente: `seedGymCategoryId` = 6, `categoryIdOtroUsuario` = 7 y el request `Verificar: salud` al inicio de `0 - Login`.
- Comprobar si `apply-personal-edition.cjs` restauraría los valores anteriores y anotarlo en el informe.

**Validación**

- Ejecutar el script dos veces no cambia nada la segunda.
- `npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json` sobre `dev` recién iniciado: 0 fallos.

**Commit:** `test(prod-deploy): update seed ids and add health request to postman (prod-deploy T10)`

---

## T11 — Imagen Docker para 512 MB

**Cubre:** HU-04, CA-03, CA-12, CA-17 a CA-23
**Depende de:** T06, T08 · Docker encendido

**Archivos**

- `[nuevo]` `Dockerfile`
- `[nuevo]` `.dockerignore`

**Cambios**

- Dockerfile en dos etapas y `.dockerignore` por lista blanca (plan §7), con `chmod +x mvnw`.

**Validación** (resultados y cifras al informe)

- `docker build` desde un clon limpio.
- Contra un PostgreSQL en contenedor, `docker run --memory=512m` sin indicar perfil: arranca en `prod`, sin cuentas de demo y con `/h2-console` en 403.
- Registro, login, un recorrido por la API y el panel; `docker stats` anotado y sin reinicios por memoria.
- Con `PORT=10000` escucha ahí; `JAVA_TOOL_OPTIONS` sobrescrito se aplica.
- `curl` al panel con `X-Forwarded-Proto: https` redirige a `https://`.
- Reiniciar el contenedor conserva los datos y no repite migraciones.
- El WAR y la imagen no contienen secretos.

**Commit:** `build(prod-deploy): add multi-stage dockerfile (prod-deploy T11)`

---

## T12 — README: despliegue y perfiles [P]

**Cubre:** HU-06, CA-27 a CA-30
**Depende de:** T11

**Archivos**

- `[modificar]` `README.md`

**Cambios**

- En inglés, como el resto del README: reescribir Deployment (Docker, tabla de variables con obligatoriedad y valor por defecto, Neon con PostgreSQL 17 y conexión directa, paso de la URL de Neon a `jdbc:...?sslmode=require`, Render y health check).
- Cuenta inicial: variables **antes del primer despliegue**, roles, `ADMIN_CURRENCY`, qué pasa si ya existe un `ADMIN` y el SQL para Neon cuando `ADMIN_EMAIL` está en uso.
- Perfiles: Flyway en ambos; `dev` con H2 y demo, `prod` sin demo. Actualizar la URL JDBC de la consola H2, la sección `prod`, la tabla de cadenas de seguridad y la pila.
- Limitaciones del plan gratis (arranque lento, suspensión) y que no hay respaldos ni límite de intentos.

**Validación**

- Seguir los pasos de Docker del README tal como están escritos funciona.
- El SQL documentado se prueba contra el PostgreSQL de T11.

**Commit:** `docs(prod-deploy): document docker, neon and render deployment (prod-deploy T12)`

---

## T13 — Memoria del proyecto [P]

**Cubre:** plan §11 (cambios propuestos a la memoria)
**Depende de:** T11

**Archivos**

- `[modificar]` `.claude/memory/architecture.md`
- `[modificar]` `.claude/memory/conventions.md`
- `[modificar]` `.claude/memory/prd.md`

**Cambios**

- `architecture.md`: dependencias, perfiles, `/actuator/health`, cuenta inicial, Docker/Render/Neon; el script de permisos queda como histórico.
- `conventions.md`: migraciones nuevas (nunca editar una aplicada), SQL válido en PostgreSQL y H2, catálogos fuera de `data.sql`, prueba de PostgreSQL para consultas.
- `prd.md`: de dónde salen los permisos y el despliegue actual.

**Validación**

- Lo escrito coincide con el código.

**Commit:** `docs(prod-deploy): update project memory (prod-deploy T13)`

---

## T14 — Verificación final

**Cubre:** todo el feature
**Depende de:** T01 a T13 · Docker encendido

**Archivos**

- `[nuevo]` `.claude/tasks/prod-deploy-report.md`
- `[modificar]` `AGENTS.md`, `.claude/specs/prod-deploy.md`, `.claude/plan/prod-deploy.md`, `.claude/tasks/prod-deploy.md`

**Validación**

- [x] `./mvnw clean verify` en verde con Docker, sin pruebas omitidas.
- [x] Colección completa de Postman con Newman sobre `dev` recién iniciado, sin fallos.
- [x] Swagger sigue mostrando las mismas operaciones.
- [x] El login y las pantallas del MVC siguen funcionando.
- [x] Toda HU, CA y RN de la spec está cubierta; lo verificado a mano queda anotado.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `chore(prod-deploy): verify feature (prod-deploy T14)`

---

## Después de las tareas (lo hace la persona)

Crear la base en Neon y el servicio en Render siguiendo el README, con las variables `ADMIN_*` configuradas antes del primer despliegue, y comprobar la instancia publicada.
