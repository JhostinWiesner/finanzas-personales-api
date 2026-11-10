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
| T09 | pendiente | 1 (`OpenApiDocsIntegrationTest`) | 3 (totales: 33 operaciones con 27 protegidas y 6 públicas; las 8 etiquetas con descripción y en uso; públicas = las que cuelgan de `/rest/public/**`) | Ninguna. El comentario de la clase documenta que las 58 operaciones de B y C aparecen sin anotar y que ellos deben agregar sus filas y ajustar los totales. |
| T10 | pendiente | 3 (`conventions.md`, `architecture.md`, `AGENTS.md`) | — | La guía refleja lo aprendido en T04: no declarar `content` en los errores (el personalizador los reemplaza) y que el `401` del login es el único con `ProblemDetail`. El ejemplo se copia por script del código real de `CurrencyRestController` para que sea idéntico. `architecture.md`: stack, fila de `config` y cadena `@Order(3)`; lo que sigue «diferido» es solo CORS. |
| T11 | pendiente | 4 (spec, plan, tareas e informe pasan a `Implementado`; `AGENTS.md`) y ajuste de redacción en 4 documentos | — | Ver §3 y §5. La verificación en la interfaz se hizo contra el servidor real con `curl` (descriptor, redirección, login y endpoint protegido con el token); no se hizo clic en el botón «Authorize» del navegador. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Pruebas totales / nuevas | 1273 / 254 (1019 al iniciar el feature) |
| Cobertura de `OpenApiConfig` (JaCoCo) | 37/38 líneas y 20/24 ramas (las ramas pendientes son defensas contra un descriptor vacío) |
| Arranque real (`./mvnw spring-boot:run`) | `GET /v3/api-docs` sin token: 200; `/swagger-ui.html` sin token: 302 hacia `/swagger-ui/index.html`, que responde 200; `swagger-config` con `persistAuthorization = true` |
| Descriptor real | 91 operaciones: 33 en los ocho grupos anotados (27 con `bearerAuth` y 6 públicas, todas con resumen) y 58 de B y C bajo grupos con nombre automático (`budget-rest-controller`, etc.), sin resumen ni seguridad; ninguna ruta `/mvc` ni de H2; esquema `bearerAuth` (http, bearer, JWT); título y versión de la API |
| Autorizarse y probar (con `curl`) | login → token de 305 caracteres; `GET /rest/accounts/balance` con el token: 200, sin token: 401; `POST /rest/currencies` con token de USER: 403 |
| Colección de Postman con Newman (app recién iniciada en `dev`) | 240 requests, 487 aserciones, 0 fallos (sin cambios: la documentación no altera ningún código ni cuerpo) |
| MVC sin regresiones | OK por `DocsSecurityRegressionTest` (login válido y erróneo, `/mvc/admin/**` sin sesión, rutas ajenas denegadas) y por las pruebas previas |

## 4. Trazabilidad final

