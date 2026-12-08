# Informe de implementación: Despliegue en producción (Render + Neon)

| Campo | Valor |
|-------|-------|
| Slug | `prod-deploy` |
| Rama | `feature/prod-deploy` |
| Fecha de inicio | 2026-12-07 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `createAdminAccount`, `assignRole` | `service/impl/AccessAccountServiceImpl` | Crear la cuenta inicial con `ADMIN` y `USER` |
| `chooseCurrency` | `service/impl/UserSettingsServiceImpl` | Moneda de la cuenta inicial |
| `EmailPolicy`, `PasswordPolicy`, `CurrencyCatalog` | `util/` | Validar las variables `ADMIN_*` |
| Validación de la clave | `security/JwtService` | `JWT_SECRET` con formato inválido |
| `DemoSeedIntegrationTest` | `test/.../repository` | Comprobar la semilla recortada |
| `apply-personal-edition.cjs` | `src/test/postman/` | Patrón del script de Postman |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `IAccessAccountRepository` | `repository/` | Tres consultas de existencia |
| `WebSecurityConfig` (cadena `@Order(3)`) | `config/` | Salud pública y consola H2 condicionada |
| `application*.properties`, `data.sql`, `pom.xml` | — | Flyway, perfiles y dependencias |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| Migraciones `V1` y `V2` | No había migraciones |
| `FlywayDevConfig`, `ProdEnvironmentCheck`, `InitialAccountInitializer` | No había configuración de arranque |
| `IInitialAccountService` | Ningún servicio resuelve la primera cuenta |
| `test/.../postgres/` | No había pruebas sobre PostgreSQL |
| `Dockerfile`, `.dockerignore` | No había imagen |

### Contradicciones entre el código y la memoria

