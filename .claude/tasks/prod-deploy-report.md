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
