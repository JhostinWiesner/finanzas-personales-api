# Tasks: Base técnica de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-foundation` |
| Plan | [`plan/rest-foundation.md`](../plan/rest-foundation.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-foundation` |
| Estado | Implementado |
| Bloqueos externos | Ninguno. Despliegue conjunto con `auth-jwt` (C-04). |

## Progreso

- [x] T01 — `RestExceptionHandler`
- [x] T02 — Limitar `GlobalExceptionHandler` al MVC
- [x] T03 — Cadena de seguridad `@Order(1)` para `/rest/**` [P con T01 y T02]
- [x] T04 — Verificación final
- [x] T05 — Renombrar `GlobalExceptionHandler` a `MvcExceptionHandler` (agregada durante la implementación, a pedido del responsable)

Orden: T01 → T02 (requiere T01); T03 es independiente. No se tocan `controller/mvc`, `templates/` ni las cadenas `@Order(2)` y `@Order(3)`. Pruebas con `@DisplayName` en español citando CA/RN.

---

## T01 — `RestExceptionHandler`

**Cubre:** RN-03, RN-04, RN-05, RN-06, CA-05 a CA-12 (a nivel de handler)
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/exception/RestExceptionHandler.java`
- `[nuevo]` `src/test/java/com/icesi/exception/RestExceptionHandlerTest.java`

**Cambios**

- `@RestControllerAdvice(basePackages = "com.icesi.controller.rest") @Slf4j`, sin extender `ResponseEntityExceptionHandler`.
- Un `@ExceptionHandler` por cada fila de la tabla del plan §2.2, devolviendo `ProblemDetail` con el estado y el `detail` en español indicados. `MethodArgumentNotValidException` agrega la propiedad `errors` (`LinkedHashMap` `campo → primer mensaje`). `Exception` registra con `log.error` y responde 500 genérico.
- Un método privado `problem(HttpStatus, String detail)` para no repetir código.
- `RestExceptionHandlerTest`: un caso por fila del plan §8 (`RestExceptionHandlerTest`).

**Validación**

- `./mvnw clean test` en verde.
- `RestExceptionHandlerTest` pasa completo.

**Commit:** `feat(rest-foundation): add REST exception handler (rest-foundation T01)`

---

## T02 — Limitar `GlobalExceptionHandler` al MVC

**Cubre:** RN-06, CA-14, CA-15
**Depende de:** T01 (para que las excepciones de la API ya tengan quién las atienda)

**Archivos**

- `[modificar]` `src/main/java/com/icesi/exception/GlobalExceptionHandler.java`

**Cambios**

- Cambiar la anotación a `@ControllerAdvice(basePackages = "com.icesi.controller.mvc")`. Nada más del archivo cambia.

**Validación**

- `./mvnw clean test` en verde.

**Commit:** `refactor(rest-foundation): scope GlobalExceptionHandler to MVC controllers (rest-foundation T02)`

---

## T03 — Cadena de seguridad `@Order(1)` para `/rest/**` [P con T01 y T02]

**Cubre:** RN-01, RN-02, RN-03, CA-01 a CA-04, CA-25, CA-20, CA-21
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[nuevo]` `src/test/java/com/icesi/security/RestSecurityIntegrationTest.java`

**Cambios**

- Agregar el bean `securityRestFilterChain` exactamente como en el plan §2.1 (`securityMatcher("/rest/**")`, CSRF deshabilitado, `STATELESS`, `/rest/public/**` con `permitAll`, resto `authenticated()`, `HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)`).
- No modificar `securityMVCFilterChain` ni `fallbackFilterChain`.
- `RestSecurityIntegrationTest` con los casos del plan §8 (`RestSecurityIntegrationTest`).

**Validación**

- `./mvnw clean test` en verde.
- `RestSecurityIntegrationTest` pasa.

**Commit:** `feat(rest-foundation): add stateless security chain for /rest/** (rest-foundation T03)`

---

## T04 — Verificación final

**Cubre:** todo el feature (CA-20 a CA-22 incluidos)
**Depende de:** T01 a T03

**Validación**

- [x] `./mvnw clean verify` en verde: las 145 pruebas previas más las nuevas.
- [x] Arranque real con perfil `dev`: `GET /finanzas-personales/rest/x` sin token devuelve 401 (curl); el login del MVC, el logout y `/mvc/admin/**` siguen funcionando (CA-20); `/`, los estáticos y `/h2-console` responden igual (CA-21).
- [x] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan); CA-05, CA-06, CA-14 y CA-15 de extremo a extremo siguen diferidos (C-05).
- [x] Memoria: en `architecture.md` quitar la marca **(objetivo)** de `RestExceptionHandler` y del límite de `GlobalExceptionHandler`; la cadena `@Order(1)` pasa a "parcial (falta el filtro JWT)".
- [x] Estados actualizados: spec, plan y este documento → `Implementado`; informe en `tasks/rest-foundation-report.md`.

**Commit:** `chore(rest-foundation): verify feature (rest-foundation T04)` (solo si hubo cambios)

---

## T05 — Renombrar `GlobalExceptionHandler` a `MvcExceptionHandler`

> Agregada en la implementación a pedido del responsable: el nombre «Global» ya no es cierto desde T02 y deja simétrico el par `MvcExceptionHandler` / `RestExceptionHandler`.

**Cubre:** RN-06 (claridad del aislamiento)
**Depende de:** T02

**Archivos**

- `[renombrar]` `src/main/java/com/icesi/exception/GlobalExceptionHandler.java` → `MvcExceptionHandler.java`
- `[modificar]` `README.md`, `.claude/memory/architecture.md`, spec y plan (solo el nombre)

**Cambios**

- Solo el nombre de la clase y sus referencias; el comportamiento no cambia. Las referencias a `GlobalExceptionHandler` en T02 y en el análisis del informe son históricas y se dejan.

**Validación**

- `./mvnw clean verify` en verde; ninguna referencia viva a `GlobalExceptionHandler`.

**Commit:** `refactor(rest-foundation): rename GlobalExceptionHandler to MvcExceptionHandler (rest-foundation T05)`