- La skill pide la rama `feature/rest-<feature>`; el plan aprobado usa `feature/prod-deploy`. Se sigue el plan.
- `mvnw` está en git sin permiso de ejecución (`100644`); el Dockerfile lo resuelve.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `ade2638` | pom, V1, V2, FlywayDevConfig, properties, data.sql | 2 (2026 en verde) | Ninguna |
| T02 | `aa74fd5` | ProdEnvironmentCheck, 3 properties | 7 (2033 en verde) | Ninguna |
| T03 | `2bd359c` | pom, 3 clases en test/postgres | 82 (2115 en verde con Docker) | Una base por clase en vez de una compartida. Sin Docker se comprobó ejecutando en un contenedor sin acceso a Docker |
| T04 | `53a2ace` | IAccessAccountRepository | 2 (2120 en verde) | Ninguna |
| T05 | `d3c4926` | interfaz, servicio, resultado | 19 (2139 en verde) | Ninguna |
| T06 | `8d4a85b` | InitialAccountInitializer, application.properties | 4 (2143 en verde) | Ninguna |
| T07 | `f6d3ad3` | WebSecurityConfig | 1 (2144 en verde) | Ninguna |
| T08 | `34c9808` | pom, application.properties, WebSecurityConfig | 10 (2154 en verde) | Ninguna |
| T09 | `6ed513d` | PostgresJourneyTest | 3 (2157 en verde con Docker) | Ninguna |
| T10 | `e3ac2af` | apply-prod-deploy.cjs, colección | Newman 341 requests, 888 aserciones, 0 fallos | apply-personal-edition.cjs no restaura los ids |
| T11 | `57d7baa` | Dockerfile, .dockerignore | Manual: imagen desde clon limpio, 512 MB, pico 357 MiB, sin OOM | Se agregó `-XX:TieredStopAtLevel=1` tras medir (arranque a 0,1 CPU: 505 s → 259 s) |
| T12 | `f208904` | README | Manual: pasos de Docker y SQL de Neon probados contra la imagen | Ninguna |
| T13 | `7464585` | architecture, conventions, prd | — | Ninguna |
| T14 | este commit | informe, estados, AGENTS.md, comentario del Dockerfile | `clean verify` y Newman | Ninguna |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` (con Docker) | OK, 0 omitidas |
| Cobertura de las clases nuevas (JaCoCo, líneas / ramas) | `InitialAccountServiceImpl` 100 % / 96,2 %; `ProdEnvironmentCheck` 100 % / 100 %; `InitialAccountInitializer` y `FlywayDevConfig` 100 %. Total del proyecto 95,4 % / 87,5 % |
| Pruebas totales / nuevas | 2157 / 133 |
| Colección de Postman con Newman | 341 requests, 888 aserciones, 0 fallos |
| Swagger | 84 operaciones, todas bajo `/rest`; no se tocó ningún controlador |
| MVC sin regresiones | Login y pantallas del panel en 200; sin cambios en `controller/` ni `templates/` |

### Comprobaciones manuales sobre la imagen (PostgreSQL 17 local)

- Imagen construida desde un clon limpio (562 MB); el proceso corre como `appuser` y en `/app` solo está el WAR.
- Con 512 MB: recorrido, panel, 400 logins y 1500 reportes con 25 en paralelo; pico de 357 MiB, 0 reinicios, 0 OOM.
- Con 0,1 CPU (lo que da el plan gratis): arranque 259 s, primer login 11 s, siguientes 1,8 s.
- Sin indicar perfil usa `prod`; `PORT=10000` respetado; `JAVA_TOOL_OPTIONS` se puede sobrescribir.
- La cuenta inicial se crea antes de que Tomcat abra el puerto; al reiniciar no se re-migra y los datos siguen.
- `JWT_SECRET` corto: el proceso termina con código 1. CORS y `APP_WEB_URL` toman las variables. Sin SQL, contraseña ni hash en los registros.
- Los comandos de Docker y el SQL de recuperación del README se ejecutaron tal como están escritos.

## 4. Trazabilidad final

| HU | CA | Verificación |
|----|----|--------------|
| HU-01 migraciones | 01–06, 31, 32 | `PostgresSchemaTest`, `PostgresRepositoryQueriesTest`, `PostgresJourneyTest`, `DemoSeedIntegrationTest`; reinicio con datos a mano |
| HU-02 cuenta inicial | 07–10, 33, 34, 36–39 | `InitialAccountServiceImplTest`, `InitialAccountIntegrationTest`; casos del correo ocupado y admin inactivo a mano |
| HU-03 configuración | 11–16, 35 | `ProdEnvironmentCheckTest`, `H2ConsoleDisabledIntegrationTest`, pruebas de `rest-cors` y `mvc-admin-only`; CA-12, 13, 14 y 16 también a mano |
| HU-04 imagen | 17–23 | A mano (arriba); CA-23 además en `PostgresJourneyTest` |
| HU-05 salud | 24–26 | `HealthEndpointIntegrationTest`, request «Verificar: salud» de Postman |
| HU-06 documentación | 27–30 | Revisión del README |

## 5. Hallazgos y pendientes

- **Nada se ha probado en Render ni en Neon reales.** Falta crear la base y el servicio y comprobar la instancia publicada (HTTPS, `sslmode=require`, health check).
- **Arranque lento en el plan gratis:** unos 4 minutos con 0,1 CPU, y se repite cada vez que la instancia despierta. Queda documentado en el README. La cifra sale de una limitación local de CPU, no de Render.
- La comparación 505 s → 259 s de la bitácora no fue controlada: la corrida de 505 s usaba además otras opciones de JVM. Muestra la dirección de la mejora, no su tamaño exacto.
- Sin límite de intentos de login ni de registro, y sin respaldos automáticos (fuera de alcance por la spec).
- `mvnw` sigue en git sin permiso de ejecución (`100644`); el Dockerfile lo compensa.
- Las pruebas de PostgreSQL se omiten sin Docker: un `BUILD SUCCESS` con omitidas no valida las migraciones.

## 6. Cambios en la memoria

- `architecture.md`: dependencias, Flyway y perfiles, cuenta inicial, salud y despliegue.
- `conventions.md`: reglas de migraciones y pruebas sobre PostgreSQL.
- `prd.md`: origen del catálogo de permisos y de la primera cuenta.
