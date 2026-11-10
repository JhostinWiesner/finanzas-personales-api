# Tasks: Reloj de negocio único (zona America/Bogota)

| Campo | Valor |
|-------|-------|
| Slug | `refactor-business-clock` |
| Plan | [`plan/refactor-business-clock.md`](../plan/refactor-business-clock.md) |
| Responsable | A — Jhostin |
| Rama | `feature/refactor-business-clock` |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`review-transactions-budgets` y `review-debts-savings` ya están en `develop`) |

Cada tarea deja el build en verde por sí sola: al agregar `BusinessClock` como dependencia de un servicio, su prueba unitaria se ajusta en la misma tarea. Por petición de la persona, no se hace `git commit` ni `push`: las tareas se marcan `[x]` y el mensaje de commit queda sugerido.

## Progreso

- [x] T01 — `BusinessClock`, `ClockConfig` y sus pruebas
- [x] T02 — `TransactionServiceImpl` usa el reloj de negocio
- [x] T03 — `PeriodPolicy`, `BudgetServiceImpl` y `ReportServiceImpl` usan el reloj de negocio
- [x] T04 — `AccessAccountServiceImpl` (registro por API y MVC) usa el reloj de negocio [P]
- [x] T05 — Deudas y abonos usan el reloj de negocio [P]
- [x] T06 — Planes de ahorro y aportes usan el reloj de negocio [P]
- [x] T07 — Prueba de guarda `NoDirectClockUsageTest`
- [x] T08 — Memoria: `architecture.md`, `conventions.md` e índice
- [x] T09 — Verificación final

Orden: T01 primero; T02 antes de T03 (T03 elimina `PeriodPolicy.BUSINESS_ZONE`, que T02 deja de usar); T04, T05 y T06 son independientes entre sí y de T02/T03; T07 después de T02–T06; T08 y T09 al final.

---

## T01 — `BusinessClock`, `ClockConfig` y sus pruebas

**Cubre:** §6.1, §6.2 del plan; RN-01, RN-02, RN-06; HU-02, CA-07
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/util/BusinessClock.java`
- `[nuevo]` `src/main/java/com/icesi/config/ClockConfig.java`
- `[nuevo]` `src/test/java/com/icesi/util/BusinessClockTest.java`

**Cambios**

- `BusinessClock` (`@Component`): constante pública `ZONE = ZoneId.of("America/Bogota")`; constructor `BusinessClock(Clock clock)` que guarda `clock.withZone(ZONE)`; métodos `today()` y `currentMonth()`.
- `ClockConfig` (`@Configuration`): bean `Clock clock()` = `Clock.systemUTC()`.
- `BusinessClockTest` (JUnit 5, `@DisplayName` en español citando RN/CA):
  - `ZONE` es `America/Bogota`.
  - `today()` a las `2026-03-15T03:00:00Z` → 14 de marzo; a las `04:59:59Z` → 14; a las `05:00:00Z` → 15.
  - `currentMonth()` a las `2026-04-01T04:30:00Z` → marzo de 2026; a las `05:00:00Z` → abril.
  - Un `Clock` construido en otra zona se normaliza (mismo resultado que con UTC).
  - `@SpringBootTest`: el contexto expone `Clock` y `BusinessClock`, y `today()` coincide con `LocalDate.now(BusinessClock.ZONE)`.
- No se modifica ningún servicio todavía.

**Validación**

- `./mvnw clean test` en verde.
- `BusinessClockTest` pasa, incluidos los casos 04:59:59Z / 05:00:00Z.

**Commit:** `feat(refactor-business-clock): add BusinessClock and Clock bean (refactor-business-clock T01)`

---

## T02 — `TransactionServiceImpl` usa el reloj de negocio

**Cubre:** §6.4 (movimientos); RN-02, RN-04, RN-05; CA-01, CA-06, CA-07
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/TransactionServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/TransactionServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/TransactionFindAllFiltersTest.java` *(agregado en la implementación: `@Import` de `BusinessClock` y `ClockConfig`; previsto en el plan §7)*

**Cambios**

