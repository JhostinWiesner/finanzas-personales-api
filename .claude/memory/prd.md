# PRD — Finanzas Personales

## Propósito

Plataforma web para que cualquier persona registre sus ingresos y gastos, presupueste su mes, controle sus deudas y lleve planes de ahorro, incluidos planes compartidos en los que varias personas aportan a una misma meta. Nació como proyecto del curso Computación en Internet 2 (Universidad Icesi) y desde `personal-edition` es un proyecto personal de portafolio; las secciones del Taller 4 quedan como contexto histórico.

## Usuarios

| Rol | Quién es | Qué hace |
|-----|----------|----------|
| `USER` | Cualquier persona con un correo válido. Lleva sus finanzas en una moneda base que elige una sola vez; sin moneda no puede usar las funciones financieras. | Gestiona **solo sus propios** datos financieros y los planes de ahorro en los que participa (compartidos solo entre personas con la misma moneda). |
| `ADMIN` | Administrador del sistema. | Gestiona usuarios, roles y permisos (MVC) y los catálogos globales (tipos de cuenta financiera, categorías predefinidas). No usa las funciones de finanzas personales. Es el único rol que puede iniciar sesión en el panel MVC (`mvc-admin-only`). |

Permisos existentes (catálogo en `db/migration/V2`): `USER_READ`, `USER_WRITE`, `FINANCE_READ`, `FINANCE_WRITE`, `SAVINGS_MANAGE`, `ROLES_READ`, `ROLES_WRITE`, `PERMISSIONS_WRITE`. `USER` tiene `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE`. `ADMIN` tiene `USER_READ`, `USER_WRITE`, `ROLES_READ`, `ROLES_WRITE` y `PERMISSIONS_WRITE`. `CATALOG_ADMIN` lo agrega `backend-admin-permissions`. En producción no hay usuarios semilla: la primera cuenta (`ADMIN` + `USER`) sale de las variables `ADMIN_*` (`prod-deploy`).

Usuarios semilla en `dev` (contraseña `password123`, desde `personal-edition`): `admin@example.com` (ADMIN), `laura.perez@example.com` y `mateo.rios@example.com` (USER, con moneda), `sin.permisos@example.com` (sin roles) y `camilo.inactivo@example.com` (`USER` inactiva, para probar el rechazo de login).

## Dominio

El modelo completo, sus decisiones y las reglas de negocio que no refuerza la base de datos están en [`docs/modelo_datos.md`](../../docs/modelo_datos.md). Resumen:

| Módulo | Entidades | Idea central |
|--------|-----------|--------------|
| 1. Cuentas de acceso | `AccessAccount`, `UserSettings`, `Role`, `Permission` | Login, perfil, moneda base (código ISO 4217, sin tabla) y roles. **Base resuelta en MVC;** la gestión de cuentas se completa en `mvc-admin-accounts`. `personal-edition` elimina `AcademicProgram` y la entidad `Currency`. |
| 2. Cuentas y categorías | `FinancialAccountType`, `FinancialAccount`, `Category` | Dónde está el dinero y cómo se clasifica. Categorías globales (`access_account_id` NULL) + propias. |
| 3. Movimientos | `Transaction`, `RecurringTransaction` | Ingresos ('I') y gastos ('G'); el signo lo da la categoría, el monto siempre es positivo. Los recurrentes son plantillas que se confirman. |
| 4. Presupuestos | `Budget` | Tope mensual por categoría de gasto; consumido y disponible se calculan. |
| 5. Deudas | `Debt`, `DebtPayment` | Lo que debo ('D') o me deben ('A'); abonos; cierre automático al saldarse. |
| 6. Planes de ahorro | `SavingsPlan`, `PlanParticipant`, `PlanContribution` | Metas individuales o compartidas; aportes desde una cuenta financiera; retiro = estado 'R'. |
| 7. Reportes | (sin tablas) | Consultas agregadas sobre los módulos anteriores (RF33). |

**Ningún dato derivable se almacena:** saldo de cuenta, consumido de presupuesto, saldo de deuda y avance de plan se calculan siempre con consultas agregadas.

## Alcance del Taller 4 (API REST + JWT)

**Dentro del alcance**

- API REST bajo `/rest/**` para **todas las entidades de los módulos 2 a 6** y los reportes del módulo 7. Por entidad: get by id, get all, create, update y delete by id, más las acciones de negocio que pida su spec (confirmar recurrente, abonar deuda, retirar aporte, etc.).
- Autenticación JWT (`POST /rest/public/auth/login`) y autorización por roles y permisos en cada endpoint.
- DTOs + MapStruct (`entityToDto`, `dtoToEntity`), manejo de excepciones con códigos HTTP correctos.
- Una `SecurityFilterChain` nueva para la API, sin romper la cadena del MVC.
- Colección de Postman ejecutable de forma secuencial, con variables de colección y scripts.
- Documentación Swagger de todos los métodos (diferida al feature `rest-docs`, al final).
- Despliegue en el Tomcat 11 del laboratorio (`computacion@192.168.131.26`, puerto 8082) como `finanzas-personales.war`.