| HU / CA / RN | Qué lo cubre | Prueba(s) |
|--------------|--------------|-----------|
| HU-01, CA-01, CA-02 | Dependencia, propiedades y `permitAll` en `@Order(3)` | `OpenApiDocsIntegrationTest.apiDocsIsPublic`, `swaggerUiIsPublic` |
| CA-03, RN-02 | `springdoc.packages-to-scan` y `paths-to-match`; ninguna ruta `/mvc` | `onlyRestPathsAreDocumented`, `documentedOperationsAreAllThoseOfTheAnnotatedControllers` |
| CA-04 | `@Tag` por controlador | `describesTheEightControllerGroups`, `everyOperationHasADescribedTag` (parametrizada) |
| CA-05 | El contexto arranca con springdoc 3.2.0 | las 1273 pruebas y el arranque real |
| HU-02, CA-06, RN-05 | Esquema `bearerAuth` en `OpenApiConfig` | `declaresBearerAuthScheme`, `OpenApiConfigTest.definesBearerAuthScheme` |
| CA-07 | `@SecurityRequirement` solo en los protegidos | `securityRequirementMatchesAccess` (parametrizada), `publicOperationsAreExactlyThoseUnderRestPublic` |
| CA-08, RN-06 | `persistAuthorization = true` | `authorizationIsPersisted` |
| CA-09 | Los permisos no cambian | `CurrencyRestControllerTest`, `AcademicProgramRestControllerTest` (403 de USER) y `curl` real |
| HU-03, CA-10 | `@Operation(summary)` | `everyOperationHasASummary` (parametrizada) |
| CA-11, CA-13 | Un `@ApiResponse` por código | `everyOperationDocumentsExactlyItsCodes`, `successResponsesDescribeTheirBody` |
| CA-12, RN-07 | Personalizador de `ProblemDetail` | `errorResponsesUseProblemDetail`, `OpenApiConfigTest` (7 pruebas) |
| HU-04, CA-14 a CA-16 | `@Order(1)` y `@Order(2)` sin cambios | `DocsSecurityRegressionTest` (6 pruebas) |
| CA-17 | Nada de la API cambia | `clean verify` y Newman (240 requests, 0 fallos) |
| HU-05, CA-18 a CA-20, RN-11 | Sección «Swagger» de `conventions.md` con ejemplo copiado del código | revisión del documento |
| RN-01 | springdoc 3.2.0 | arranque real |
| RN-03, RN-04 | Rutas y acceso público sin distinguir perfil | `swaggerUiIsPublic`, `apiDocsIsPublic` |
| RN-08, RN-09, RN-10 | Español, solo metadato, controladores de B y C fuera | revisión; `authenticatedPrincipalIsNotAParameter` |

## 5. Hallazgos y pendientes

- **Springdoc rellena los errores con el esquema del éxito.** Una `@ApiResponse` sin `content` recibe el esquema de retorno del método, también en `400/403/404/409`. El plan lo ignoraba; el personalizador de `OpenApiConfig` lo corrige y la guía de `conventions.md` dice que no se declare `content` en los errores.
- **Los controladores de B y C ya aparecen en la interfaz, pero sin documentar.** No están sin etiqueta: springdoc les asigna un grupo con el nombre del controlador (`budget-rest-controller`, `debt-rest-controller`, `plan-contribution-rest-controller`, etc.), sin resumen ni requisito de seguridad. Mientras no los anoten, no se podrán probar con token desde la interfaz (decisión C-02 de la spec). 58 operaciones pendientes en 9 controladores: `Transaction`, `RecurringTransaction`, `Budget`, `Report` (Daniel) y `Debt`, `DebtPayment`, `SavingsPlan`, `PlanParticipant`, `PlanContribution` (Juan José).
- **La tabla de códigos de la prueba sale de las specs y de Postman**; la prueba comprueba que la anotación coincide con ella, no que cada endpoint devuelva cada código. Eso lo siguen cubriendo las pruebas de controlador y la colección de Postman.
- **La documentación es pública en todos los perfiles** (decisión de la petición). Springdoc avisa en el arranque de que conviene desactivarla en producción: si más adelante se quiere ocultar en el Tomcat del laboratorio basta `springdoc.api-docs.enabled=false` y `springdoc.swagger-ui.enabled=false` en `application-prod.properties`.
- **No se probó el botón «Authorize» con el navegador**; sí el flujo equivalente con `curl` (login, token, endpoint protegido). Conviene una revisión visual rápida en `/finanzas-personales/swagger-ui.html` antes de la entrega.
- **La versión 3.2.0 de springdoc** se compiló contra Spring Boot 4.1.2 y el proyecto está en 4.1.1; arranca y pasa todas las pruebas, sin necesidad del respaldo 3.1.1.

## 6. Cambios en la memoria

- `conventions.md`: sección «Swagger» reescrita (ya no «diferido»): versión, alcance, reglas de anotación, `@ParameterObject`, ejemplo copiado de `CurrencyRestController`, y cómo extender la prueba de completitud. La frase de los códigos de estado ya no depende de `rest-docs`.
- `architecture.md`: stack con springdoc 3.2.0, fila de `config` con `OpenApiConfig` y su personalizador, y la cadena `@Order(3)` con los `permitAll` de la documentación (CORS sigue diferido).
- `AGENTS.md`: fila de `rest-docs` con el estado final.