- Agregar `private final BusinessClock clock;` y reemplazar `LocalDate.now(PeriodPolicy.BUSINESS_ZONE)` (línea 177) por `clock.today()`. Quitar el `import` de `PeriodPolicy` si queda sin uso.
- En la prueba: agregar `@Spy private BusinessClock clock = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));` y hacer que el auxiliar `today()` (línea 699) lea `clock.today()`; las aserciones existentes se ajustan, no se borran.
- Casos nuevos: a las 22:00 de Bogotá (UTC ya en D+1) la fecha D+1 se rechaza y la fecha D se acepta (CA-01); con reloj en 23:59:59 la fecha D se acepta y con 00:00:00 la fecha D+1 se acepta y D+2 se rechaza (CA-07, RN-05).

**Validación**

- `./mvnw clean test` en verde.
- `TransactionServiceImplTest` pasa con los nuevos casos de frontera; no queda `PeriodPolicy.BUSINESS_ZONE` en `TransactionServiceImpl` ni en su prueba.

**Commit:** `refactor(refactor-business-clock): use BusinessClock in transactions (refactor-business-clock T02)`

---

## T03 — `PeriodPolicy`, `BudgetServiceImpl` y `ReportServiceImpl` usan el reloj de negocio

**Cubre:** §6.3, §6.4 (presupuestos y reportes); RN-01, RN-02, RN-04; CA-04, CA-06, CA-07
**Depende de:** T01, T02

**Archivos**

- `[modificar]` `src/main/java/com/icesi/util/PeriodPolicy.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/BudgetServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/ReportServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/util/PeriodPolicyTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/BudgetServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/ReportServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/BudgetFindAllFiltersTest.java` *(agregado en la implementación: `@Import` de `BusinessClock` y `ClockConfig`; previsto en el plan §7)*

**Cambios**

- `PeriodPolicy`: eliminar `BUSINESS_ZONE`; `resolve(Integer, Integer)` pasa a `resolve(Integer month, Integer year, BusinessClock clock)` y toma el mes y año faltantes de `clock.currentMonth()`. `validate` no cambia.
- `BudgetServiceImpl` (líneas 117 y 138) y `ReportServiceImpl` (líneas 77 y 148): agregar `BusinessClock clock` y llamar `PeriodPolicy.resolve(m, y, clock)`. `ReportServiceImpl` línea 56: `clock.today()`.
- `PeriodPolicyTest`: la aserción de la zona se cambia a `BusinessClock.ZONE` (ya está probada en `BusinessClockTest`; aquí solo se ajusta la referencia, sin borrar el caso); los casos de `resolve` reciben un reloj fijo; caso nuevo del cambio de mes de Bogotá (23:30 del 31 de marzo sigue siendo marzo) y `resolve(2, 2025, clock)` independiente del reloj.
- `BudgetServiceImplTest` y `ReportServiceImplTest`: agregar el `@Spy` de reloj fijo; los esperados que hoy usan `YearMonth.now(...)` / `LocalDate.now(BUSINESS_ZONE)` pasan a derivar de `clock.currentMonth()` / `clock.today()`; eliminar la constante `BUSINESS_ZONE` propia de la prueba de reportes. Casos nuevos: mes por defecto = mes de D, incluido el cambio de mes a las 23:30 de Bogotá; ventana de 30 días de deudas desde D.

**Validación**

- `./mvnw clean test` en verde.
- `PeriodPolicyTest`, `BudgetServiceImplTest` y `ReportServiceImplTest` pasan; `grep -r "BUSINESS_ZONE" src` solo encuentra `BusinessClock` y `BusinessClockTest`.

**Commit:** `refactor(refactor-business-clock): use BusinessClock in periods, budgets and reports (refactor-business-clock T03)`

---

## T04 — `AccessAccountServiceImpl` (registro por API y MVC) usa el reloj de negocio [P]

