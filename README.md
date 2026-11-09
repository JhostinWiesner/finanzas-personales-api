# Finanzas Personales — Universidad Icesi

## Verificar deudas y planes de ahorro (M5/M6)

Los ajustes RF22/RF25/RF28/RF30 y las carpetas `4 - Deudas` / `5 - Planes de ahorro` están en `feature/rest-review-debts-savings`. La colección conserva las carpetas de los demás módulos. Por autorización de Juan José del 2026-11-09, estas dos carpetas se generan con un script y se verifican con Newman; no se presentan como una exportación desde el workspace compartido.

Requisitos: JDK 17 o superior, Node.js/npm y conexión para obtener Newman. En PowerShell:

```powershell
# Verificar código y generar WAR/JaCoCo
.\mvnw.cmd clean verify

# Regenerar solo carpetas M5/M6 y su login auxiliar (idempotente)
node src/test/postman/generate-debts-savings.cjs
node --test src/test/postman/generate-debts-savings.test.cjs

# En una terminal, iniciar dev con H2 limpia (puerto 8080 por defecto)
.\mvnw.cmd spring-boot:run

# En otra terminal, ejecutar TODA la colección desde login
npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json
```

Si se usa otro puerto, añadir `--env-var baseUrl=http://localhost:18091/finanzas-personales` al comando Newman. Reiniciar `dev` antes de la corrida completa: H2 se crea de nuevo y las carpetas de otros módulos también esperan los datos semilla iniciales. Los logins usan únicamente credenciales de prueba de `data.sql`; los tokens se obtienen durante la corrida y no se versionan.

M5 cubre resumen, CRUD, abonos, cierre y reapertura. M6 cubre invitaciones/rechazos, aportes, avance con cuota por meses completos, retiro voluntario, privacidad, reinvitación y cierre/archivo. Los saldos de cuenta se comprueban antes y después de retirar aportes. Los planes y cuentas con historial se archivan sin borrar aportes; los recursos sin historial se eliminan cuando corresponde. Las metas vencidas devuelven cuota `null`; sus casos de calendario se verifican con JUnit, pues la API no permite preparar metas ya pasadas mediante POST.

Contrato y resultados detallados: [spec](.claude/specs/review-debts-savings.md), [plan](.claude/plan/review-debts-savings.md) e [informe](.claude/tasks/review-debts-savings-report.md). Swagger sigue diferido al feature del equipo `rest-docs`.

Proyecto de la asignatura **Computación en Internet 2**.

Plataforma web para que la comunidad Icesi (estudiantes y colaboradores) registre sus ingresos y gastos, presupueste su mes, controle sus deudas y lleve planes de ahorro — incluidos planes compartidos donde varias personas aportan a una misma meta.

## Stack técnico

- **Java 17**
- **Spring Boot 4.1.1** (Web MVC, Data JPA, Validation), empaquetado como **WAR**
- **Spring Security** (login con formulario, BCrypt, CSRF, `@PreAuthorize`)
- **Thymeleaf** + `thymeleaf-extras-springsecurity6` para las vistas
- **Bootstrap 5.3** + Bootstrap Icons (estilos propios en `static/css/app.css`)
- **H2** en memoria en desarrollo (perfil `dev`) y **PostgreSQL** en producción (perfil `prod`)
- **JUnit 5**, Mockito, Spring Security Test y **JaCoCo** para las pruebas y la cobertura
- **Maven** (Maven Wrapper incluido: `./mvnw`, en Windows `mvnw.cmd`)

## Estructura del proyecto

