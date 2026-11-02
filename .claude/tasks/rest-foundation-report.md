# Informe de implementación: Base técnica de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-foundation` |
| Rama | `feature/rest-foundation` |
| Fecha de inicio | 2026-11-02 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `ValidationException`, `ConflictException`, `EntityNotFoundException` | `exception/` | Excepciones que `RestExceptionHandler` traduce a 400/409/404 |
| `ExceptionTest` | `src/test/.../exception/` | Referencia de estilo de pruebas del paquete |
| `PasswordEncoder`, cadenas `@Order(2)` y `@Order(3)` | `config/WebSecurityConfig` | Sin cambios |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `WebSecurityConfig` | `config/` | Agregar el bean `securityRestFilterChain` (`@Order(1)`) |
| `GlobalExceptionHandler` | `exception/` | `@ControllerAdvice(basePackages = "com.icesi.controller.mvc")` |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `RestExceptionHandler` | No existe ningún manejador de errores para la API; no hay `controller/rest` todavía |
| `RestExceptionHandlerTest`, `RestSecurityIntegrationTest` | No hay pruebas de la API ni de la cadena `/rest/**` |

### Contradicciones entre el código y la memoria

- Ninguna. `GlobalExceptionHandler` sigue siendo global y `RestExceptionHandler` no existe, tal como marca `architecture.md` como **(objetivo)**.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | pendiente (lo hace el usuario) | 2 | 10 | Ninguna |
| T02 | pendiente (lo hace el usuario) | 1 | 0 | Ninguna; cubierto por la suite existente y la revisión del cambio (el extremo a extremo se difiere, C-05) |
| T03 | pendiente (lo hace el usuario) | 2 | 5 | Ninguna |