**Cubre:** §6.4 y §6.5 del plan; RN-02, RN-04; CA-02, CA-06, CA-07; decisión C-03
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/AccessAccountServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/AccessAccountServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/AuthRestControllerRegisterTest.java`

**Cambios**

- **Excepción explícita a la regla «no tocar el MVC»** (C-03): el servicio también lo usa el registro del MVC; solo cambia de dónde sale la fecha. No se toca `controller/mvc`, `templates/` ni `@Order(2)`.
- `AccessAccountServiceImpl`: agregar `BusinessClock clock` y reemplazar `LocalDate.now()` en `registerStudentOrStaff` (línea 61) y `createAdminAccount` (línea 111) por `clock.today()`. Quitar el `import java.time.LocalDate` si queda sin uso.
- `AccessAccountServiceImplTest`: agregar el `@Spy` de reloj fijo (22:00 de Bogotá); el fixture de la línea 82 deriva de `clock.today()`. Casos nuevos: ambos métodos sin fecha fijan D aunque UTC esté en D+1; con fecha ya informada se conserva.
- `AuthRestControllerRegisterTest` (línea 81): el valor esperado de `registrationDate` sale de un `BusinessClock` inyectado (`today()`), no de `LocalDate.now()`.

**Validación**

- `./mvnw clean test` en verde, incluidas las pruebas del MVC existentes (`controller/mvc`), sin modificarlas.
- `AccessAccountServiceImplTest` y `AuthRestControllerRegisterTest` pasan.

**Commit:** `refactor(refactor-business-clock): use BusinessClock for registration date (refactor-business-clock T04)`

---

## T05 — Deudas y abonos usan el reloj de negocio [P]

**Cubre:** §6.4 (deudas); RN-02, RN-04; CA-03, CA-06, CA-07
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/DebtServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/DebtPaymentServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/DebtServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/DebtPaymentServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/DebtSummaryRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/DebtRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/DebtPaymentRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/DebtPaymentConcurrencyTest.java`

**Cambios**

- `DebtServiceImpl.getSummary` (línea 40) y `DebtPaymentServiceImpl` (línea 125): agregar `BusinessClock clock` y usar `clock.today()`; eliminar la constante `BUSINESS_ZONE` de `DebtPaymentServiceImpl` y los `import` de `ZoneId` sin uso.
- `DebtServiceImplTest` y `DebtPaymentServiceImplTest`: `@Spy` de reloj fijo; el auxiliar `today()` de la segunda lee `clock.today()` y se elimina su constante de zona. Casos nuevos: `getSummary` corta vencidas/próximas en D a las 22:00 de Bogotá; abono con fecha D+1 rechazado y D aceptado (CA-03).
- Pruebas de controlador y de concurrencia: `ZoneId.of("America/Bogota")` → `BusinessClock.ZONE`, y `LocalDate.now()` de los fixtures de `registrationDate` → `BusinessClock` inyectado (`today()`) donde el contexto lo permita.

**Validación**

- `./mvnw clean test` en verde.
- `DebtServiceImplTest`, `DebtPaymentServiceImplTest` y las pruebas de controlador de deudas pasan; no queda `ZoneId.of("America/Bogota")` en estas clases.

**Commit:** `refactor(refactor-business-clock): use BusinessClock in debts and payments (refactor-business-clock T05)`

---

## T06 — Planes de ahorro y aportes usan el reloj de negocio [P]

