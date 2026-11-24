# Finanzas Personales — Universidad Icesi

Proyecto de la asignatura **Computación en Internet 2**.

Plataforma web para que la comunidad Icesi (estudiantes y colaboradores) registre sus ingresos y gastos, presupueste su mes, controle sus deudas y lleve planes de ahorro — incluidos planes compartidos donde varias personas aportan a una misma meta.

## Stack técnico

- **Java 17**
- **Spring Boot 4.1.1** (Web MVC, Data JPA, Validation), empaquetado como **WAR**
- **Spring Security** (MVC: login con formulario, BCrypt, CSRF; API: JWT stateless con **jjwt 0.12.6**; `@PreAuthorize` en ambos)
- **MapStruct 1.6.3** para convertir entre entidades y DTOs
- **springdoc-openapi 3.2.0** (Swagger UI) para documentar la API REST
- **Thymeleaf** + `thymeleaf-extras-springsecurity6` para las vistas
- **Bootstrap 5.3** + Bootstrap Icons (estilos propios en `static/css/app.css`)
- **H2** en memoria en desarrollo (perfil `dev`) y **PostgreSQL** en producción (perfil `prod`)
- **JUnit 5**, Mockito, Spring Security Test y **JaCoCo** para las pruebas y la cobertura; **Postman/Newman** para las pruebas de la API
- **Maven** (Maven Wrapper incluido: `./mvnw`, en Windows `mvnw.cmd`)

## Estructura del proyecto

```
finanzas-personales/
├── AGENTS.md, CLAUDE.md               # Índice para los agentes de IA (SDD)
├── .claude/                           # SDD: memoria del proyecto, skills, specs, planes y tareas
├── docs/                              # Modelo relacional (MR) y documentación de diseño
│   ├── modelo_datos.md
│   └── modelo_relacional.pdf
├── src/
│   ├── main/
│   │   ├── java/com/icesi/
│   │   │   ├── config/                # WebSecurityConfig (cadenas REST, MVC y respaldo), OpenApiConfig
│   │   │   ├── controller/mvc/        # Controladores MVC: auth, home, usuarios, roles, permisos
│   │   │   ├── controller/rest/       # Controladores de la API REST
│   │   │   ├── dto/                   # RegisterForm (MVC); request/ y response/ (records de la API)
│   │   │   ├── exception/             # Excepciones de negocio, MvcExceptionHandler y RestExceptionHandler
│   │   │   ├── mapper/                # Mappers MapStruct (entityToDto, dtoToEntity)
│   │   │   ├── model/                 # Entidades JPA
│   │   │   ├── repository/            # Repositorios Spring Data; projection/ para consultas agregadas
│   │   │   ├── security/              # SecurityUser, CustomUserDetailsService, JwtService, JwtAuthenticationFilter
│   │   │   ├── service/               # Interfaces de servicio, impl/ y result/ (datos calculados)
│   │   │   └── util/                  # PasswordPolicy, PeriodPolicy
│   │   └── resources/
│   │       ├── application.properties         # Context path, perfil activo, JWT y springdoc
│   │       ├── application-dev.properties     # H2 en memoria
│   │       ├── application-prod.properties    # PostgreSQL
│   │       ├── data.sql                       # Datos semilla (roles, permisos, usuarios y datos financieros de prueba)
│   │       ├── static/css/app.css
│   │       └── templates/             # Vistas Thymeleaf del MVC
│   └── test/
│       ├── java/com/icesi/            # Pruebas de servicios, repositorios, mappers, controladores y seguridad
│       └── postman/                   # Colección de Postman de la API
├── pom.xml
└── .gitignore
```

## Modelo de datos

La carpeta [`docs/`](./docs) contiene:

- **`modelo_datos.md`**: documentación de las decisiones de diseño detrás de cada módulo, y el listado de reglas de negocio que **no quedan reforzadas por la base de datos** y que hay que implementar en el código (validaciones, autorizaciones, etc.). Es lectura obligatoria antes de empezar a programar cualquier módulo.
- **`modelo_relacional.pdf`**: diagrama del modelo relacional de la base de datos, incluyendo las relaciones entre las tablas.