**Fuera del alcance**

- La administración de usuarios, roles y permisos (`/mvc/admin/**`): se queda en el MVC y **no** se expone por la API. El perfil propio, las preferencias y el autorregistro sí van en la API (feature `user-profile`); el MVC conserva su propio login, solo para `ADMIN`; su registro lo elimina `mvc-admin-only`.
- El frontend en React (otro taller). CORS habilitado en `rest-cors`.
- Cambios al modelo de datos que no pida una spec aprobada.

**Decidido** (clarificación de `auth-jwt`, 2026-11-05): el autorregistro (`POST /rest/public/auth/register`), el perfil propio (`/rest/me`: nombre, contraseña, moneda, programa académico) y las preferencias (`/rest/me/settings`) van en la API, en el feature `user-profile`. ~~Habrá dos logins y dos registros: el del MVC y el de la API.~~ Reemplazada el 2026-12-07 por `mvc-admin-only` (decisión de Jhostin): dos logins (MVC, solo `ADMIN`, y API) y un único registro, el de la API.

**Decidido por el equipo** (revisión contra el enunciado, 2026-11-09), no reabrir:

- **RF9:** ~~se aceptan los dominios `@u.icesi.edu.co` y `@icesi.edu.co`~~. Reemplazada el 2026-12-05 por `personal-edition` (decisión de Jhostin): se acepta cualquier correo con formato válido.
- **RF12:** una categoría global solo se elimina si no tiene usos; si los tiene, el `DELETE` responde 409. No se agrega un estado de "retirada" al modelo.

## Backlog de features (slugs SDD)