```
finanzas-personales/
├── docs/                              # Modelo relacional (MR) y documentación de diseño
│   ├── modelo_datos.md
│   └── modelo_relacional.pdf
├── src/
│   ├── main/
│   │   ├── java/com/icesi/
│   │   │   ├── config/                # WebSecurityConfig (cadenas de filtros, PasswordEncoder)
│   │   │   ├── controller/mvc/        # Controladores MVC: auth, home, usuarios, roles, permisos
│   │   │   ├── dto/                   # Formularios (RegisterForm)
│   │   │   ├── exception/             # Excepciones de negocio y MvcExceptionHandler
│   │   │   ├── model/                 # Entidades JPA
│   │   │   ├── repository/            # Repositorios Spring Data
│   │   │   ├── security/              # SecurityUser y CustomUserDetailsService
│   │   │   ├── service/               # Interfaces de servicio e implementaciones (impl/)
│   │   │   └── util/                  # Utilidades (PasswordPolicy)
│   │   └── resources/
│   │       ├── application.properties         # Configuración común (context path, perfil activo)
│   │       ├── application-dev.properties     # H2 en memoria
│   │       ├── application-prod.properties    # PostgreSQL
│   │       ├── data.sql                       # Datos semilla (roles, permisos, usuarios de prueba)
│   │       ├── static/css/app.css
│   │       └── templates/
│   │           ├── auth/              # login, register, access-denied
│   │           ├── fragments/         # layout (head, navbar, flash, scripts)
│   │           ├── usuarios/          # list, edit
│   │           ├── roles/             # list, form, permissions
│   │           └── permissions/       # list, form
│   └── test/java/com/icesi/           # Pruebas (servicios, controladores, seguridad)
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

- Aplicación: <http://localhost:8080/finanzas-personales/> (el login está en `/finanzas-personales/mvc/auth/login`).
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
   # o con el WAR: java -jar target/finanzas-personales-0.0.1-SNAPSHOT.war --spring.profiles.active=prod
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

- **Dos cadenas de filtros** en `config/WebSecurityConfig`:
  - `@Order(2)` para `/mvc/**`: login y registro públicos, `/mvc/admin/**` exige `hasRole('ADMIN')` y el resto exige sesión. Login con formulario en `/mvc/auth/login`, logout por POST en `/mvc/auth/logout` y página propia de acceso denegado (`/mvc/auth/access-denied`).
  - `@Order(3)` de respaldo: solo permite `/`, `/error`, recursos estáticos y la consola H2; **todo lo demás es `denyAll`**, así que cualquier ruta fuera de `/mvc/**` responde 403.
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

El reporte de cobertura queda en `target/site/jacoco/index.html`. Las pruebas cubren todos los servicios (`AccessAccountService`, `UserSettingsService`, `AcademicProgramService`, `CurrencyService`, `RoleService`, `PermissionService`, `CustomUserDetailsService`), las autoridades de `SecurityUser` y la política de contraseñas.

### Generar el WAR y desplegar en Tomcat

```bash
./mvnw clean package
```

Genera `target/finanzas-personales.war`. Para desplegarlo:

1. Usar **Tomcat**.
2. Copiar el WAR a la carpeta `webapps/` de Tomcat con el nombre **`finanzas-personales.war`**, para que el context path sea `/finanzas-personales` (el mismo que en desarrollo).
3. Arrancar Tomcat y abrir `http://<host>:8080/finanzas-personales/`. Por defecto corre con el perfil `dev` (H2); para usar PostgreSQL, definir `SPRING_PROFILES_ACTIVE=prod`, `DB_USER` y `DB_PASSWORD` en el entorno de Tomcat (por ejemplo en `bin/setenv.sh`).

Despliegue IAsLab: computacion@192.168.131.26 (Puerto 8082)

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

| Nombre | GitHub | Parte del Taller 3 |
|---|---|---|
| Jhostin Wiesner | [@usuario](https://github.com/JhostinWiesner) | A — Autenticación, seguridad, layout y despliegue |
| Daniel Nastul | [@usuario](https://github.com/XxcassianxX) | B — Gestión de usuarios |
| Juan José Aponza | [@usuario](https://github.com/JuanJoe-18) | C — Roles y permisos |