## Cómo levantar el proyecto localmente

### Requisitos

- **JDK 17** o superior (`java -version`). No hace falta instalar Maven: el proyecto trae el Maven Wrapper.

### Desarrollo (perfil `dev`, por defecto)

El perfil `dev` usa **H2 en memoria**, así que no hay que instalar ninguna base de datos. Las tablas se crean al arrancar (`ddl-auto=create-drop`) y `data.sql` carga los datos semilla en cada arranque; todo lo que se modifique se pierde al detener la app.

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

- Aplicación (MVC): <http://localhost:8080/finanzas-personales/> (el login está en `/finanzas-personales/mvc/auth/login`).
- API REST: <http://localhost:8080/finanzas-personales/rest/...> (ver [Taller 4](#taller-4--api-rest-con-jwt)).
- Swagger UI: <http://localhost:8080/finanzas-personales/swagger-ui.html>
- Consola H2: <http://localhost:8080/finanzas-personales/h2-console>
  - JDBC URL: `jdbc:h2:mem:finanzas_personales`
  - Usuario: `admin` · Contraseña: (vacía)

### Producción (perfil `prod`, PostgreSQL)

1. Crear la base de datos:
   ```sql
   CREATE DATABASE finanzas_personales;
   ```
2. Definir las credenciales con variables de entorno (por defecto `postgres`/`postgres`):
   ```bash
   export DB_USER=mi_usuario
   export DB_PASSWORD=mi_contrasena
   ```
