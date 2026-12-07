# Squared² — API

Backend for a personal finance platform, built with **Spring Boot 4** and **Java 17**. It has two faces in a single application:

- A **REST API secured with JWT** that powers the React frontend ([finanzas-personales-web](https://github.com/JhostinWiesner/finanzas-personales-web)): accounts, categories, transactions, budgets, debts, savings plans, reports and user profile.
- A **server-rendered admin panel** (Thymeleaf) to manage users, roles and permissions, with session-based login and CSRF protection.

## Features

- **Accounts and categories** — balance per account and consolidated balance, archiving without losing history, global and personal categories.
- **Transactions** — income and expenses with a paginated, filterable and sortable list; recurring transactions confirmed in one step.
- **Budgets** — monthly cap per expense category with consumption, remaining amount, percentage and alert level; suggestions from the previous month.
- **Debts** — owed and lent money, partial payments, automatic closing when settled, and a summary of overdue and upcoming debts.
- **Savings plans** — individual or shared goals, invitations by email, contributions, withdrawals and progress with the monthly amount needed to reach the goal.
- **Reports** — monthly summary, expenses by category, income vs. expenses by month and savings evolution.
- **Base currency** — each user keeps their finances in one ISO 4217 currency, chosen once; shared savings plans require the same currency.
- **Users and access** — self-registration with any email (through the API only), profile, roles and fine-grained permissions managed from the admin panel.

## Tech stack

| Area | Choice |
|------|--------|
| Language and framework | Java 17, Spring Boot 4.1 (Web MVC, Data JPA, Validation) |
| Security | Spring Security 7: JWT (jjwt 0.12) for the API; form login, BCrypt and CSRF for the admin panel; `@PreAuthorize` on every endpoint |
| Mapping | MapStruct 1.6 |
| API docs | springdoc-openapi 3.2 (Swagger UI) |
| Views | Thymeleaf + Bootstrap 5 |
| Database | H2 in memory (`dev`), PostgreSQL (`prod`) |
| Testing | JUnit 5, Mockito, Spring Security Test, JaCoCo; Postman/Newman for the API |
| Build | Maven Wrapper, packaged as an executable WAR |

## Architecture

```
controller/rest  ─┐
controller/mvc   ─┼─▶ service (business rules) ─▶ repository (Spring Data JPA) ─▶ H2 / PostgreSQL
                  │        │
security (JWT) ───┘        └─▶ service/result (computed data: balances, progress, reports)
```

### Three security filter chains

| Order | Paths | Behavior |
|-------|-------|----------|
| 1 | `/rest/**` | Stateless, no CSRF, CORS enabled. `/rest/public/**` is open; everything else needs a valid `Bearer` token. Unauthenticated requests get 401 with no body. |
| 2 | `/mvc/**` | Session-based form login with CSRF. Everything except the login page requires the `ADMIN` role, checked on every request: an account that is deactivated, deleted, loses the role or changes its password loses its open session. |
| 3 | Everything else | Static resources, Swagger and the H2 console are public; anything else is denied. |

### Design decisions

- **Computed, never stored.** Account balances, budget consumption, debt balances, savings progress and reports are calculated with aggregate queries (`COALESCE(SUM(...), 0)`), so they can never go out of sync.
- **Ownership by token.** The user always comes from the JWT, never from the request body. A resource that belongs to someone else returns **404**, so the API doesn't reveal that it exists.
- **Deactivation takes effect immediately.** The JWT filter reloads the user on every call, so a deactivated account stops working even if its token is still valid.
- **One error format.** Every API error is an RFC 9457 `ProblemDetail`, with per-field messages for validation errors:

  ```json
  {
    "status": 400,
    "detail": "La solicitud tiene campos inválidos.",
    "errors": { "amount": "El monto debe ser mayor que cero." }
  }
  ```

- **A single business clock.** "Today" and "current month" always come from one component in the `America/Bogota` time zone, which also makes date rules testable with a fixed clock.

## Getting started

**Prerequisite:** JDK 17 or later. Maven is not required (the wrapper is included).

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

The default `dev` profile uses an in-memory H2 database: tables are created on startup and `data.sql` loads demo data, which resets on every restart. Demo dates are computed from today (in `America/Bogota`), so the app always opens with twelve months of recent activity.

| What | URL |
|------|-----|
| REST API | `http://localhost:8080/finanzas-personales/rest/...` |
| Swagger UI | `http://localhost:8080/finanzas-personales/swagger-ui.html` |
| Admin panel (administrators only) | `http://localhost:8080/finanzas-personales/mvc/auth/login` |
| H2 console | `http://localhost:8080/finanzas-personales/h2-console` (JDBC URL `jdbc:h2:mem:finanzas_personales`, user `admin`, empty password) |

### Demo accounts

All use the password `password123`.

| Email | Purpose |
|-------|---------|
| `laura.perez@example.com` | Main demo user: a year of history, budgets in every alert level, debts, recurring payments and savings plans |
| `mateo.rios@example.com` | Second user: plan participant with a pending invitation, and "someone else's data" for 404 checks |
| `admin@example.com` | Administrator: admin panel, account types and global categories |
| `sin.permisos@example.com` | Active account without permissions (403 checks) |
| `camilo.inactivo@example.com` | Inactive account (rejected login) |

### Try it with curl

```bash
BASE=http://localhost:8080/finanzas-personales
TOKEN=$(curl -s -X POST $BASE/rest/public/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"laura.perez@example.com","password":"password123"}' \
  | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')

curl -s $BASE/rest/accounts/balance -H "Authorization: Bearer $TOKEN"
```

### PostgreSQL (`prod` profile)

```bash
export DB_USER=postgres DB_PASSWORD=postgres JWT_SECRET="$(openssl rand -base64 32)"
./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=prod
```

In `prod`, Hibernate updates the schema but `data.sql` is not loaded automatically. `ddl-auto=update` never drops columns or constraints, so a database created before the base currency replaced the currency catalog must be recreated.

## API overview

All paths are prefixed with `/finanzas-personales`. Swagger documents every operation, its parameters and its responses.

| Module | Endpoints |
|--------|-----------|
| Auth | `POST /rest/public/auth/login`, `POST /rest/public/auth/register` (requires `currencyCode`) |
| Currencies | `GET /rest/public/currencies` (computed from the JDK, no table) |
| Profile | `GET`/`PUT /rest/me`, `PUT /rest/me/settings` (choose a pending currency, once), `PUT /rest/me/password` |
| Accounts | `/rest/accounts`, `/rest/accounts/{id}/balance`, `/rest/accounts/balance` |
| Categories | `/rest/categories` |
| Transactions | `/rest/transactions` (paginated: `page`, `size`, `sort`; filters: `accountId`, `categoryId`, `type`, `from`, `to`) |
| Recurring | `/rest/recurring-transactions`, `POST /rest/recurring-transactions/{id}/confirm` |
| Budgets | `/rest/budgets`, `/rest/budgets/execution`, `/rest/budgets/suggestions` |
| Debts | `/rest/debts`, `/rest/debts/summary`, `/rest/debts/{debtId}/payments` |
| Savings plans | `/rest/savings-plans` with `progress`, `participants`, `contributions` and `invitations` |
| Reports | `/rest/reports/monthly-summary`, `/expenses-by-category`, `/income-vs-expenses`, `/savings-evolution` |
| Account types | `/rest/account-types`; writes restricted to administrators |

| Status | When |
|--------|------|
| 400 | Invalid body or parameters, or a business rule violation |
| 401 | Missing, invalid or expired token; wrong credentials on login |
| 403 | Authenticated but missing the required permission |
| 404 | Resource doesn't exist or belongs to another user |
| 409 | Duplicate, a record with dependent data, a base currency that is pending or already set, or a plan invitation across currencies |

## Testing

```bash
./mvnw clean test      # unit and integration tests
./mvnw clean verify    # tests + JaCoCo coverage report (target/site/jacoco/index.html)
```

The suite covers services, repositories, mappers, REST controllers with real JWTs and security rules. The Postman collection in `src/test/postman/` runs end to end against a freshly started `dev` instance:

```bash
npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json
```

## Deployment

```bash
./mvnw clean package -DskipTests    # target/finanzas-personales.war
```

The WAR is executable (`java -jar target/finanzas-personales.war`) and can also be dropped into **Tomcat 11** (Spring Boot 4 needs Servlet 6.1). Configure it with environment variables:

| Variable | Purpose |
|----------|---------|
| `JWT_SECRET` | Base64 key of at least 256 bits. Without it, a development key is used — always set it outside local development. |
| `CORS_ALLOWED_ORIGINS` | Comma-separated frontend origins allowed to call the API (default `http://localhost:5173`; `*` is rejected). |
| `DB_USER`, `DB_PASSWORD` | PostgreSQL credentials for the `prod` profile. |

## Development workflow

The project was built with **Spec-Driven Development** assisted by AI agents. [`AGENTS.md`](AGENTS.md) indexes the `.claude/` folder: project memory (product, architecture and conventions), the `specify → clarify → plan → tasks → implement` skills, and the spec, plan, task list and implementation report of every feature. The data model and its business rules are documented in [`docs/`](docs). Project documentation is written in Spanish.

## Credits

Originally built as a team project for the *Computación en Internet 2* course at Universidad Icesi (Cali, Colombia):

| Name | GitHub | Main contributions |
|------|--------|--------------------|
| Jhostin Wiesner | [@JhostinWiesner](https://github.com/JhostinWiesner) | Authentication and security, REST foundation, JWT, accounts and categories, profile, catalogs, CORS, Swagger, deployment |
| Daniel Nastul | [@XxcassianxX](https://github.com/XxcassianxX) | User management, transactions, recurring transactions, budgets and reports |
| Juan José Aponza | [@JuanJoe-18](https://github.com/JuanJoe-18) | Roles and permissions, debts, payments and savings plans |
