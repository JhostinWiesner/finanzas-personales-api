# Informe de implementación: Documentación Swagger de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-docs` |
| Rama | `feature/rest-docs` |
| Fecha de inicio | 2026-11-09 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `RestExceptionHandler` y su `ProblemDetail` | `exception/` | Es el formato real de los errores `400/403/404/409/500`; se documenta con `org.springframework.http.ProblemDetail`, no con un esquema propio. |
| Cadena `@Order(3)` de `WebSecurityConfig` | `config/` | Se le agregan los `permitAll` de la documentación; las cadenas `@Order(1)` y `@Order(2)` no se tocan. |
| Patrón `@SpringBootTest` + `@AutoConfigureMockMvc` con JsonPath | `controller/rest/*Test`, `security/*Test` | Estilo de las pruebas de integración nuevas. |
| `RestSecurityIntegrationTest` (CA-01: `/rest/anything` sin token → 401, y `/rest/public/**` accesible) | `src/test/java/com/icesi/security/` | Ya prueba la cadena `@Order(1)`; `DocsSecurityRegressionTest` no repite esos casos, solo agrega los que faltan. |
| Usuario semilla `laura.perez@icesi.edu.co` / `password123` | `data.sql` | Login del MVC en la prueba de regresión. |
| Los 8 controladores y `*Response`/`*Request` existentes | `controller/rest/`, `dto/` | Springdoc genera los esquemas básicos desde los records; no se agregan DTOs. |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `pom.xml` | raíz | Dependencia `springdoc-openapi-starter-webmvc-ui` 3.2.0. |
| `application.properties` | `src/main/resources` | Las cuatro propiedades `springdoc.*`. |
| `WebSecurityConfig` | `config/` | Un `requestMatchers(...).permitAll()` más en `@Order(3)`. |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `OpenApiConfig` | No hay ninguna configuración de OpenAPI: información de la API, esquema `bearerAuth` y el personalizador de `ProblemDetail`. |
| `OpenApiConfigTest` | No hay pruebas de configuración; prueba el personalizador sin Spring. |
| `OpenApiDocsIntegrationTest` y paquete `src/test/java/com/icesi/config/` | No existían pruebas del descriptor. |
| `DocsSecurityRegressionTest` | No había prueba del login del MVC ni de `/mvc/admin/**` sin sesión; el resto de las comprobaciones de seguridad ya existen. |

### Contradicciones entre el código y la memoria

- `architecture.md` y `conventions.md` marcan Swagger como «diferido (`rest-docs`)»: es lo que este feature levanta (T10). No hay otra contradicción.
- El plan decía «25 protegidas y 8 públicas»; las cifras correctas son 27 y 6. Ya corregido en el plan y en las tareas.

### Impacto en el plan

- Ninguno. La estructura de paquetes, las firmas y los nombres de rutas coinciden con lo que el plan supone.

## 2. Bitácora

Los commits quedan **pendientes**: la persona commitea tras revisar (no se hace `git commit` ni `push`).

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | pendiente | 2 (`pom.xml`, `application.properties`) | 0 (las 1019 pruebas existentes levantan el contexto con springdoc) | Ninguna. springdoc 3.2.0 arranca con Spring Boot 4.1.1 (su POM padre es Boot 4.1.2): no hizo falta el respaldo 3.1.1. En el arranque, springdoc avisa que `/v3/api-docs` y `/swagger-ui.html` están habilitados por defecto; es coherente con la decisión de dejarlos públicos en todos los perfiles (RN-04). |
| T02 | pendiente | 3 (`WebSecurityConfig` y dos clases de prueba nuevas) | 10 (4 en `OpenApiDocsIntegrationTest`, 6 en `DocsSecurityRegressionTest`) | Una prueba extra frente a lo listado: el login del MVC con contraseña errónea (CA-14) y la comprobación de que la regla no abre rutas vecinas (`/v3/otra`, `/swagger-uix`, CA-16). La redirección de `/mvc/admin/users` es la URL relativa `/mvc/auth/login` (se ajustó la aserción). |
| T03 | pendiente | 3 (`OpenApiConfig`, `OpenApiConfigTest`, `OpenApiDocsIntegrationTest` ampliada) | 9 (6 en `OpenApiConfigTest`, 3 en `OpenApiDocsIntegrationTest`: `bearerAuth`, información de la API y que `ProblemDetail` esté publicado) | Ninguna. El esquema `ProblemDetail` aparece en el descriptor real (`components.schemas.ProblemDetail`), lo que confirma que el personalizador se aplica en la aplicación y no solo en la prueba unitaria. |
| T04 | pendiente | 3 (`AuthRestController`, `PublicCatalogRestController`, `OpenApiDocsIntegrationTest` ampliada) y `OpenApiConfig`/`OpenApiConfigTest` ajustados | 36 casos (la infraestructura parametrizada: 6 pruebas × las 6 operaciones, más las pruebas del personalizador) | **Corrección al plan §4:** springdoc rellena toda `@ApiResponse` sin contenido con el esquema de retorno del método, también en los errores (el `400` del login salía con el esquema `TokenResponse`). El personalizador ahora **reemplaza** siempre el contenido de `400/403/404/409/500` por `ProblemDetail` y quita el contenido generado del `401` (salvo el del login, que lo declara). `OpenApiConfigTest` se ajustó (7 pruebas). El script de anotación inserta los imports en su lugar para respetar el estilo del proyecto (`java.*` al final). |
| T05 | pendiente | 2 (`ProfileRestController`, `OpenApiDocsIntegrationTest`) | 34 (4 operaciones × 6 pruebas parametrizadas, más la prueba nueva de parámetros internos aplicada a las 10 operaciones ya cubiertas) | Ninguna. Springdoc ignora `@AuthenticationPrincipal` por sí solo: no hizo falta `@Parameter(hidden = true)`; la prueba `authenticatedPrincipalIsNotAParameter` lo comprueba. |
| T06 | pendiente | 3 (`AccountTypeRestController`, `CategoryRestController`, `OpenApiDocsIntegrationTest`) | 70 (10 operaciones × 7 pruebas parametrizadas) | Ninguna. |
| T07 | pendiente | 2 (`FinancialAccountRestController`, `OpenApiDocsIntegrationTest`) | 49 (7 operaciones × 7 pruebas parametrizadas) | Ninguna. |
| T08 | pendiente | 3 (`CurrencyRestController`, `AcademicProgramRestController`, `OpenApiDocsIntegrationTest`) | 42 (6 operaciones × 7 pruebas parametrizadas) | Ninguna. Con esto la tabla `EXPECTED` tiene las 33 operaciones de A (27 protegidas, 6 públicas). Limitación a tener presente: los códigos esperados de la tabla salen de las specs y de Postman, y la prueba comprueba que la anotación coincide con la tabla; no ejecuta cada endpoint para verificar que realmente devuelva cada código (eso lo cubren las pruebas de controlador y Postman). |