| Slug | Contenido | Responsable | Depende de |
|------|-----------|-------------|------------|
| `rest-foundation` | `RestExceptionHandler`, separación del handler MVC, cadena `/rest/**` (stateless, `/rest/public/**` público, 401 sin cuerpo). (Dependencias y nombre del WAR ya agregados a mano.) | A — Jhostin | — |
| `auth-jwt` | `JwtService`, `JwtAuthenticationFilter`, `POST /rest/public/auth/login`, carpeta `0 - Login` y variables de la colección de Postman. | A — Jhostin | `rest-foundation` |
| `user-profile` | Registro por API (`POST /rest/public/auth/register`), perfil propio (`/rest/me`), cambio de contraseña y preferencias (`/rest/me/settings`). | A — Jhostin | `auth-jwt` |
| `accounts-categories` | M2: tipos de cuenta (catálogo ADMIN), cuentas financieras, categorías globales + propias (reglas RF13 y nombre único), `BalanceService` y `GET /accounts/{id}/balance`. | A — Jhostin | `rest-foundation` |
| `transactions` | M3: movimientos y recurrentes; soporte solo en gastos (RF14); confirmar recurrente (copia categoría, avanza `next_date`); consulta de suma con signo por cuenta para el saldo. | B — Daniel | `accounts-categories` (solo entidades) |
| `budgets` | M4: presupuestos solo sobre gastos (RF18), ejecución (consumido / disponible / %) (RF19), sugerencia del mes anterior con confirmación. | B — Daniel | `transactions` (consulta de consumido) |
| `debts` | M5: deudas y abonos; abono ≤ saldo pendiente; cierre automático (RF21). | C — Juan José | — |
| `savings-plans` | M6: planes, participantes y aportes; reglas RF27–RF32; retiro de aporte = 'R'; consulta de aportes activos por cuenta para el saldo. | C — Juan José | `accounts-categories` (solo entidades) |
| `reports` | M7 (RF33): resumen del mes, distribución de gastos por categoría, ingresos vs. gastos por mes, evolución del ahorro. | B — Daniel (los cuatro reportes; decidido en la clarificación de `reports`, C-01, 2026-11-08) | `transactions`, `budgets`, `debts`, `savings-plans` |
| `review-accounts` | Arreglos de la revisión contra el enunciado: saldo consolidado de cuentas (RF11) y CRUD de los catálogos `currencies` y `academic-programs` (lectura pública, escritura ADMIN). | A — Jhostin | `accounts-categories`, `user-profile` |
| `review-transactions-budgets` | Arreglos de la revisión: listado de movimientos paginado, filtrable por tipo y categoría y ordenable (RF15); filtro por estado de recurrentes (RF17); aviso de presupuesto superado o por superarse con monto excedido (RF19); zona `America/Bogota` en la validación de fechas futuras; anotación con Swagger de `TransactionRestController`, `RecurringTransactionRestController`, `BudgetRestController` y `ReportRestController` (ver `rest-docs`). | B — Daniel | `transactions`, `budgets` |
| `review-debts-savings` | Arreglos de la revisión: resumen de deudas (RF22); lo que falta y el aporte mensual necesario en el avance del plan (RF25); nombre del participante en el avance (RF28); retiro voluntario del participante (RF30); anotación con Swagger de `DebtRestController`, `DebtPaymentRestController`, `SavingsPlanRestController`, `PlanParticipantRestController` y `PlanContributionRestController` (ver `rest-docs`). | C — Juan José | `debts`, `savings-plans` |
| `refactor-business-clock` | Refactor sin cambio de contrato: una única fuente de «hoy» y «mes en curso» en la zona `America/Bogota` para todas las reglas con fecha (hoy repetida en cuatro sitios y ausente en tres) y pruebas con hora fija. | A — Jhostin (toca código de B y C; coordinar) | `review-transactions-budgets` (comparte la validación de fecha futura de movimientos) |
| `refactor-ownership-lookup` | Refactor sin cambio de contrato: una sola implementación de «cuenta propia», «categoría visible» e «id positivo», hoy copiadas en 10 servicios. | A — Jhostin (toca código de B y C; coordinar) | `review-transactions-budgets`, `review-debts-savings` (editan los mismos servicios) |
| `refactor-test-contexts` | Refactor solo de pruebas: reducir el tiempo de la suite reutilizando contextos de Spring en las pruebas de controlador y en tres `@SpringBootTest` sin MockMvc, sin perder casos ni cobertura. | A — Jhostin | — |
| `mvc-admin-accounts` | MVC (Thymeleaf, no API): crear cuentas con rol inicial USER o ADMIN (RF1, RF6); listado con búsqueda y filtros por rol y estado; editar nombre, correo y foto; restablecer la contraseña de otra cuenta (RF7); corrección de `MvcExceptionHandler` para conservar la query string del Referer. | A — Jhostin | `user-profile` |
| `mvc-admin-only` | Panel MVC solo para `ADMIN`: rechazo en el login sin dejar sesión y cuenta comprobada en cada petición (desactivada, eliminada, sin `ADMIN` o con la contraseña cambiada, se cierra la sesión); elimina `/mvc/auth/register`; marca Squared² en el MVC, Swagger y README; enlace a la app web con `APP_WEB_URL`. | A — Jhostin | `personal-edition`, `mvc-admin-accounts`, `rest-docs` |
| `backend-admin-permissions` | El rol `ADMIN` deja de tener `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE` y recibe el permiso nuevo `CATALOG_ADMIN` (leer categorías y tipos de cuenta, y administrar categorías globales); un ADMIN sin rol `USER` recibe 403 en cuentas, movimientos, presupuestos, deudas, ahorro y reportes. Incluye el script SQL para bases `prod`. | A — Jhostin | `accounts-categories`, `user-profile` |
| `rest-cors` | CORS solo en la cadena `@Order(1)` (`/rest/**`) para que el frontend en React consuma la API: orígenes desde `app.cors.allowed-origins` (lista separada por comas, `http://localhost:5173` por defecto), métodos GET/POST/PUT/PATCH/DELETE/OPTIONS, headers `Authorization` y `Content-Type`, sin credenciales; el preflight de un origen permitido responde 200 sin token. No cambia el MVC ni la `@Order(3)`. | A — Jhostin | `rest-foundation`, `auth-jwt` |
| `rest-docs` | Swagger: dependencia springdoc 3.2.0, `OpenApiConfig` con `bearerAuth`, `permitAll` de sus rutas en la cadena `@Order(3)`, anotaciones en los controladores de A (Auth, PublicCatalog, Profile, AccountType, FinancialAccount, Category, Currency y AcademicProgram) y la guía de anotación en `conventions.md`. Los controladores de B y C los anotan ellos en `review-transactions-budgets` y `review-debts-savings`. | A — Jhostin | `review-accounts` |
| `personal-edition` | Edición personal (portafolio): registro abierto a cualquier correo; sin programas académicos ni catálogo de monedas; moneda base obligatoria y fija con las monedas vigentes del JDK y claim `currency` en el JWT; una cuenta sin moneda recibe 409 en las finanzas; planes compartidos solo entre la misma moneda; `data.sql` con 12 meses relativos a hoy y correos `@example.com`; sin textos visibles de la universidad. | Jhostin | `user-profile`, `review-accounts`, `auth-jwt`, `mvc-admin-accounts`, `savings-plans` |
| `prod-deploy` | Producción con datos persistentes: migraciones Flyway (esquema y catálogos, sin demo), administrador inicial por variables de entorno, configuración por entorno, imagen Docker para 512 MB, health check y despliegue en Render con PostgreSQL en Neon. | Jhostin | `personal-edition`, `mvc-admin-only`, `rest-cors` |
| `review-debts-savings` | Pendientes de la revisión de Jhostin: resumen de deudas RF22; restante y cuota mensual RF25; nombre de participante RF28; retiro voluntario RF30; Postman M5/M6 pendiente. | C — Juan José | `debts`, `savings-plans`, `accounts-categories`, `auth-jwt` |

## Entregables

1. Código en el repositorio de la organización del curso.
2. Documentación de cómo ejecutar y probar (README).
3. Colección de Postman (con variables de colección) en `src/test/postman/`.
4. Videos del funcionamiento.

Requisito del curso: commits de los tres integrantes y participación homogénea.
