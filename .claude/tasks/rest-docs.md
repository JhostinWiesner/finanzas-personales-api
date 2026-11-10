# Tasks: Documentación Swagger de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-docs` |
| Plan | [`plan/rest-docs.md`](../plan/rest-docs.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-docs` |
| Estado | Implementado |
| Bloqueos externos | Ninguno. La rama sale de `feature/rest-review-accounts`, así que `CurrencyRestController`, `AcademicProgramRestController` y el consolidado ya existen; el PR a `develop` debe ir después del de `review-accounts` (o incluirlo). |

Alcance acordado: la base y los 8 controladores de A (33 operaciones: 27 protegidas y 6 públicas). Los otros 9 controladores los anotan Daniel y Juan José en sus features `review-*`. No hay cambios de servicios, repositorios, DTOs, mappers, `data.sql` ni Postman.

## Progreso

- [x] T01 — Dependencia springdoc y propiedades; el contexto arranca
- [x] T02 — Acceso público a la documentación y pruebas base (`@Order(3)`)
- [x] T03 — `OpenApiConfig`: información, `bearerAuth` y `ProblemDetail`
- [x] T04 — Anotar `AuthRestController` y `PublicCatalogRestController` (6 operaciones, públicas)
- [x] T05 — Anotar `ProfileRestController` (4 operaciones)
- [x] T06 — Anotar `AccountTypeRestController` y `CategoryRestController` (10 operaciones)
- [x] T07 — Anotar `FinancialAccountRestController` (7 operaciones)
- [x] T08 — Anotar `CurrencyRestController` y `AcademicProgramRestController` (6 operaciones)
- [x] T09 — Pruebas de completitud (33 operaciones, 8 etiquetas)
- [x] T10 — Guía en `conventions.md` y ajuste de `architecture.md`
- [x] T11 — Verificación final

Orden y paralelismo: T01 → T02 → T03 → {T04 … T08} → T09 → T10 → T11. Ninguna se marca `[P]`: T04–T08 son independientes entre sí en el código, pero todas agregan filas a la misma tabla de operaciones esperadas de `OpenApiDocsIntegrationTest` (creada en T02), así que hacerlas en paralelo produciría conflictos en ese archivo. T05 va primero entre las protegidas porque es la primera que usa `@AuthenticationPrincipal` y comprueba que no aparezca como parámetro. T10 (documentos) depende de haber aplicado el patrón en código real (T04–T08), porque la guía copia un ejemplo del código real (CA-20).

Pruebas incrementales: `OpenApiDocsIntegrationTest` (T02) tiene una tabla `EXPECTED` de operaciones (verbo y ruta, si es protegida y el conjunto exacto de códigos). Las pruebas parametrizadas recorren la tabla: resumen no vacío, conjunto exacto de códigos, requisito de seguridad según corresponda, `ProblemDetail` en los errores con cuerpo y `401` sin contenido (salvo el del login). Cada tarea T04–T08 agrega las filas de su controlador; T09 comprueba que quedaron las 33.

---

## T01 — Dependencia springdoc y propiedades; el contexto arranca

**Cubre:** §4 del plan (pom y propiedades); RN-01, RN-02, RN-03, RN-06; CA-05
**Depende de:** —

**Archivos**

- `[modificar]` `pom.xml`
- `[modificar]` `src/main/resources/application.properties`

**Cambios**

- Agregar `org.springdoc:springdoc-openapi-starter-webmvc-ui` versión `3.2.0` (con la versión explícita: el BOM de Spring Boot no la gestiona).
- Agregar a `application.properties`: `springdoc.packages-to-scan=com.icesi.controller.rest`, `springdoc.paths-to-match=/rest/**`, `springdoc.swagger-ui.path=/swagger-ui.html` y `springdoc.swagger-ui.persistAuthorization=true`.
- Si el contexto no arranca con 3.2.0 (el POM de springdoc 3.2.0 se compiló contra Spring Boot 4.1.2 y el proyecto está en 4.1.1), cambiar a `3.1.1` y dejar el motivo en el informe. No cambiar la versión de Spring Boot.

**Validación**

- `./mvnw clean test` en verde (todas las pruebas de `@SpringBootTest` levantan el contexto con springdoc en el classpath).
- Arranque real: `./mvnw spring-boot:run` levanta sin errores en el log.
- Todo el MVC y la API existente se comportan igual (las pruebas previas lo comprueban).

**Commit:** `feat(rest-docs): add springdoc dependency and scan properties (rest-docs T01)`

---

## T02 — Acceso público a la documentación y pruebas base (`@Order(3)`)

**Cubre:** §2 (D1–D4) y §7 del plan; HU-01, HU-04; CA-01, CA-02, CA-03 (parte), CA-08, CA-14, CA-15, CA-16; RN-03, RN-04
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[nuevo]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`
- `[nuevo]` `src/test/java/com/icesi/security/DocsSecurityRegressionTest.java`

**Cambios**

- En la cadena `@Order(3)` agregar `.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()` antes de `anyRequest().denyAll()`. No tocar las cadenas `@Order(1)` ni `@Order(2)`.
- `OpenApiDocsIntegrationTest` (`@SpringBootTest` + `@AutoConfigureMockMvc`, sin `@MockitoBean`, JSON con JsonPath): crear la clase con la tabla `EXPECTED` vacía y los casos que no dependen de ella:
  - `GET /v3/api-docs` sin token → 200 con `openapi` y `paths` (CA-01).
  - `GET /swagger-ui.html` sin token → 302 hacia `/swagger-ui/index.html`, y este responde 200 (CA-02).
  - Todas las rutas del descriptor empiezan con `/rest/`; ninguna con `/mvc` ni `/h2-console` (CA-03, RN-02).
  - `GET /v3/api-docs/swagger-config` trae `persistAuthorization = true` (CA-08).
- `DocsSecurityRegressionTest` (`@SpringBootTest` + `@AutoConfigureMockMvc`): login del MVC con `laura.perez@icesi.edu.co` y CSRF redirige a `/mvc` (CA-14); `GET /rest/accounts` sin token → 401 sin cuerpo y `GET /mvc/admin/users` sin sesión redirige al login (CA-15); una ruta fuera de `/rest`, `/mvc` y la documentación sigue denegada (CA-16).

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas nuevas de ambas clases pasan.
- Las pruebas previas de seguridad (`RestSecurityIntegrationTest`, `AuthRestControllerIntegrationTest`) siguen en verde.

**Commit:** `feat(rest-docs): make api docs and swagger ui public in the fallback chain (rest-docs T02)`

---

## T03 — `OpenApiConfig`: información, `bearerAuth` y `ProblemDetail`

**Cubre:** §4 del plan (OpenApiConfig); HU-02, HU-03; CA-06, CA-12 (mecanismo); RN-05, RN-07
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/config/OpenApiConfig.java`
- `[nuevo]` `src/test/java/com/icesi/config/OpenApiConfigTest.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `OpenApiConfig` (`@Configuration`):
  - Bean `OpenAPI`: título «Finanzas Personales API», descripción en español (qué es, que usa JWT y que el token se obtiene en `POST /rest/public/auth/login`) y versión `1.0.0`; `Components` con el esquema `bearerAuth` (tipo `HTTP`, esquema `bearer`, formato `JWT`).
  - Bean `OpenApiCustomizer`: a cada respuesta `400`, `403`, `404`, `409` y `500` de cualquier operación que no declare contenido, asignarle `application/problem+json` con el esquema `ProblemDetail`. No tocar el `401`.
- `OpenApiConfigTest` (sin Spring, objetos de swagger-core): con una operación que tenga respuestas `200`, `400`, `401`, `403`, `404`, `409` y `500`, el personalizador agrega `ProblemDetail` a `400/403/404/409/500`, no toca el `200` ni el `401`, y respeta el contenido ya declarado (por ejemplo el del login).
- En `OpenApiDocsIntegrationTest`: `components.securitySchemes.bearerAuth` con `type=http`, `scheme=bearer`, `bearerFormat=JWT` y `info` con título, descripción y versión (CA-06).

**Validación**

- `./mvnw clean test` en verde.
- `OpenApiConfigTest` y la prueba del esquema `bearerAuth` pasan.

**Commit:** `feat(rest-docs): add OpenAPI info, bearerAuth scheme and ProblemDetail customizer (rest-docs T03)`

---

## T04 — Anotar `AuthRestController` y `PublicCatalogRestController` (6 operaciones, públicas)

**Cubre:** operaciones 1–6 de §2 del plan; HU-01, HU-03; CA-04 (2 de 8 etiquetas), CA-07 (públicas), CA-10, CA-11, CA-12, CA-13
**Depende de:** T03

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/AuthRestController.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/PublicCatalogRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `@Tag` por controlador («Autenticación» y «Catálogos públicos»), sin `@SecurityRequirement` (son `/rest/public/**`).
- `@Operation(summary)` y `@ApiResponse` por cada código según la tabla del plan:
  - `login`: 200 (`TokenResponse`), 400, 401 con `content` explícito `ProblemDetail`.
  - `register`: 201 (`ProfileResponse`), 400, 404, 409.
  - Catálogos: lista de monedas 200; por código 200, 404; lista de programas 200; por id 200, 400, 404.
- Las respuestas de éxito distintas de 200 declaran su `content` con el esquema del response.
- `OpenApiDocsIntegrationTest`: agregar las 6 filas a `EXPECTED` (verbo y ruta, sin seguridad, conjunto exacto de códigos) y activar las pruebas parametrizadas que ya recorren la tabla; comprobar además que las dos etiquetas tienen descripción no vacía y que el `401` del login tiene contenido `application/problem+json`.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas parametrizadas pasan para las 6 operaciones; las pruebas de `AuthRestControllerRegisterTest`, `AuthRestControllerIntegrationTest` y `PublicCatalogRestControllerTest` siguen en verde.

**Commit:** `feat(rest-docs): document auth and public catalog endpoints (rest-docs T04)`

---

## T05 — Anotar `ProfileRestController` (4 operaciones)

**Cubre:** operaciones 7–10 de §2 del plan; HU-02, HU-03; CA-04, CA-05 (protegidas), CA-07, CA-10, CA-11, CA-13; §5 (parámetros internos)
**Depende de:** T04

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/ProfileRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `@Tag` «Perfil propio» y `@SecurityRequirement(name = "bearerAuth")` a nivel de clase.
- `@Operation(summary)` y `@ApiResponse` por código: `GET /rest/me` 200, 401; `PUT /rest/me` 200, 400, 401; `PUT /rest/me/settings` 200, 400, 401, 404; `PUT /rest/me/password` 204, 400, 401. Sin `403` (usa `isAuthenticated()`).
- Si `@AuthenticationPrincipal SecurityUser user` aparece como parámetro en el descriptor, marcarlo con `@Parameter(hidden = true)`.
- `OpenApiDocsIntegrationTest`: agregar las 4 filas (protegidas) y la prueba «ningún parámetro se llama `user` ni expone `SecurityUser`».

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas parametrizadas pasan para las 4 operaciones; `ProfileRestControllerTest` sigue en verde.

**Commit:** `feat(rest-docs): document profile endpoints and hide the authenticated principal (rest-docs T05)`

---

## T06 — Anotar `AccountTypeRestController` y `CategoryRestController` (10 operaciones)

**Cubre:** operaciones 11–15 y 23–27 de §2 del plan; HU-02, HU-03; CA-04, CA-07, CA-10, CA-11, CA-13
**Depende de:** T05

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/AccountTypeRestController.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/CategoryRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `@Tag` («Tipos de cuenta» y «Categorías») y `@SecurityRequirement(name = "bearerAuth")` a nivel de clase.
- `@Operation(summary)` y `@ApiResponse` por código según el plan: tipos de cuenta (lista 200/401/403; por id 200/400/401/403/404; crear 201/400/401/403/409; actualizar 200/400/401/403/404/409; eliminar 204/400/401/403/404/409) y categorías (lista 200/400/401/403; por id 200/400/401/403/404; crear 201/400/401/403/409; actualizar 200/400/401/403/404/409; eliminar 204/400/401/403/404/409).
- Resumen que aclare lo que exige ADMIN (crear/actualizar/eliminar tipos y categorías globales).
- `OpenApiDocsIntegrationTest`: agregar las 10 filas a `EXPECTED`.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas parametrizadas pasan para las 10 operaciones; `AccountTypeRestControllerTest` y `CategoryRestControllerTest` siguen en verde.

**Commit:** `feat(rest-docs): document account type and category endpoints (rest-docs T06)`

---

## T07 — Anotar `FinancialAccountRestController` (7 operaciones)

**Cubre:** operaciones 16–22 de §2 del plan; HU-02, HU-03; CA-04, CA-07, CA-10, CA-11, CA-13
**Depende de:** T06

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/FinancialAccountRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `@Tag` «Cuentas financieras» y `@SecurityRequirement(name = "bearerAuth")`.
- `@Operation(summary)` y `@ApiResponse` por código: lista 200/400/401/403 (filtro `status`); consolidado 200/401/403; por id 200/400/401/403/404; crear 201/400/401/403/404; actualizar 200/400/401/403/404; eliminar 204/400/401/403/404/409; saldo de una cuenta 200/400/401/403/404.
- Los resúmenes del consolidado y del saldo dejan claro que el consolidado suma solo las cuentas activas.
- `OpenApiDocsIntegrationTest`: agregar las 7 filas a `EXPECTED`.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas parametrizadas pasan para las 7 operaciones; `FinancialAccountRestControllerTest` sigue en verde.

**Commit:** `feat(rest-docs): document financial account endpoints (rest-docs T07)`

---

## T08 — Anotar `CurrencyRestController` y `AcademicProgramRestController` (6 operaciones)

**Cubre:** operaciones 28–33 de §2 del plan; HU-02, HU-03; CA-04, CA-07, CA-09 (enlace), CA-10, CA-11, CA-13
**Depende de:** T07

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/CurrencyRestController.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/AcademicProgramRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `@Tag` («Monedas» y «Programas académicos») y `@SecurityRequirement(name = "bearerAuth")`.
- `@Operation(summary)` y `@ApiResponse` por código: monedas (crear 201/400/401/403/409; actualizar 200/400/401/403/404; eliminar 204/401/403/404/409, sin `400` porque `{code}` es texto) y programas (crear 201/400/401/403/409; actualizar 200/400/401/403/404/409; eliminar 204/400/401/403/404/409). Los resúmenes indican que son solo ADMIN y la regla de eliminación (COP, en uso, asignado).
- `OpenApiDocsIntegrationTest`: agregar las 6 filas a `EXPECTED`.
- El `403` para un USER (CA-09) ya lo prueban `CurrencyRestControllerTest` y `AcademicProgramRestControllerTest`; no se repite.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas parametrizadas pasan para las 6 operaciones; `CurrencyRestControllerTest` y `AcademicProgramRestControllerTest` siguen en verde.

**Commit:** `feat(rest-docs): document currency and academic program admin endpoints (rest-docs T08)`

---

## T09 — Pruebas de completitud (33 operaciones, 8 etiquetas)

**Cubre:** CA-03, CA-04, CA-07, CA-10, CA-11, CA-13 (totales); §8 del plan
**Depende de:** T08

**Archivos**

- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- Agregar las comprobaciones que solo tienen sentido con todo anotado:
  - La tabla `EXPECTED` tiene 33 filas (27 protegidas y 6 públicas) y el descriptor contiene esas 33 operaciones de los ocho controladores.
  - Están las ocho etiquetas, cada una con descripción en español no vacía.
  - Las 27 operaciones protegidas declaran `bearerAuth` y las 6 públicas no declaran `security`.
- Agregar una comprobación de rutas: toda ruta `/rest/public/**` del descriptor es pública y ninguna otra lo es.
- Documentar en un comentario de la clase que las operaciones de B y C (58) aparecen bajo grupos con el nombre automático de springdoc (por ejemplo `budget-rest-controller`), sin resumen, hasta que anoten sus controladores, y que las comprobaciones de totales se ajustan a medida que ellos agreguen sus filas.

**Validación**

- `./mvnw clean test` en verde.
- Las comprobaciones de totales pasan: 33 operaciones, 8 etiquetas, 27 protegidas, 6 públicas.

**Commit:** `test(rest-docs): add completeness checks for the documented operations (rest-docs T09)`

---

## T10 — Guía en `conventions.md` y ajuste de `architecture.md`

**Cubre:** HU-05; CA-18, CA-19, CA-20; RN-11; §7 y §9 del plan
**Depende de:** T08

**Archivos**

- `[modificar]` `.claude/memory/conventions.md`
- `[modificar]` `.claude/memory/architecture.md`
- `[modificar]` `AGENTS.md`

**Cambios**

- `conventions.md` §Swagger: quitar el aviso «diferido», conservar las reglas de anotación y agregar las del plan §9: `@Tag`, `@SecurityRequirement` solo en protegidos, `@Operation(summary)`, un `@ApiResponse` por código, no repetir `content` en los errores (el personalizador agrega `ProblemDetail`), `content` explícito en los éxitos distintos de 200, `@ParameterObject` en `Pageable` (RF15), `@Parameter(hidden = true)` para parámetros internos y las URL de la interfaz. Incluir como ejemplo un fragmento copiado del código real de `CurrencyRestController.create` (CA-20).
- `architecture.md`: quitar «(diferido, `rest-docs`)» del stack, de la fila de `config` (con `OpenApiConfig` y el personalizador de `ProblemDetail`) y de la tabla de cadenas (`@Order(3)` con los `permitAll` de la documentación). Estos cambios están en el plan aprobado (§7).
- `AGENTS.md`: fila de `rest-docs` al día y aviso para B y C de que deben anotar sus controladores (sus filas del backlog ya lo incluyen).

**Validación**

- La sección «Swagger» ya no contiene «diferido» y menciona `@ParameterObject`.
- El ejemplo de `conventions.md` es idéntico al código de `CurrencyRestController.create`.
- `./mvnw clean test` en verde (sin cambios de código).

**Commit:** `docs(rest-docs): update swagger conventions and architecture memory (rest-docs T10)`

---

## T11 — Verificación final

**Cubre:** todo el feature

**Validación**

- [x] `./mvnw clean verify` en verde.
- [x] Arranque real (`./mvnw spring-boot:run`): `GET /finanzas-personales/v3/api-docs` responde 200 sin token, con 33 operaciones de A anotadas, y `/finanzas-personales/swagger-ui.html` carga.
- [x] Autorizarse con el token de `POST /rest/public/auth/login` y probar un endpoint protegido de A (hecho con `curl` contra el servidor real; falta una revisión visual en el navegador).
- [x] Colección de Postman completa con Newman sobre una base recién iniciada, sin cambios y sin fallos (CA-17).
- [x] El login y las pantallas del MVC siguen funcionando.
- [x] Toda HU, RN y CA de la spec está cubierta (tabla de trazabilidad del informe).
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día.
- [x] Informe `.claude/tasks/rest-docs-report.md` (reutilización, bitácora, resultados, trazabilidad, hallazgos).
- [x] Aviso a Daniel y Juan José: anotar sus controladores con la guía de `conventions.md` (sus filas del backlog ya lo incluyen).

**Commit:** `chore(rest-docs): verify feature and update memory (rest-docs T11)` (solo si hubo cambios)
