# Plan: Documentación Swagger de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-docs` |
| Spec | [`specs/rest-docs.md`](../specs/rest-docs.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-docs` |
| Estado | Implementado |
| Última actualización | 2026-11-09 |

## 1. Resumen y trazabilidad

Cuatro piezas, ninguna toca la lógica de negocio:

1. **Dependencia y propiedades:** `springdoc-openapi-starter-webmvc-ui` 3.2.0 en el `pom.xml` y las cuatro propiedades de `application.properties` que acotan lo que se publica (solo `com.icesi.controller.rest` y `/rest/**`).
2. **`OpenApiConfig`:** información de la API, esquema `bearerAuth` y un personalizador que añade el esquema `ProblemDetail` a las respuestas de error.
3. **Seguridad:** un `requestMatchers(...).permitAll()` más en la cadena `@Order(3)`; las cadenas `@Order(1)` y `@Order(2)` no se tocan.
4. **Anotaciones** en los ocho controladores de A (33 operaciones) y **guía** en `conventions.md` (más el ajuste de `architecture.md`).

No hay servicios, repositorios, DTOs ni mappers nuevos. Las pruebas son dos clases de integración sobre el descriptor y la seguridad.

| HU | Qué la cubre | Dónde |
|----|--------------|-------|
| HU-01 (ver sin token) | Dependencia + propiedades + `permitAll` en `@Order(3)` | §6 (config), §7 |
| HU-02 (autenticarme) | Esquema `bearerAuth` en `OpenApiConfig` + `@SecurityRequirement` en los controladores protegidos + `persistAuthorization` | §4, §5 |
| HU-03 (operaciones y respuestas) | `@Tag`, `@Operation`, `@ApiResponse` por operación + personalizador de `ProblemDetail` | §2, §4, §5 |
| HU-04 (seguridad y MVC igual) | Sin cambios en `@Order(1)`/`(2)`; prueba de regresión | §7, §8 |
| HU-05 (guía para B y C) | Sección «Swagger» de `conventions.md` con ejemplo y `@ParameterObject` | §9 |

## 2. Contrato de la documentación

Base: `/finanzas-personales`.

### Endpoints nuevos (de documentación, públicos)

| # | Verbo y ruta | Permiso | Éxito | Notas |
|---|--------------|---------|-------|-------|
| D1 | `GET /v3/api-docs` | público | 200 | Descriptor JSON; solo `/rest/**` |
| D2 | `GET /v3/api-docs/swagger-config` | público | 200 | Configuración de la interfaz (incluye `persistAuthorization`) |
| D3 | `GET /swagger-ui.html` | público | 302 → `/swagger-ui/index.html` | Interfaz |
| D4 | `GET /swagger-ui/**` | público | 200 | Recursos estáticos de la interfaz |

### Anotación por operación (33)

Todas llevan `@Operation(summary = ...)` en español y un `@ApiResponse` por código. «Protegido» = `@SecurityRequirement(name = "bearerAuth")` a nivel de clase. El `401` de un endpoint protegido no tiene cuerpo (lo responde el `AuthenticationEntryPoint`); el `401` del login sí (`ProblemDetail`, lo responde `RestExceptionHandler`). Los códigos salen de las specs de cada feature y de las aserciones de Postman. Un `{id}` numérico (`Long`) agrega `400` por id no numérico. El `500` (error no controlado) aplica a todas y no se repite por operación.

| # | Operación | Resumen propuesto | Protegido | Éxito | Errores |
|---|-----------|-------------------|-----------|-------|---------|
| 1 | `POST /rest/public/auth/login` | Iniciar sesión y obtener el token JWT | no | 200 `TokenResponse` | 400, 401 (con cuerpo) |
| 2 | `POST /rest/public/auth/register` | Registrar una cuenta nueva | no | 201 `ProfileResponse` | 400, 404, 409 |
| 3 | `GET /rest/public/currencies` | Listar las monedas | no | 200 | — |
| 4 | `GET /rest/public/currencies/{code}` | Consultar una moneda por su código | no | 200 | 404 |
| 5 | `GET /rest/public/academic-programs` | Listar los programas académicos | no | 200 | — |
| 6 | `GET /rest/public/academic-programs/{id}` | Consultar un programa académico por su id | no | 200 | 400, 404 |
| 7 | `GET /rest/me` | Ver mi perfil | sí | 200 | 401 |
| 8 | `PUT /rest/me` | Actualizar mi nombre y mi foto | sí | 200 | 400, 401 |
| 9 | `PUT /rest/me/settings` | Actualizar mis preferencias (programa y moneda) | sí | 200 | 400, 401, 404 |
| 10 | `PUT /rest/me/password` | Cambiar mi contraseña | sí | 204 | 400, 401 |
| 11 | `GET /rest/account-types` | Listar los tipos de cuenta | sí | 200 | 401, 403 |
| 12 | `GET /rest/account-types/{id}` | Consultar un tipo de cuenta | sí | 200 | 400, 401, 403, 404 |
| 13 | `POST /rest/account-types` | Crear un tipo de cuenta (ADMIN) | sí | 201 | 400, 401, 403, 409 |
| 14 | `PUT /rest/account-types/{id}` | Actualizar un tipo de cuenta (ADMIN) | sí | 200 | 400, 401, 403, 404, 409 |
| 15 | `DELETE /rest/account-types/{id}` | Eliminar un tipo de cuenta sin cuentas (ADMIN) | sí | 204 | 400, 401, 403, 404, 409 |
| 16 | `GET /rest/accounts` | Listar mis cuentas financieras (filtro `status`) | sí | 200 | 400, 401, 403 |
| 17 | `GET /rest/accounts/balance` | Consultar mi saldo consolidado (cuentas activas) | sí | 200 | 401, 403 |
| 18 | `GET /rest/accounts/{id}` | Consultar una cuenta mía | sí | 200 | 400, 401, 403, 404 |
| 19 | `POST /rest/accounts` | Crear una cuenta financiera | sí | 201 | 400, 401, 403, 404 |
| 20 | `PUT /rest/accounts/{id}` | Actualizar o archivar una cuenta | sí | 200 | 400, 401, 403, 404 |
| 21 | `DELETE /rest/accounts/{id}` | Eliminar una cuenta sin historial | sí | 204 | 400, 401, 403, 404, 409 |
| 22 | `GET /rest/accounts/{id}/balance` | Consultar el saldo de una cuenta | sí | 200 | 400, 401, 403, 404 |
| 23 | `GET /rest/categories` | Listar las categorías visibles (filtro `type`) | sí | 200 | 400, 401, 403 |
| 24 | `GET /rest/categories/{id}` | Consultar una categoría | sí | 200 | 400, 401, 403, 404 |
| 25 | `POST /rest/categories` | Crear una categoría propia o global (ADMIN) | sí | 201 | 400, 401, 403, 409 |
| 26 | `PUT /rest/categories/{id}` | Actualizar una categoría | sí | 200 | 400, 401, 403, 404, 409 |
| 27 | `DELETE /rest/categories/{id}` | Eliminar una categoría sin usos | sí | 204 | 400, 401, 403, 404, 409 |
| 28 | `POST /rest/currencies` | Crear una moneda (ADMIN) | sí | 201 | 400, 401, 403, 409 |
| 29 | `PUT /rest/currencies/{code}` | Actualizar nombre y símbolo de una moneda (ADMIN) | sí | 200 | 400, 401, 403, 404 |
| 30 | `DELETE /rest/currencies/{code}` | Eliminar una moneda sin uso y distinta de COP (ADMIN) | sí | 204 | 401, 403, 404, 409 |
| 31 | `POST /rest/academic-programs` | Crear un programa académico (ADMIN) | sí | 201 | 400, 401, 403, 409 |
| 32 | `PUT /rest/academic-programs/{id}` | Renombrar un programa académico (ADMIN) | sí | 200 | 400, 401, 403, 404, 409 |
| 33 | `DELETE /rest/academic-programs/{id}` | Eliminar un programa sin usuarios asignados (ADMIN) | sí | 204 | 400, 401, 403, 404, 409 |

`ProfileRestController` usa `isAuthenticated()` (sin permisos), por eso no lleva `403`. Los públicos no llevan `@SecurityRequirement`.

## 3. DTOs

Ninguno nuevo. La documentación de esquemas (campos, ejemplos, valores permitidos) queda fuera de alcance según la spec; springdoc genera los esquemas básicos desde los records existentes.

## 4. Configuración (`config`, `pom.xml`, `application.properties`)

**`pom.xml`** (con versión explícita; el BOM de Spring Boot no la gestiona):

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>3.2.0</version>
</dependency>
```

**`application.properties`** (las cuatro propiedades de la petición):

```properties
springdoc.packages-to-scan=com.icesi.controller.rest
springdoc.paths-to-match=/rest/**
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.swagger-ui.persistAuthorization=true
```

**`OpenApiConfig`** (`com.icesi.config`, `@Configuration`):

| Bean | Qué hace |
|------|----------|
| `OpenAPI openApi()` | `Info`: título «Finanzas Personales API», descripción en español (qué es, que usa JWT y cómo obtener el token en `POST /rest/public/auth/login`), versión `1.0.0`. `Components` con el esquema `bearerAuth`: tipo `HTTP`, esquema `bearer`, formato `JWT`. |
| `OpenApiCustomizer problemDetailCustomizer()` | Recorre todas las operaciones. Springdoc rellena toda `@ApiResponse` sin contenido con el esquema de retorno del método (también en los errores), así que el personalizador **reemplaza** el contenido de `400`, `403`, `404`, `409` y `500` por `application/problem+json` con el esquema `ProblemDetail`, y **quita** el contenido generado del `401` (lo responde el punto de entrada sin cuerpo), salvo el `401` que declara `application/problem+json` de forma explícita (el del login). *(Corregido en la implementación: el plan original suponía que solo había que completar las respuestas sin contenido.)* |

## 5. Anotaciones por controlador

Patrón (se aplica igual a los ocho; ver §9 para el ejemplo completo que va a `conventions.md`):

```java
@Tag(name = "Monedas", description = "Escritura del catálogo de monedas (solo ADMIN)")
@SecurityRequirement(name = "bearerAuth")      // solo en los protegidos
public class CurrencyRestController {

    @Operation(summary = "Crear una moneda (ADMIN)")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Moneda creada",
                     content = @Content(schema = @Schema(implementation = CurrencyResponse.class))),
        @ApiResponse(responseCode = "400", description = "Código o campos inválidos"),
        @ApiResponse(responseCode = "401", description = "Sin token o token inválido"),
        @ApiResponse(responseCode = "403", description = "No es ADMIN"),
        @ApiResponse(responseCode = "409", description = "Ya existe una moneda con ese código")
    })
    @PostMapping ...
```

| Controlador | `@Tag` (nombre) | `@SecurityRequirement` |
|-------------|-----------------|------------------------|
| `AuthRestController` | Autenticación | no |
| `PublicCatalogRestController` | Catálogos públicos | no |
| `ProfileRestController` | Perfil propio | sí |
| `AccountTypeRestController` | Tipos de cuenta | sí |
| `FinancialAccountRestController` | Cuentas financieras | sí |
| `CategoryRestController` | Categorías | sí |
| `CurrencyRestController` | Monedas | sí |
| `AcademicProgramRestController` | Programas académicos | sí |

Notas:

- Los parámetros `@AuthenticationPrincipal SecurityUser user` son internos y no deben aparecer en el descriptor; se comprueba en la prueba (§8) y, si springdoc los muestra, se marcan con `@Parameter(hidden = true)`.
- Las respuestas de éxito distintas de 200 declaran su `content` explícito para asegurar el esquema (el `201` y el `204` sin cuerpo).
- Los códigos de la tabla de §2 son la única fuente: la prueba de §8 los compara uno a uno.

## 6. Repositorios y servicios

Ninguno.

## 7. Seguridad y configuración

`WebSecurityConfig`, solo la cadena `@Order(3)`:

```java
.requestMatchers("/", "/error", "/css/**", "/js/**", "/images/**").permitAll()
.requestMatchers("/h2-console/**").permitAll()
.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()   // nuevo
.anyRequest().denyAll()
```

Las cadenas `@Order(1)` (`/rest/**`) y `@Order(2)` (`/mvc/**`) no cambian. Como `/v3/**` y `/swagger-ui/**` no cuelgan de `/rest` ni de `/mvc`, caen en la `@Order(3)` y el filtro JWT no se aplica a ellas. No hay cambios de CORS (sigue diferido). La documentación es pública sin distinguir perfil (RN-04 de la spec).

**Cambios propuestos en la memoria** (aplicar al implementar; requieren tu confirmación):

- `architecture.md`: quitar el «(diferido, `rest-docs`)» del stack, de la fila de `config` (`OpenApiConfig`) y de la tabla de cadenas (`@Order(3)`); mencionar el personalizador de `ProblemDetail`.
- `conventions.md`: la sección «Swagger» (ver §9). Es parte de la spec (RN-11).

## 8. Estrategia de pruebas

**`OpenApiDocsIntegrationTest`** (`src/test/java/com/icesi/config/`, `@SpringBootTest` + `@AutoConfigureMockMvc`, sin `@MockitoBean`, JSON con JsonPath)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `GET /v3/api-docs` sin token | CA-01 | 200 y JSON con `openapi` y `paths` |
| `GET /swagger-ui.html` sin token | CA-02 | 302 hacia `/swagger-ui/index.html`, y este responde 200 |
| Rutas del descriptor | CA-03, RN-02 | todas empiezan con `/rest/`; ninguna con `/mvc` ni `/h2-console`; contiene las 33 operaciones (verbo + ruta) de §2 |
| Etiquetas | CA-04 | están las ocho etiquetas, cada una con descripción no vacía |
| Esquema de seguridad | CA-06 | `components.securitySchemes.bearerAuth` con `type=http`, `scheme=bearer`, `bearerFormat=JWT` |
| Requisito de seguridad | CA-07 | las 27 operaciones protegidas declaran `bearerAuth`; las 6 públicas (login, registro y los 4 catálogos) no declaran `security` |
| Resumen | CA-10 | las 33 operaciones tienen `summary` no vacío |
| Códigos por operación | CA-11, CA-13 | el conjunto de códigos de cada operación es **exactamente** el de la tabla de §2 |
| Cuerpo de los errores | CA-12 | `400/403/404/409` con contenido `application/problem+json` y esquema `ProblemDetail`; el `401` sin contenido (salvo el del login, que lo tiene) |
| Parámetros internos | §5 | ningún parámetro se llama `user` ni expone `SecurityUser` |
| `persistAuthorization` | CA-08 | `GET /v3/api-docs/swagger-config` trae `persistAuthorization = true` |
| Arranque con la dependencia | CA-05 | el contexto levanta (la propia clase lo prueba) |

**`DocsSecurityRegressionTest`** (`src/test/java/com/icesi/security/`, `@SpringBootTest` + `@AutoConfigureMockMvc`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Login del MVC con credenciales válidas (`laura.perez@icesi.edu.co`, con CSRF) | CA-14 | redirige a `/mvc` |
| `GET /rest/accounts` sin token | CA-15 | 401 sin cuerpo |
| `GET /mvc/admin/users` sin sesión | CA-15 | redirige al login del MVC |
| `GET /ruta-inexistente-fuera-de-rest` sin sesión | CA-16 | denegada (no queda abierta por la regla nueva) |
| `POST /rest/currencies` con token de USER | CA-09 | 403 (ya cubierto por `CurrencyRestControllerTest`; se enlaza, no se repite) |

**Resto de la suite y Postman (CA-17):** `./mvnw clean verify` en verde y la colección de Postman completa con Newman, sin cambios ni fallos. Esta es la comprobación de que la documentación no alteró ningún comportamiento.

**Verificación en arranque real (no automatizable aquí):** `./mvnw spring-boot:run`, abrir `/finanzas-personales/swagger-ui.html`, autorizarse con un token de `POST /rest/public/auth/login` y probar un endpoint protegido de A.

## 9. Datos falsos

Ninguno: no hay `INSERT` en `data.sql` ni fixtures nuevos. Las pruebas usan el usuario semilla `laura.perez@icesi.edu.co` (`password123`).

**Guía para `conventions.md` §Swagger** (reemplaza el bloque «diferido»):

- Cada controlador REST: `@Tag(name, description)` en español; `@SecurityRequirement(name = "bearerAuth")` solo si es protegido (no en `/rest/public/**`).
- Cada método: `@Operation(summary = "...")` y un `@ApiResponse` por **cada** código posible (éxito y errores, según la matriz de autorización y la tabla de errores). No declarar `content` en los errores `400`, `403`, `404`, `409` y `500`: el personalizador los reemplaza por `ProblemDetail` (aunque lo declaren). El `401` de un endpoint protegido no lleva cuerpo; el del login declara `application/problem+json` de forma explícita.
- Las respuestas de éxito distintas de 200 declaran su `content` con el esquema del response.
- Parámetros de paginación: anotar el `Pageable` con `@ParameterObject` (lo necesita `review-transactions-budgets`, RF15) para que springdoc muestre `page`, `size` y `sort` en vez de un objeto.
- Si un parámetro interno (`@AuthenticationPrincipal`) aparece en el descriptor, marcarlo con `@Parameter(hidden = true)`.
- UI: `/finanzas-personales/swagger-ui.html`. JSON: `/finanzas-personales/v3/api-docs`.
- Ejemplo: el fragmento de `CurrencyRestController.create` de §5 (se copia tal cual desde el código real, CA-20).

## 10. Postman

Sin cambios. La colección de Postman no se modifica (RN-09 y fuera de alcance); se corre completa con Newman para comprobar que no hay regresiones (240 requests al inicio del feature).

## 11. Riesgos y decisiones

- **Compatibilidad de springdoc 3.2.0 con Spring Boot 4.1.1:** el artefacto existe en Maven Central, pero su POM padre está construido contra Boot 4.1.2 (el 3.1.1, contra 4.1.0). Ambos son 4.1.x, así que se espera que funcione, pero es lo primero que se verifica al implementar (T de dependencia): si no arranca, se prueba 3.1.1, como pide la petición. Descartado: forzar la versión de Boot a 4.1.2 (cambiaría todo el proyecto por la documentación).
- **Personalizador de `ProblemDetail` en vez de repetir el `content` en cada `@ApiResponse`.** La petición dice «con el schema `ProblemDetail` para los errores». Repetir un `@Content(mediaType, schema)` en unas 100 respuestas de error sería muy verboso y fácil de desalinear; el personalizador produce el mismo resultado en el descriptor, y B y C se lo ahorran. Descartado: anotar explícitamente cada error. **Confirmar al aprobar el plan**, porque se separa de la redacción literal.
- **`401` sin contenido, salvo el login:** los endpoints protegidos responden `401` sin cuerpo (`HttpStatusEntryPoint`), pero el login lo responde `RestExceptionHandler` con `ProblemDetail`. Se documenta cada uno como es.
- **El `500` no se repite por operación:** se documenta una vez en la guía y el personalizador lo cubre si una operación lo declara; no se añade a las 33.
- **`id` no numérico (`400`):** se incluye en todas las operaciones con `{id}` de tipo `Long`, porque la API devuelve `400` por `MethodArgumentTypeMismatchException`. Descartado: omitirlo, porque la prueba exige que la lista de códigos sea exacta (CA-13).
- **Estado intermedio aceptado (C-02 de la spec):** los controladores de B y C aparecen bajo grupos con el nombre automático de springdoc (por ejemplo `budget-rest-controller`), sin resumen ni requisito de seguridad, hasta que anoten; la interfaz no envía el token en sus endpoints protegidos. Se avisa a B y C al cerrar el feature.
- **Código existente vs memoria:** `conventions.md` y `architecture.md` dicen «diferido»; se actualizan al implementar (§7).
- **`@AuthenticationPrincipal` en el descriptor:** springdoc normalmente lo ignora; si no, se oculta con `@Parameter(hidden = true)`. La prueba lo detecta.
