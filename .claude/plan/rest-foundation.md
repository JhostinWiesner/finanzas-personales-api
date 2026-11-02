# Plan: Base técnica de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-foundation` |
| Spec | [`specs/rest-foundation.md`](../specs/rest-foundation.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-foundation` |
| Estado | Aprobado |
| Última actualización | 2026-11-01 |

## 1. Resumen y trazabilidad

Feature transversal mínimo, igual en forma al proyecto de ejemplo del curso: (a) cadena `@Order(1)` para `/rest/**`, (b) `RestExceptionHandler` y (c) aislamiento de `GlobalExceptionHandler` al MVC. No hay endpoints de negocio, servicios, repositorios, DTOs ni mappers.

> Versión simplificada tras C-08 (ronda 3 de la spec). Se eliminaron `ProblemDetailWriter`, `ProblemDetails`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `RestFrameworkExceptionResolver`, `RestWebConfig` y la paginación `VIA_DTO`.

| HU | Componentes | Verificación en este feature |
|----|-------------|------------------------------|
| HU-01 | `WebSecurityConfig.securityRestFilterChain` + `HttpStatusEntryPoint` | CA-01 a CA-04 y CA-25 por integración |
| HU-02 | `RestExceptionHandler#handleAccessDenied` | CA-05 y CA-06 por prueba unitaria del handler; extremo a extremo diferido (C-05) |
| HU-03 | `RestExceptionHandler` | CA-07 a CA-12 por pruebas unitarias del handler |
| HU-04 | `GlobalExceptionHandler` con `basePackages`; `RestExceptionHandler` con `basePackages` | revisión del cambio; extremo a extremo diferido (C-05) |
| HU-07 | Sin cambios en `@Order(2)`/`@Order(3)` | CA-20, CA-21 manual en T04; CA-22 con `./mvnw clean test` |

## 2. Contrato de la API

No hay endpoints nuevos. El contrato que este feature fija para todos los demás es el de **seguridad** y **errores**.

### 2.1 Cadena de seguridad `/rest/**` (`@Order(1)`)

```java
@Bean
@Order(1)
public SecurityFilterChain securityRestFilterChain(HttpSecurity http) throws Exception {
    return http
            .securityMatcher("/rest/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/rest/public/**").permitAll()
                    .anyRequest().authenticated())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .build();
}
```

Sin `formLogin`, `httpBasic` ni `logout`. `auth-jwt` agregará `.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)`.

### 2.2 Formato de error de los controladores REST

`ProblemDetail` (`application/problem+json`): `type` (`about:blank`), `title` (frase HTTP estándar), `status`, `detail` (español), `instance` (lo completa Spring con la ruta cuando es nulo) y, solo en 400 de validación, `errors` (`campo → mensaje`).

| Situación | HTTP | `detail` |
|-----------|------|----------|
| Sin token (cadena, no el handler) | 401 | sin cuerpo |
| `AccessDeniedException` (incluye `AuthorizationDeniedException` de `@PreAuthorize`) | 403 | `No tiene permiso para realizar esta acción.` |
| `MethodArgumentNotValidException` | 400 | `La solicitud tiene campos inválidos.` + `errors` |
| `HttpMessageNotReadableException` | 400 | `El cuerpo de la solicitud no es válido o está mal formado.` |
| `MethodArgumentTypeMismatchException` | 400 | `El valor del parámetro '<nombre>' no es válido.` |
| `ValidationException` | 400 | `ex.getMessage()` |
| `EntityNotFoundException` | 404 | `Recurso no encontrado.` (fijo, igual que el MVC: no revela si existe para otra persona) |
| `ConflictException` | 409 | `ex.getMessage()` |
| `DataIntegrityViolationException` | 409 | `No se puede completar la operación porque el registro tiene información asociada.` |
| `Exception` | 500 | `Ocurrió un error inesperado. Intente de nuevo más tarde.` (con `log.error`) |

Rutas inexistentes (404), 405 y 415: respuesta por defecto de Spring (RN-09).

## 3. DTOs

No aplica.

## 4. Mappers

No aplica.

## 5. Repositorios

No aplica.

## 6. Servicios

No aplica.

## 7. Seguridad y configuración

| Archivo | Cambio |
|---------|--------|
| `config/WebSecurityConfig` | **Modificar**: agregar el bean de §2.1. Los métodos `securityMVCFilterChain` y `fallbackFilterChain` no se tocan. |
| `exception/RestExceptionHandler` | **Nuevo**: `@RestControllerAdvice(basePackages = "com.icesi.controller.rest") @Slf4j`, un `@ExceptionHandler` por fila de §2.2, cada uno devuelve `ProblemDetail` (`ProblemDetail.forStatusAndDetail(...)`). No extiende `ResponseEntityExceptionHandler` (igual que el ejemplo). Un método privado arma el `ProblemDetail` para no repetir código. |
| `exception/GlobalExceptionHandler` | **Modificar** una línea: `@ControllerAdvice(basePackages = "com.icesi.controller.mvc")`. |

## 8. Estrategia de pruebas

**`exception/RestExceptionHandlerTest`** (unitaria, `new RestExceptionHandler()` e invocando los métodos)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `MethodArgumentNotValidException` con 2 errores de campo | CA-07 | 400, `errors` con `campo → mensaje` |
| `HttpMessageNotReadableException` | CA-08 | 400 |
| `MethodArgumentTypeMismatchException` | CA-08 | 400 con el nombre del parámetro en `detail` |
| `ValidationException("msg")` | CA-09 | 400, `detail` = "msg" |
| `EntityNotFoundException("de otro usuario")` | CA-10 | 404, `detail` fijo que no contiene el mensaje original |
| `ConflictException` y `DataIntegrityViolationException` | CA-11 | 409 |
| `RuntimeException("secreto interno")` | CA-12 | 500, `detail` genérico sin "secreto" |
| `AccessDeniedException` y `AuthorizationDeniedException` | CA-05, CA-06 | 403, no 500 |

**`security/RestSecurityIntegrationTest`** (`@SpringBootTest @AutoConfigureMockMvc`; en Boot 4 el paquete es `org.springframework.boot.webmvc.test.autoconfigure`, como en `ExerciseRestControllerTest` del ejemplo)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `GET /rest/anything` sin `Authorization` | CA-01 | 401 |
| `GET /rest/no-existe` sin autenticar | CA-02 | 401 (no 404) |
| misma petición | CA-03 | estado no 3xx, sin `Location`, sin sesión (`getSession(false) == null`), sin `Set-Cookie` con `JSESSIONID` |
| `POST /rest/anything` sin token ni CSRF | CA-04 | 401 (no 403) |
| `GET /rest/public/anything` sin autenticar | CA-25 | 404 (no 401) |

CA-22: `./mvnw clean test` con las 145 pruebas existentes más las nuevas.

**Diferido (C-05)** al primer feature con controlador real: CA-05, CA-06, CA-14 y CA-15 de extremo a extremo.

## 9. Datos falsos

No aplica (`data.sql` sin cambios; sin fixtures nuevos).

## 10. Postman

Este feature no crea la colección; la crea `auth-jwt`. En su carpeta `Casos de error` debe ir `GET {{baseUrl}}/rest/<recurso>` sin token → 401.

## 11. Riesgos y decisiones

- **D-06 — Simplificación según el ejemplo del curso (C-08).** Se acepta que el 401 salga sin cuerpo y que 404 de rutas, 405 y 415 tengan la respuesta por defecto de Spring, a cambio de eliminar cinco clases de infraestructura.
- **D-07 — `ProblemDetail` en vez del `Map` del ejemplo.** Misma cantidad de código y es la clase estándar de Spring; `title` y `type` salen gratis.
- **D-08 — `HttpStatusEntryPoint` en la cadena.** Sin él, una petición sin autenticar en una cadena sin `formLogin`/`httpBasic` responde 403 y no 401.
- **Despliegue:** hasta que entre `auth-jwt` no hay forma de autenticarse en `/rest/**` (C-04); se integran juntos.