3. Arrancar con el perfil `prod`:
   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=prod
   # o con el WAR: java -jar target/finanzas-personales.war --spring.profiles.active=prod
   ```
   En `prod` Hibernate actualiza el esquema (`ddl-auto=update`) pero **no** carga `data.sql`. Después del primer arranque hay que cargar `src/main/resources/data.sql` **una sola vez** a mano (por ejemplo con `psql -d finanzas_personales -f src/main/resources/data.sql`) para tener los roles, permisos y usuarios de prueba.

## Taller 3 — Módulo de usuarios, roles y permisos

Módulo MVC con Thymeleaf y Spring Security: inicio de sesión, registro, gestión de usuarios, CRUD de roles y permisos, asociación de permisos a roles y de roles a usuarios.

### Usuarios de prueba

| Email | Contraseña | Rol |
|---|---|---|
| `admin.sistema@icesi.edu.co` | `password123` | ADMIN |
| `laura.perez@icesi.edu.co` | `password123` | USER |
| `mateo.rios@icesi.edu.co` | `password123` | USER |

El registro solo acepta correos `@u.icesi.edu.co` o `@icesi.edu.co` y contraseñas de al menos 8 caracteres con una mayúscula, una minúscula y un número (por ejemplo `Password1`). Toda cuenta nueva recibe el rol `USER`.

### Roles y permisos

| Permiso | Para qué sirve | ADMIN | USER |
|---|---|:---:|:---:|
| `USER_READ` | Consultar usuarios (GET de `/mvc/admin/users/**`) | ✅ | |
| `USER_WRITE` | Gestionar usuarios: roles, activar/desactivar, eliminar | ✅ | |
| `ROLES_READ` | Consultar roles y permisos | ✅ | |
| `ROLES_WRITE` | Crear, editar y eliminar roles y asociarles permisos | ✅ | |
| `PERMISSIONS_WRITE` | Crear, editar y eliminar permisos | ✅ | |
| `FINANCE_READ` | Consultar finanzas | ✅ | ✅ |
| `FINANCE_WRITE` | Crear y modificar finanzas | ✅ | ✅ |
| `SAVINGS_MANAGE` | Gestionar planes de ahorro | ✅ | ✅ |

`ADMIN` y `USER` son roles del sistema: no se pueden renombrar ni eliminar (sí se pueden cambiar sus permisos). Un rol siempre debe tener al menos un permiso y un usuario al menos un rol; el administrador no puede desactivarse, eliminarse ni quitarse el rol `ADMIN` a sí mismo.

### Rutas

Todas las rutas van precedidas del context path `/finanzas-personales`.

| Ruta | Acceso | Funcionalidad |
|---|---|---|
| `/mvc/auth/login` | Público | Iniciar sesión (campo `email`) |
| `/mvc/auth/register` | Público | Registrar usuario |
| `/mvc` | Autenticado | Inicio: roles y permisos del usuario actual |
| `/mvc/admin/users` | `ROLE_ADMIN` + `USER_READ` (escritura: `USER_WRITE`) | Listar usuarios, ver detalle, asignar/quitar roles, activar/desactivar, eliminar |
| `/mvc/admin/roles` | `ROLE_ADMIN` + `ROLES_READ` (escritura: `ROLES_WRITE`) | Listar, crear, editar y eliminar roles; asociar/quitar permisos |
| `/mvc/admin/permissions` | `ROLE_ADMIN` + `ROLES_READ` (escritura: `PERMISSIONS_WRITE`) | Listar, crear, editar y eliminar permisos |

### Cómo funciona la seguridad

- **Cadenas de filtros** en `config/WebSecurityConfig` (la `@Order(1)`, para la API REST, se describe en el [Taller 4](#taller-4--api-rest-con-jwt)):
  - `@Order(2)` para `/mvc/**`: login y registro públicos, `/mvc/admin/**` exige `hasRole('ADMIN')` y el resto exige sesión. Login con formulario en `/mvc/auth/login`, logout por POST en `/mvc/auth/logout` y página propia de acceso denegado (`/mvc/auth/access-denied`).
  - `@Order(3)` de respaldo: solo permite `/`, `/error`, recursos estáticos, la consola H2 y Swagger; **todo lo demás es `denyAll`**, así que cualquier ruta fuera de `/mvc/**` y `/rest/**` responde 403.
- **Autorización en dos niveles**: el rol en la URL (`hasRole('ADMIN')`) y el permiso concreto en cada método del controlador con `@PreAuthorize("hasAuthority('...')")`. Las vistas ocultan los botones de escritura con `sec:authorize`.
- **Autoridades**: `SecurityUser.getAuthorities()` devuelve `ROLE_` + el nombre de cada rol y cada permiso de esos roles. `CustomUserDetailsService` busca la cuenta por email (normalizado a minúsculas) y las cuentas inactivas no pueden iniciar sesión.
- **Contraseñas** guardadas con **BCrypt** (`PasswordEncoder`).
- **CSRF** activo: todos los formularios usan `th:action`, que agrega el token automáticamente. Un POST sin token responde 403.

### Guía de prueba manual

1. Arrancar con `./mvnw spring-boot:run` y abrir <http://localhost:8080/finanzas-personales/>; al no tener sesión, redirige al login.
2. Iniciar sesión como `admin.sistema@icesi.edu.co` / `password123`. El inicio muestra sus roles y permisos.
3. **Usuarios** (menú *Usuarios*):
   - Abrir el detalle de Laura, asignarle el rol `ADMIN` y luego quitárselo. El selector solo ofrece los roles que aún no tiene.
   - Desactivar y volver a activar a Mateo.
   - Intentar eliminar a Laura: muestra un error porque tiene información financiera asociada.
   - Intentar desactivarse, eliminarse o quitarse `ADMIN` a sí mismo: la app lo impide con un mensaje.
4. **Roles** (menú *Roles*):
   - *Nuevo rol*: crear `AUDITOR` con `USER_READ` y `ROLES_READ`.
   - *Permisos*: asociarle `FINANCE_READ`, quitarle `USER_READ` e intentar quitarle el último permiso (error).
   - *Editar*: renombrarlo. Intentar renombrar o eliminar `ADMIN`/`USER` (error).
   - *Eliminar* `AUDITOR` (pide confirmación).
5. **Permisos** (menú *Permisos*): crear `REPORTS_READ`, editar su descripción, intentar eliminar `USER_READ` (error: está asignado a un rol) y eliminar `REPORTS_READ`.
6. Cerrar sesión (aparece "Has cerrado sesión correctamente").
7. Iniciar sesión como `laura.perez@icesi.edu.co` / `password123` y abrir `/finanzas-personales/mvc/admin/users`: se muestra la página de acceso denegado (403). El menú no muestra las opciones de administración.
8. Cerrar sesión, ir a *Registrarse* y crear una cuenta con un correo `@u.icesi.edu.co` y una contraseña como `Password1`; luego iniciar sesión con ella (rol `USER`).

### Pruebas

```bash
./mvnw clean test      # todas las pruebas (JUnit 5 + Mockito + Spring Security Test)
./mvnw clean verify    # pruebas + reporte de cobertura JaCoCo
```

El reporte de cobertura queda en `target/site/jacoco/index.html`. Hay pruebas unitarias de servicios (`mocks/`) y de mappers (`mapper/`), y pruebas de integración de repositorios (`repository/`), de controladores REST con JWT (`controller/rest/`) y de seguridad (`security/`). La API también se prueba con Postman (ver [Taller 4](#pruebas-con-postman)).

## Taller 4 — API REST con JWT

Los módulos financieros (cuentas, categorías, movimientos, presupuestos, deudas, planes de ahorro y reportes), el perfil propio y el autorregistro se exponen como **API REST** bajo `/rest/**`, protegida con **JWT**. La gestión de usuarios, roles y permisos sigue en el MVC (`/mvc/**`), que funciona en paralelo y sin cambios.

### Cómo funciona la seguridad de la API

- **Cadena `@Order(1)` para `/rest/**`** en `WebSecurityConfig`. No usa sesión (stateless) ni CSRF. Todo lo que está bajo `/rest/public/**` es público; el resto exige un token válido.
- **CORS:** solo en `/rest/**`, para que el frontend en React pueda llamar a la API desde el navegador. Los orígenes permitidos salen de la propiedad `app.cors.allowed-origins` (variable de entorno `CORS_ALLOWED_ORIGINS`): lista separada por comas, por defecto solo `http://localhost:5173` (Vite). Se permiten los métodos `GET`, `POST`, `PUT`, `PATCH`, `DELETE` y `OPTIONS` y los headers `Authorization` y `Content-Type`, sin credenciales (el token va en el header). El preflight (`OPTIONS`) de un origen permitido responde 200 sin token; un origen no permitido recibe 403 sin `Access-Control-Allow-Origin`. Postman, curl y Newman no envían `Origin`, así que no se ven afectados.
- **Login:** `POST /rest/public/auth/login` con `email` y `password` devuelve `{ "accessToken": "..." }`. El token es un JWT firmado con HS256 que dura 24 horas y lleva el correo (`sub`), el id de la cuenta, el nombre, las autoridades (roles y permisos), la fecha de emisión (`iat`) y la de expiración (`exp`).
- **Uso del token:** cada petición protegida lleva el header `Authorization: Bearer <accessToken>`. `JwtAuthenticationFilter` valida la firma y la vigencia, y recarga el usuario. Por eso una cuenta desactivada deja de funcionar aunque su token siga vigente.
- **Autorización:** `@PreAuthorize` en cada método, con los mismos permisos del Taller 3. `FINANCE_READ` y `FINANCE_WRITE` cubren cuentas, categorías propias, movimientos, presupuestos, deudas y reportes. `SAVINGS_MANAGE` cubre los planes de ahorro. Los catálogos (tipos de cuenta, categorías globales, monedas y programas académicos) solo los modifica un `ADMIN`.
- **Pertenencia:** el usuario siempre sale del token, nunca del body. Si se consulta un recurso de otro usuario, la respuesta es **404**, igual que si no existiera.

### Errores

Los errores de los controladores REST se responden como `ProblemDetail` (`application/problem+json`), con mensajes en español:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "La solicitud tiene campos inválidos.",
  "instance": "/finanzas-personales/rest/transactions",
  "errors": { "amount": "El monto debe ser mayor que cero." }
}
```

| Código | Cuándo |
|---|---|
| 400 | Validación del body, JSON mal formado, parámetro inválido o regla de negocio violada |
| 401 | Sin token, o con un token inválido o vencido (sin cuerpo); credenciales incorrectas en el login |
| 403 | Autenticado pero sin el permiso requerido |
| 404 | El recurso no existe o pertenece a otro usuario |
| 409 | Duplicado, o registro con información asociada |
| 500 | Error inesperado (mensaje genérico, sin detalles internos) |

### Endpoints

Todas las rutas van precedidas de `/finanzas-personales`. El detalle de cada operación (parámetros, cuerpos y respuestas) está en Swagger.

| Módulo | Rutas |
|---|---|
| Autenticación (pública) | `POST /rest/public/auth/login`, `POST /rest/public/auth/register` |
| Catálogos | Lectura pública: `GET /rest/public/currencies[/{code}]`, `GET /rest/public/academic-programs[/{id}]`. Escritura `ADMIN`: `/rest/currencies`, `/rest/academic-programs` |
| Perfil propio | `GET`/`PUT /rest/me`, `PUT /rest/me/settings`, `PUT /rest/me/password` |
| Tipos de cuenta | CRUD en `/rest/account-types` (escritura `ADMIN`) |
| Cuentas financieras | CRUD en `/rest/accounts`; saldo de una cuenta en `GET /rest/accounts/{id}/balance` y saldo consolidado en `GET /rest/accounts/balance`. Para archivar una cuenta, `PUT` con `status: "R"` |
| Categorías | CRUD en `/rest/categories`; las propias, cada usuario y las globales, solo `ADMIN` |
| Movimientos | CRUD en `/rest/transactions`. El listado está paginado y se filtra por `accountId`, `categoryId`, `type`, `from` y `to`, ordenando por `date` o `amount` (`?page=0&size=20&sort=amount,desc`) |
| Movimientos recurrentes | CRUD en `/rest/recurring-transactions` (filtro `?status=`); `POST /rest/recurring-transactions/{id}/confirm` registra la ocurrencia |
| Presupuestos | CRUD en `/rest/budgets`; ejecución en `GET /rest/budgets/{id}/execution` y `GET /rest/budgets/execution?month=&year=`; sugerencias en `GET /rest/budgets/suggestions` y `POST /rest/budgets/suggestions/confirm` |
| Deudas | CRUD en `/rest/debts`; saldo en `GET /rest/debts/{id}/balance`; resumen en `GET /rest/debts/summary`; abonos en `/rest/debts/{debtId}/payments` |
| Planes de ahorro | CRUD en `/rest/savings-plans`; avance en `GET /{planId}/progress`; cerrar y archivar con `PATCH /{planId}/close` y `PATCH /{planId}/archive` |
| Participantes | `GET /rest/savings-plans/invitations`; `/rest/savings-plans/{planId}/participants` (invitar por correo, meta individual); `PATCH .../participants/me/accept`, `.../me/reject` y `.../me/withdraw`; el propietario retira con `PATCH .../participants/{id}/withdraw` |
| Aportes | CRUD en `/rest/savings-plans/{planId}/contributions`; retirar con `PATCH .../{id}/withdraw` (queda en el historial con estado `R`) |
| Reportes | `GET /rest/reports/monthly-summary`, `/expenses-by-category`, `/income-vs-expenses` y `/savings-evolution` |

### Usuarios de prueba (perfil `dev`)

Los mismos del Taller 3, más dos para probar errores. Todos usan la contraseña `password123`.

| Email | Para qué sirve |
|---|---|
| `admin.sistema@icesi.edu.co` | ADMIN: catálogos y todos los permisos |
| `laura.perez@icesi.edu.co` | USER con cuentas, movimientos y planes de ejemplo |
| `mateo.rios@icesi.edu.co` | USER: "otro usuario", para comprobar el 404 por recurso ajeno |
| `sin.permisos@icesi.edu.co` | Cuenta activa sin roles: comprueba el 403 |
| `camilo.inactivo@icesi.edu.co` | Cuenta inactiva: comprueba el 401 en el login |

### Probar con curl

```bash
BASE=http://localhost:8080/finanzas-personales
TOKEN=$(curl -s -X POST $BASE/rest/public/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"laura.perez@icesi.edu.co","password":"password123"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')

curl -s $BASE/rest/accounts/balance -H "Authorization: Bearer $TOKEN"
```

### Documentación con Swagger

Con la aplicación arriba:

- Swagger UI: <http://localhost:8080/finanzas-personales/swagger-ui.html>
- OpenAPI en JSON: <http://localhost:8080/finanzas-personales/v3/api-docs>

Para probar un endpoint protegido, primero se hace login con `POST /rest/public/auth/login`. Luego, en **Authorize**, se pega el `accessToken` (sin escribir `Bearer`). La autorización se conserva al recargar la página. Swagger documenta solo la API (`/rest/**`), no las pantallas del MVC.

### Pruebas con Postman

La colección está en `src/test/postman/finanzas-personales.postman_collection.json`. Usa **variables de colección**, así que no hace falta importar un environment.

| Carpeta | Contenido |
|---|---|
| `0 - Login` | Login de admin, usuario y usuario sin permisos (guarda `tokenAdmin`, `tokenUser` y `tokenNoPermissions`), y los errores de autenticación |
| `1 - Cuentas y categorías` … `7 - Perfil` | Un módulo por carpeta, cada una con `Casos felices` y `Casos de error` (400, 401/403, 403, 404 por recurso ajeno y 409) |

**Ejecutar la colección completa**, siempre sobre una base `dev` recién iniciada, porque las carpetas esperan los datos semilla de `data.sql`:

1. Arrancar la aplicación: `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`).
2. Ejecutarla de una de estas dos formas:
   - **Postman:** *Import* → seleccionar el archivo → clic derecho en la colección → *Run collection*, sin cambiar el orden.
   - **Newman** (requiere Node.js):
     ```bash
     npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json
     ```
     Si la app corre en otro puerto o en Tomcat, agregar `--env-var baseUrl=http://<host>:<puerto>/finanzas-personales`.
3. Para repetir la corrida, reiniciar la aplicación. H2 se recrea y los datos semilla vuelven a su estado inicial.

Las carpetas `4 - Deudas` y `5 - Planes de ahorro` se generan con un script; si se modifican, se regeneran así:

```bash
node src/test/postman/generate-debts-savings.cjs
node --test src/test/postman/generate-debts-savings.test.cjs
```

### Desarrollo con SDD

El Taller 4 se construyó con *Spec-Driven Development* usando agentes de IA. [`AGENTS.md`](./AGENTS.md) es el índice para los agentes, y `.claude/` contiene:

- La memoria del proyecto: [`prd`](./.claude/memory/prd.md), [`architecture`](./.claude/memory/architecture.md) y [`conventions`](./.claude/memory/conventions.md).
- Las skills del flujo `specify` → `clarify` → `plan` → `tasks` → `implement`.
- Por cada feature, su spec, su plan, sus tareas y su informe de implementación (`specs/`, `plan/` y `tasks/`).

## Generar el WAR y desplegar en Tomcat

Spring Boot 4 necesita **Tomcat 11** (Servlet 6.1); Tomcat 10.1 no sirve.

```bash
./mvnw clean package          # o ./mvnw clean package -DskipTests
```

Genera `target/finanzas-personales.war`. Para desplegarlo:

1. Copiar el WAR a la carpeta `webapps/` de Tomcat **con ese nombre**, para que el context path sea `/finanzas-personales`.
2. Configurar el entorno en `bin/setenv.sh` (en Windows, `bin\setenv.bat`):
   ```bash
   JAVA_OPTS="$JAVA_OPTS -Dspring.profiles.active=dev"
   export JWT_SECRET="<clave en Base64 de al menos 256 bits>"   # por ejemplo: openssl rand -base64 32
   export CORS_ALLOWED_ORIGINS="https://<frontend>,http://localhost:5173"   # origenes del frontend, separados por comas
   ```
   Si no se define `JWT_SECRET`, se usa la clave de desarrollo de `application.properties`. `CORS_ALLOWED_ORIGINS` (propiedad `app.cors.allowed-origins`) es la lista de orígenes del frontend que pueden llamar a la API desde el navegador: **en el despliegue real hay que definir el origen del frontend**; si no se define, solo se permite `http://localhost:5173`. Los valores se separan por comas (se ignoran los espacios), no se admite `*` (la aplicación no arranca) y una variable vacía no permite ningún origen. Para PostgreSQL, usar el perfil `prod` y definir también `DB_USER` y `DB_PASSWORD`.
3. Arrancar Tomcat (`bin/startup.sh`) y comprobar:
   - MVC: `http://<host>:<puerto>/finanzas-personales/`
   - API: `POST http://<host>:<puerto>/finanzas-personales/rest/public/auth/login`
   - Swagger: `http://<host>:<puerto>/finanzas-personales/swagger-ui.html`
   - CORS (opcional): el preflight de un origen permitido debe responder `200` con `Access-Control-Allow-Origin`:
     ```bash
     curl -i -X OPTIONS "http://<host>:<puerto>/finanzas-personales/rest/accounts"        -H "Origin: http://localhost:5173"        -H "Access-Control-Request-Method: GET"        -H "Access-Control-Request-Headers: authorization"
     ```

Despliegue en el laboratorio (IAsLab): `computacion@192.168.131.26`, puerto **8082**. Con el perfil `dev`, H2 pierde los datos al reiniciar Tomcat.

## Convenciones del equipo

### Ramas

- `main` — código estable, siempre debe poder compilar y ejecutarse.
- `develop` — rama de integración antes de pasar a `main` (si el equipo lo considera necesario).
- Ramas de trabajo con prefijo por tipo:
  - `feature/nombre-corto` — nueva funcionalidad (ej. `feature/registro-movimientos`)
  - `fix/nombre-corto` — corrección de errores
  - `docs/nombre-corto` — cambios solo de documentación

### Commits

Formato tipo [Conventional Commits](https://www.conventionalcommits.org/):
```
tipo: descripción corta en presente

feat: agregar endpoint de creación de movimientos
fix: corregir cálculo de saldo en cuentas archivadas
docs: actualizar README con instrucciones de despliegue
refactor: extraer lógica de validación de correo institucional
test: agregar pruebas para cierre automático de deudas
```

Tipos más comunes: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`.

### Pull Requests

- Un PR por funcionalidad o corrección, no mezclar varias cosas no relacionadas.
- Título del PR igual de claro que un commit (`feat: registro de deudas y abonos`).
- Al menos una aprobación de otro integrante antes de mergear a `main` (o `develop`).
- Antes de pedir revisión: que compile, y si hay pruebas, que pasen.
- Quien revisa comenta directamente sobre las líneas del código en GitHub, no solo aprueba a ciegas.

## Integrantes

| Nombre | GitHub | Taller 3 | Taller 4 |
|---|---|---|---|
| Jhostin Wiesner | [@JhostinWiesner](https://github.com/JhostinWiesner) | Autenticación, seguridad, layout y despliegue | Base REST, JWT, cuentas y categorías, perfil, catálogos, Swagger y despliegue |
| Daniel Nastul | [@XxcassianxX](https://github.com/XxcassianxX) | Gestión de usuarios | Movimientos, recurrentes, presupuestos y reportes |
| Juan José Aponza | [@JuanJoe-18](https://github.com/JuanJoe-18) | Roles y permisos | Deudas, abonos y planes de ahorro |