**Cubre:** §6.4 (planes); RN-02, RN-04; CA-03, CA-05, CA-06, CA-07
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/SavingsPlanServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/PlanContributionServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/SavingsPlanServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/PlanContributionServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/SavingsPlanRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/PlanContributionConcurrencyTest.java`

**Cambios**

- `SavingsPlanServiceImpl` (líneas 73 y 170) y `PlanContributionServiceImpl` (línea 131): agregar `BusinessClock clock` y usar `clock.today()`; quitar `ZoneId` sin uso.
- `SavingsPlanServiceImplTest` y `PlanContributionServiceImplTest`: `@Spy` de reloj fijo y fixtures derivados de `clock.today()`. Casos nuevos: meta anterior a D vencida y meta igual a D no vencida a las 22:00 de Bogotá (CA-05); aporte con fecha D+1 rechazado y D aceptado (CA-03).
- `SavingsPlanRestControllerTest` y `PlanContributionConcurrencyTest`: `ZoneId.of("America/Bogota")` → `BusinessClock.ZONE`.

**Validación**

- `./mvnw clean test` en verde.
- Las cuatro clases de prueba pasan; no queda `ZoneId.of("America/Bogota")` en ellas.

**Commit:** `refactor(refactor-business-clock): use BusinessClock in savings plans and contributions (refactor-business-clock T06)`

---

## T07 — Prueba de guarda `NoDirectClockUsageTest`

**Cubre:** RN-02; CA-09 (protección hacia adelante)
**Depende de:** T02, T03, T04, T05, T06

**Archivos**

- `[nuevo]` `src/test/java/com/icesi/util/NoDirectClockUsageTest.java`

**Cambios**

- Prueba que recorre `src/main/java/com/icesi/service/` (rutas relativas al directorio de trabajo de Maven) y falla, indicando archivo y línea, si encuentra `LocalDate.now`, `LocalDateTime.now`, `YearMonth.now`, `Instant.now` o `ZoneId.of`.
- Verifica también que el recorrido encontró archivos (si no hay ninguno, la prueba falla, para que no pase en vacío).
- `JwtService` (paquete `security`, instantes de expiración) queda fuera del recorrido, como dice el plan.

**Validación**

- `./mvnw clean test` en verde.
- Comprobación manual de que la prueba detecta el problema: agregar temporalmente un `LocalDate.now()` en un servicio, ver el fallo y revertir (anotarlo en el informe).

**Commit:** `test(refactor-business-clock): guard services against direct clock usage (refactor-business-clock T07)`

---

## T08 — Memoria: `architecture.md`, `conventions.md` e índice

**Cubre:** §11 del plan (contradicción menor con la memoria)
**Depende de:** T07

**Archivos**

- `[modificar]` `.claude/memory/architecture.md`
- `[modificar]` `.claude/memory/conventions.md`
- `[modificar]` `AGENTS.md`

**Cambios**

- `architecture.md`: en «Datos calculados» y en la fila de `config`/`util`, nombrar `BusinessClock` (única fuente de «hoy» y «mes en curso», zona `America/Bogota` fija) y `ClockConfig` (bean `Clock`).
- `conventions.md` (§Pruebas y §Código): ningún servicio llama a `LocalDate.now`/`YearMonth.now`/`ZoneId.of`; se inyecta `BusinessClock`; en pruebas unitarias se fija con `@Spy BusinessClock` sobre `Clock.fixed(...)`; mencionar `NoDirectClockUsageTest`.
- `AGENTS.md`: fila de `refactor-business-clock` con el estado actual y la ficha de tareas.

**Validación**

- Revisión de los tres documentos; los nombres citados existen en el código (`grep BusinessClock`).
- `./mvnw clean test` en verde (sin cambios de código).

**Commit:** `docs(refactor-business-clock): document BusinessClock in memory (refactor-business-clock T08)`

---

## T09 — Verificación final

**Cubre:** todo el feature (CA-01 a CA-09)
**Depende de:** T01–T08

**Validación**

- [x] `./mvnw clean verify` en verde, con la cobertura requerida (JaCoCo) y sin pruebas eliminadas ni `@Disabled` (CA-09).
- [x] `grep` en `src/main` de `LocalDate.now|LocalDateTime.now|YearMonth.now|ZoneId.of`: solo aparece en `BusinessClock` (`ClockConfig` usa `Clock.systemUTC()`, y `JwtService` usa `new Date()` para expiración de tokens, fuera de alcance).
- [x] Colección completa de Postman ejecutada con Newman (`npx newman@6`) contra `./mvnw spring-boot:run` (`dev`, base recién iniciada), sin fallos y con las mismas cifras de requests que antes del refactor (CA-06).
- [x] Comprobación en la app real: registro por API y por MVC (`/mvc/auth/register`) crea la cuenta con la fecha de hoy en Bogotá; login y pantallas del MVC siguen funcionando.
- [x] Swagger: `/swagger-ui/index.html` responde 200 y el descriptor lista 93 operaciones (el refactor no toca controladores).
- [x] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan §1).
- [x] Informe `tasks/refactor-business-clock-report.md` completo (análisis de reutilización, bitácora, resultados, hallazgos); estados de spec, plan y tasks → `Implementado`.

**Commit:** `chore(refactor-business-clock): verify feature (refactor-business-clock T09)` (solo si hubo cambios)
