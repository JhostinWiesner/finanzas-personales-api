# PRD — Finanzas Personales

## Propósito

Plataforma web para que la comunidad Icesi (estudiantes y colaboradores) registre sus ingresos y gastos, presupueste su mes, controle sus deudas y lleve planes de ahorro, incluidos planes compartidos en los que varias personas aportan a una misma meta.

## Usuarios

| Rol | Quién es | Qué hace |
|-----|----------|----------|
| `USER` | Estudiante o colaborador con correo `@u.icesi.edu.co` o `@icesi.edu.co`. | Gestiona **solo sus propios** datos financieros y los planes de ahorro en los que participa. |
| `ADMIN` | Administrador del sistema. | Gestiona usuarios, roles y permisos (MVC) y los catálogos globales (tipos de cuenta financiera, categorías predefinidas). |

Permisos existentes (`data.sql`): `USER_READ`, `USER_WRITE`, `FINANCE_READ`, `FINANCE_WRITE`, `SAVINGS_MANAGE`, `ROLES_READ`, `ROLES_WRITE`, `PERMISSIONS_WRITE`. `USER` tiene `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE`; `ADMIN` los tiene todos.

Usuarios semilla en `dev` (contraseña `password123`): `admin.sistema@icesi.edu.co` (ADMIN), `laura.perez@icesi.edu.co` y `mateo.rios@icesi.edu.co` (USER).

## Dominio

El modelo completo, sus decisiones y las reglas de negocio que no refuerza la base de datos están en [`docs/modelo_datos.md`](../../docs/modelo_datos.md). Resumen:

| Módulo | Entidades | Idea central |
|--------|-----------|--------------|
| 1. Cuentas de acceso | `AccessAccount`, `UserSettings`, `Role`, `Permission`, `AcademicProgram`, `Currency` | Login, perfil, roles y catálogos. **Ya resuelto en MVC.** |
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

- La gestión de usuarios, roles y permisos: se queda en el MVC (`/mvc/admin/**`) y **no** se expone por la API.
- El frontend en React (otro taller); CORS queda diferido por ahora.
- Cambios al modelo de datos que no pida una spec aprobada.

**Por decidir** (resolver con `sdd-clarify` en la spec `auth-jwt`): si React necesita autorregistro (`POST /rest/public/auth/register`) y consulta/edición de preferencias propias (`/rest/me/settings`), o si eso se considera gestión de usuarios y se queda en el MVC.

## Backlog de features (slugs SDD)

| Slug | Contenido | Responsable | Depende de |
|------|-----------|-------------|------------|
| `rest-foundation` | `RestExceptionHandler`, separación del handler MVC, cadena `/rest/**` (stateless, `/rest/public/**` público, 401 sin cuerpo). (Dependencias y nombre del WAR ya agregados a mano.) | A — Jhostin | — |
| `auth-jwt` | `JwtService`, `JwtAuthenticationFilter`, `POST /rest/public/auth/login`, carpeta `0 - Login` y variables de la colección de Postman. | A — Jhostin | `rest-foundation` |
| `accounts-categories` | M2: tipos de cuenta (catálogo ADMIN), cuentas financieras, categorías globales + propias (reglas RF13 y nombre único), `BalanceService` y `GET /accounts/{id}/balance`. | A — Jhostin | `rest-foundation` |
| `transactions` | M3: movimientos y recurrentes; soporte solo en gastos (RF14); confirmar recurrente (copia categoría, avanza `next_date`); consulta de suma con signo por cuenta para el saldo. | B — Daniel | `accounts-categories` (solo entidades) |
| `budgets` | M4: presupuestos solo sobre gastos (RF18), ejecución (consumido / disponible / %) (RF19), sugerencia del mes anterior con confirmación. | B — Daniel | `transactions` (consulta de consumido) |
| `debts` | M5: deudas y abonos; abono ≤ saldo pendiente; cierre automático (RF21). | C — Juan José | — |
| `savings-plans` | M6: planes, participantes y aportes; reglas RF27–RF32; retiro de aporte = 'R'; consulta de aportes activos por cuenta para el saldo. | C — Juan José | `accounts-categories` (solo entidades) |
| `reports` | M7 (RF33): resumen del mes, distribución de gastos por categoría, ingresos vs. gastos por mes, evolución del ahorro. | B (gastos/ingresos) y C (ahorro); A integra el resumen | `transactions`, `budgets`, `debts`, `savings-plans` |
| `rest-docs` | Swagger: dependencia springdoc 3.x, `OpenApiConfig` con `bearerAuth`, `permitAll` de sus rutas en la cadena `@Order(3)` y anotaciones en todos los controladores REST. | A — Jhostin (cada quien anota sus controladores) | todos los features con controladores |

## Entregables

1. Código en el repositorio de la organización del curso.
2. Documentación de cómo ejecutar y probar (README).
3. Colección de Postman (con variables de colección) en `src/test/postman/`.
4. Videos del funcionamiento.

Requisito del curso: commits de los tres integrantes y participación homogénea.
