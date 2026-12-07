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
| T02 | `707d454` | AuthController, WebSecurityConfig, login.html, application.properties, AuthControllerTest; borrados register.html, RegisterForm y AuthControllerRegisterTest | 4 nuevas, 7 retiradas con la función (suite: 1999) | La URL se expone con un método `@ModelAttribute`. |
| T03 | `ca0c12e` | NotAdminAccountException, SecurityUser, WebSecurityConfig, AuthController y 3 clases de prueba | 11 (suite: 2010) | Ninguna. |
| T04 | `6e54b24` | AdminSessionFilter, WebSecurityConfig, AuthController, MvcSessionRevalidationIntegrationTest, UserControllerTest, AuthControllerTest | 12 (suite: 2022) | En UserControllerTest, «una cuenta USER no entra» ahora espera el cierre de sesión en vez de 403. |
| T05 | `eec41f2` | layout.html, login.html, AuthControllerTest | 2 (suite: 2024) | Ninguna. |
| T06 | `7e44d8b` | OpenApiConfig y sus 2 pruebas | 0, ajustadas (suite: 2024) | Ninguna. |
| T07 | `507c107` | README.md, architecture.md, conventions.md | — | Ninguna. |
| T08 | commit de cierre | informe, estados y `AGENTS.md` | — | Ninguna. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Pruebas totales / netas nuevas | 2024 / 25 (1999 en la línea base) |
| Cobertura de líneas (JaCoCo) | 95,24 % total; 100 % en `AdminSessionFilter`, `NotAdminAccountException`, `SecurityUser`, `CustomUserDetailsService` y `WebSecurityConfig`; 73 % en `AuthController` |
| Colección completa con Newman 6.2.3 | 340 requests, 886 aserciones, 0 fallos |
| Swagger | Título «Squared² API»; UI responde 200 |
| Recorrido por HTTP en la app arrancada | OK: `laura.perez` rechazada; `admin` entra; desactivar un segundo administrador cierra su sesión en la siguiente petición con el aviso; `/mvc/auth/register` da 404; `APP_WEB_URL` cambia el enlace |
| Consultas por petición al panel | 1 sentencia SQL en `GET /mvc` |
| Revisión visual en navegador | **Pendiente de la persona** |

## 4. Trazabilidad final

| HU | Reglas | Prueba(s) |
|----|--------|-----------|
| HU-01 | RN-01, RN-02, RN-04 | `MvcAdminLoginIntegrationTest` |
| HU-02 | RN-03, RN-09 | `AuthControllerTest` |
| HU-03 | RN-05 | `AuthControllerTest`, `OpenApiConfigTest`, `OpenApiDocsIntegrationTest` |
| HU-04 | — | Revisión del diff de `README.md`; «Deployment» sin cambios |
| HU-05 | RN-06, RN-07, RN-08 | `MvcSessionRevalidationIntegrationTest`, `AccessAccountAuthoritiesRepositoryTest`, `CustomUserDetailsServiceTest` |

Postman no cambió: el feature no altera la API.

## 5. Hallazgos y pendientes

- Revisión visual del panel, en especial el «²» dentro de `<sup>` (se copió el marcado de la app web y puede verse muy pequeño).
- Fuera de alcance, para otra spec: el JWT de la API sigue valiendo tras cambiar o restablecer la contraseña.
- El login y el filtro de la API siguen cargando la cuenta con varias consultas; podrían usar la misma carga única.
- Quitar al rol `ADMIN` los permisos de roles surte efecto al instante y puede dejar el panel sin quien los restaure (antes ocurría en el siguiente login).
- `APP_WEB_URL` falta en la sección «Deployment» del README; la documenta la spec de despliegue.

## 6. Cambios en la memoria

- `architecture.md`: cadena del panel MVC, `AdminSessionFilter`, `NotAdminAccountException`, formularios del MVC y registro solo por la API.
- `conventions.md`: las pruebas del panel usan cuentas persistidas.
