# Squared² — API

Backend for a personal finance platform, built with **Spring Boot 4** and **Java 17**. It has two faces in a single application:

- A **REST API secured with JWT** that powers the React frontend ([finanzas-personales-web](https://github.com/JhostinWiesner/finanzas-personales-web)): accounts, categories, transactions, budgets, debts, savings plans, reports and user profile.
- A **server-rendered admin panel** (Thymeleaf) to manage users, roles and permissions, with session-based login and CSRF protection.

**Live demo:** [web app](https://squared-3tek.onrender.com/) (sign up with any email) · [Swagger UI](https://squared-api-t2hw.onrender.com/finanzas-personales/swagger-ui.html)

> Deployed on Render's free plan with PostgreSQL on Neon. The service sleeps after 15 minutes without traffic, so the first request can take a few minutes while it starts. The admin panel is restricted to administrators.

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
| Database | H2 in memory (`dev`), PostgreSQL (`prod`); schema and catalogs versioned with Flyway |
| Testing | JUnit 5, Mockito, Spring Security Test, Testcontainers, JaCoCo; Postman/Newman for the API |
| Build and deploy | Maven Wrapper, executable WAR, Docker; Render and Neon |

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
| 3 | Everything else | Static resources, Swagger, `/actuator/health` and (only in `dev`) the H2 console are public; anything else is denied. |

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

The default `dev` profile uses an in-memory H2 database (in PostgreSQL mode): Flyway creates the schema and the catalogs on startup, then `data.sql` adds the demo data. Everything resets on every restart. Demo dates are computed from today (in `America/Bogota`), so the app always opens with twelve months of recent activity.

| What | URL |
|------|-----|
| REST API | `http://localhost:8080/finanzas-personales/rest/...` |
| Swagger UI | `http://localhost:8080/finanzas-personales/swagger-ui.html` |
| Admin panel (administrators only) | `http://localhost:8080/finanzas-personales/mvc/auth/login` |
| H2 console | `http://localhost:8080/finanzas-personales/h2-console` (JDBC URL `jdbc:h2:mem:finanzas_personales;MODE=PostgreSQL`, user `admin`, empty password) |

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

### Profiles

Both profiles run the same Flyway migrations (`src/main/resources/db/migration`); Hibernate only validates that the schema matches the entities.

| | `dev` (default) | `prod` |
|---|---|---|
| Database | H2 in memory | PostgreSQL |
| Data | Catalogs plus demo accounts and history | Catalogs only: no demo accounts |
| Between restarts | Wiped and recreated | Kept; only new migrations run |
| H2 console, SQL logging | Yes | No |
| JWT key | Built-in development key | `JWT_SECRET`, required |

A schema or catalog change is always a new migration: never edit one that `prod` has already applied.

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

The tests in `com.icesi.postgres` run the migrations, every repository query and a full user journey on a real PostgreSQL through Testcontainers. They need Docker running; without it they are reported as skipped.

The suite covers services, repositories, mappers, REST controllers with real JWTs and security rules. The Postman collection in `src/test/postman/` runs end to end against a freshly started `dev` instance:

```bash
npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json
```

## Deployment

The `Dockerfile` builds the application with the Maven Wrapper and runs the WAR on a Java 17 JRE with the `prod` profile. JVM options are set to fit in 512 MB and can be replaced with `JAVA_TOOL_OPTIONS`.

### Environment variables

| Variable | Required | Default | Purpose |
|----------|----------|---------|---------|
| `DB_URL` | Yes | — | JDBC URL, e.g. `jdbc:postgresql://<host>/<database>?sslmode=require` |
| `DB_USER`, `DB_PASSWORD` | Yes | — | Database credentials |
| `JWT_SECRET` | Yes | — | Base64 key of at least 256 bits (`openssl rand -base64 32`) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` | For the first account | — | See below. Password: 8 to 72 characters with upper case, lower case and a digit |
| `ADMIN_CURRENCY` | No | none | ISO 4217 code from `GET /rest/public/currencies` |
| `CORS_ALLOWED_ORIGINS` | For a web frontend | `http://localhost:5173` | Comma-separated origins (scheme and host, no path); `*` is rejected |
| `APP_WEB_URL` | For a web frontend | `http://localhost:5173/finanzas-personales-front/` | Link shown on the admin panel login |
| `PORT` | No | `8080` | Listening port (Render sets it) |
| `JWT_EXPIRATION_MS` | No | `86400000` | Token lifetime |
| `JAVA_TOOL_OPTIONS` | No | set in the image | JVM options |

The application refuses to start in `prod` without `DB_URL`, `DB_USER`, `DB_PASSWORD` or `JWT_SECRET`.

### The first account

Set the `ADMIN_*` variables **before the first deployment**, so the account exists before public registration is reachable.

If there is **no** account with the `ADMIN` role, startup creates one with `ADMIN_EMAIL`, with both the `ADMIN` and `USER` roles: it is your administrator **and** personal account. With a valid `ADMIN_CURRENCY` it starts with that base currency; otherwise you choose it once with `PUT /rest/me/settings`.

Startup never changes an existing account. Once an administrator exists (even a deactivated one) the variables are ignored, so changing `ADMIN_PASSWORD` later does not change the password.

If `ADMIN_EMAIL` is already taken by an account that is not an administrator, nothing is changed and a warning is logged. Solve it in the Neon **SQL Editor** and restart the service:

```sql
-- The account is yours: make it an administrator (and active).
INSERT INTO access_account_roles (access_account_id, role_id)
SELECT a.id, r.id FROM access_accounts a, roles r
WHERE a.email = 'you@example.com' AND r.name = 'ADMIN';
UPDATE access_accounts SET status = 'A' WHERE email = 'you@example.com';

-- The account is NOT yours: free the email without deleting its data.
UPDATE access_accounts SET email = 'released-' || id || '@invalid.example', status = 'I'
WHERE email = 'you@example.com';
```

If the only administrator is deactivated, reactivate it there too:

```sql
UPDATE access_accounts SET status = 'A' WHERE id IN (
  SELECT ar.access_account_id FROM access_account_roles ar
  JOIN roles r ON r.id = ar.role_id WHERE r.name = 'ADMIN');
```

### Try the image locally

```bash
docker network create finanzas
docker run -d --name finanzas-db --network finanzas \
  -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=finanzas_personales postgres:17-alpine
docker build -t finanzas-personales .
docker run --rm --name finanzas-api --network finanzas -p 8080:8080 --memory=512m \
  -e DB_URL=jdbc:postgresql://finanzas-db:5432/finanzas_personales \
  -e DB_USER=postgres -e DB_PASSWORD=postgres \
  -e JWT_SECRET="$(openssl rand -base64 32)" \
  -e ADMIN_EMAIL=you@example.com -e ADMIN_PASSWORD=ChangeMe123 -e ADMIN_NAME="Your Name" \
  finanzas-personales
```

Check `http://localhost:8080/finanzas-personales/actuator/health`. Clean up with `docker rm -f finanzas-db && docker network rm finanzas`.

### Database on Neon

1. Create a project on [Neon](https://neon.tech) (free plan) with **PostgreSQL 17**, in a region close to the one you will use on Render.
2. Open **Connect**, turn **connection pooling off** (the host must not contain `-pooler`; Flyway needs a direct connection) and copy the connection string, which looks like `postgresql://USER:PASSWORD@HOST/DATABASE?sslmode=require&...`.
3. Split it into three variables: `DB_URL=jdbc:postgresql://HOST/DATABASE?sslmode=require`, `DB_USER=USER` and `DB_PASSWORD=PASSWORD`.

The database must be empty: the first startup creates everything.

### Service on Render

1. On [Render](https://render.com), create a **Web Service** from this repository, with the **Docker** runtime and the **Free** instance type.
2. Add the environment variables above (`DB_*`, `JWT_SECRET` and `ADMIN_*` at least) before the first deploy.
3. Set the **Health Check Path** to `/finanzas-personales/actuator/health`.
4. Deploy. The API is served under `https://<service>.onrender.com/finanzas-personales`.
5. Log in to `/finanzas-personales/mvc/auth/login` with the administrator account.

### Limits of this setup

- The health check only says the application is alive; it does not query the database, so that Neon can suspend when idle.
- There are no automatic backups and no limit on login or registration attempts.
- **Cold starts are slow.** The free instance has 0.1 CPU and sleeps after a period without traffic. Limited to that CPU locally, startup took a little over 4 minutes (259 s), the first login about 11 s and later ones about 2 s. Memory peaked at 357 MiB of 512 MiB under load.

The WAR (`./mvnw clean package -DskipTests`) can also run with `java -jar` or on **Tomcat 11** with the same variables.

## Development workflow

The project was built with **Spec-Driven Development** assisted by AI agents. [`AGENTS.md`](AGENTS.md) indexes the `.claude/` folder: project memory (product, architecture and conventions), the `specify → clarify → plan → tasks → implement` skills, and the spec, plan, task list and implementation report of every feature. The data model and its business rules are documented in [`docs/`](docs). Project documentation is written in Spanish.

## Credits

Originally built as a team project for the *Computación en Internet 2* course at Universidad Icesi (Cali, Colombia):

| Name | GitHub | Main contributions |
|------|--------|--------------------|
| Jhostin Wiesner | [@JhostinWiesner](https://github.com/JhostinWiesner) | Authentication and security, REST foundation, JWT, accounts and categories, profile, catalogs, CORS, Swagger, deployment |
| Daniel Nastul | [@XxcassianxX](https://github.com/XxcassianxX) | User management, transactions, recurring transactions, budgets and reports |
| Juan José Aponza | [@JuanJoe-18](https://github.com/JuanJoe-18) | Roles and permissions, debts, payments and savings plans |
