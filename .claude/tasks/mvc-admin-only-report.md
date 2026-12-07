# Informe de implementación: Panel MVC solo para administradores y marca Squared²

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-only` |
| Rama | `feature/mvc-admin-only` |
| Fecha de inicio | 2026-12-07 |

## 1. Análisis de reutilización

Línea base antes de cambiar código: `./mvnw clean test` en verde, 1999 pruebas.

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `CustomUserDetailsService`, `SecurityUser` | `security/` | Login del panel y recarga de la cuenta |
| Patrón de `JwtAuthenticationFilter` (instanciado en la cadena, no bean) | `security/`, `WebSecurityConfig` | `AdminSessionFilter` |
| `@EntityGraph`, ya usado en otros repositorios | `repository/` | Cargar la cuenta en una consulta |
| `fragments/layout` (`flash` con `errorMessage` e `infoMessage`) | `templates/` | Mensajes del login |
| `IAccessAccountService.createAdminAccount`, `resetPassword`, `deactivateAccount`, `removeRole` | `service/` | Preparar los casos de sesión en las pruebas |
| `TestSecurityUsers`, cuentas semilla de `dev` | `src/test`, `data.sql` | Pruebas del MVC |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `IAccessAccountRepository` | `repository/` | `findWithAuthoritiesById` |
| `CustomUserDetailsService` | `security/` | `loadById` |
| `SecurityUser` | `security/` | `isAdmin()` |
| `WebSecurityConfig`, `AuthController` | `config/`, `controller/mvc/` | Cadena `@Order(2)` y mensajes del login |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `AdminSessionFilter` | Nada revisa hoy una sesión ya abierta; el filtro JWT solo atiende `/rest/**` |
| `NotAdminAccountException` | Distinguir «sin rol `ADMIN`» de «credenciales erróneas» |

### Contradicciones entre el código y la memoria

- La skill y `conventions.md` nombran las ramas `feature/rest-<slug>`; esta es `feature/mvc-admin-only`, la que fijan el plan y las tareas aprobados.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `ecd70db` | 4: `IAccessAccountRepository`, `CustomUserDetailsService`, `CustomUserDetailsServiceTest`, `AccessAccountAuthoritiesRepositoryTest` | 3 (suite: 2002 en verde) | La consulta única se comprueba con las estadísticas de Hibernate, no leyendo el log. |
