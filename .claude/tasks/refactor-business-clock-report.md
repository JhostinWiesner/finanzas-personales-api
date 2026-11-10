# Informe de implementación: Reloj de negocio único (zona America/Bogota)

| Campo | Valor |
|-------|-------|
| Slug | `refactor-business-clock` |
| Rama | `feature/refactor-business-clock` (no sigue el patrón `feature/rest-<feature>`; aceptado en el plan §11) |
| Fecha de inicio | 2026-11-09 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `PeriodPolicy.validate` | `util/` | Sin cambios |
| `ValidationException` y mensajes existentes | `exception/` | RN-04: no cambia ningún mensaje ni código HTTP |
| Patrón `@ExtendWith(MockitoExtension.class)` + `@InjectMocks` | `src/test/java/com/icesi/mocks/` | Se suma un `@Spy BusinessClock` con reloj fijo |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `PeriodPolicy` | `util/` | Pierde `BUSINESS_ZONE`; `resolve` recibe el reloj |
| Ocho servicios con fecha | `service/impl/` | Reciben `BusinessClock` por constructor |
| Pruebas `@DataJpaTest` que importan servicios | `repository/TransactionFindAllFiltersTest`, `BudgetFindAllFiltersTest` | `@Import` de `BusinessClock` y `ClockConfig` (previsto en el plan §7) |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `BusinessClock` y `ClockConfig` | No existía ninguna fuente común de «hoy»: la zona estaba repetida en cinco clases |

### Contradicciones entre el código y la memoria

- `architecture.md` dice que las fechas usan America/Bogota sin indicar de dónde salen; se actualiza en T08.
- La spec decía «11 clases de prueba»; el barrido real encontró más sitios (ver plan §8). Ya corregido en la clarificación.

### Impacto en el plan

- Ninguno. Solo se agregaron a las tareas T02 y T03 los `@DataJpaTest` que importan servicios, como preveía el plan §7.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | pendiente | 3 (`BusinessClock`, `ClockConfig`, `BusinessClockTest`) | 8 | Ninguna |
| T02 | pendiente | 3 (`TransactionServiceImpl`, su prueba, `TransactionFindAllFiltersTest`) | 4 (D+1 rechazado y D aceptado a las 22:00; 23:59:59; 00:00:00) | Se agregó `TransactionFindAllFiltersTest` (`@Import` del reloj), previsto en el plan §7 |
| T03 | pendiente | 7 (`PeriodPolicy`, `BudgetServiceImpl`, `ReportServiceImpl`, `PeriodPolicyTest`, `BudgetServiceImplTest`, `ReportServiceImplTest`, `BudgetFindAllFiltersTest`) | 5 (cambio de mes y ventana de 30 días) | Se agregó `BudgetFindAllFiltersTest`; la aserción de zona de `PeriodPolicyTest` ahora referencia `BusinessClock.ZONE` |
| T04 | pendiente | 3 (`AccessAccountServiceImpl`, `AccessAccountServiceImplTest`, `AuthRestControllerRegisterTest`) | 2 (registro y alta de admin sin fecha a las 22:00 de Bogotá) | Excepción C-03 al MVC: solo cambia la fuente de la fecha; sin tocar `controller/mvc`, plantillas ni `@Order(2)` |
| T05 | pendiente | 8 (`DebtServiceImpl`, `DebtPaymentServiceImpl`, `DebtServiceImplTest`, `DebtPaymentServiceImplTest`, `DebtSummaryRestControllerTest`, `DebtRestControllerTest`, `DebtPaymentRestControllerTest`, `DebtPaymentConcurrencyTest`) | 3 (corte de vencidas en D; abono D+1 rechazado y D aceptado) | `DebtServiceImplTest` no tenía prueba del camino feliz de `getSummary`; se agregó la del corte por D |
| T06 | pendiente | 6 (`SavingsPlanServiceImpl`, `PlanContributionServiceImpl`, sus dos pruebas, `SavingsPlanRestControllerTest`, `PlanContributionConcurrencyTest`) | 5 (meta D no vencida y D-1 vencida; creación con meta D/D-1; aporte D+1 rechazado y D aceptado) | Ninguna |

| T07 | pendiente | 1 (`NoDirectClockUsageTest`) | 2 | Comprobación manual: un `LocalDate.now()` temporal en `DebtServiceImpl` hizo fallar la prueba señalando `DebtServiceImpl.java:40`; se revirtió |
| T08 | pendiente | 3 (`architecture.md`, `conventions.md`, `AGENTS.md`) | — | Ninguna |
| T09 | pendiente | — (verificación; informe y estados) | — | Ninguna |

Pruebas totales tras cada tarea con `./mvnw clean test`: T01 1852, T02 1856, T03 1861, T04–T05 1866, T06 1871, T07 1873; 0 fallos.

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Cobertura (JaCoCo) | `BusinessClock` 6/6 líneas, `ClockConfig` 2/2, `PeriodPolicy` 9/9 |
| Pruebas totales / nuevas | 1873 / 29 (1844 al iniciar el feature) |
| Colección de Postman con Newman (`./mvnw spring-boot:run`, `dev`, base recién iniciada) | 371 requests, 371 scripts, 944 aserciones, 0 fallos |
| Registro por API (`POST /rest/public/auth/register`) | `registrationDate` = 2026-11-09 |
| Registro por MVC (`POST /mvc/auth/register` con CSRF) | 302 hacia `/mvc/auth/login`; la cuenta inicia sesión por la API y `GET /rest/me` devuelve `registrationDate` = 2026-11-09 |
| Swagger | `/swagger-ui/index.html` 200; el descriptor lista 93 operaciones |
| MVC sin regresiones | OK: pruebas MVC sin modificar y registro real por MVC |

## 4. Trazabilidad final

| HU / CA / RN | Qué lo cubre | Prueba(s) |
|--------------|--------------|-----------|
| HU-01, RN-02 | `BusinessClock` en los ocho servicios | `NoDirectClockUsageTest` |
| CA-01, RN-05 | Movimientos | `TransactionServiceImplTest` (22:00, 23:59:59, 00:00:00) |
| CA-02 | Registro API y MVC | `AccessAccountServiceImplTest`, `AuthRestControllerRegisterTest`; registro real por MVC |
| CA-03 | Abonos y aportes | `DebtPaymentServiceImplTest`, `PlanContributionServiceImplTest` |
| CA-04 | Reportes y presupuestos | `PeriodPolicyTest`, `ReportServiceImplTest`, `BudgetServiceImplTest` |
| CA-05 | Meta vencida | `SavingsPlanServiceImplTest` |
| CA-06, CA-09 | Sin regresiones, sin pruebas eliminadas | `clean verify` y Newman |
| HU-02, CA-07 | Hora controlada | `BusinessClockTest` y los casos límite de cada servicio |
| CA-08 | Pruebas estables a cualquier hora | unitarias con reloj fijo; integración con `BusinessClock.ZONE` |
| RN-01, RN-06 | Zona fija | `BusinessClockTest.zoneIsBogota`, `PeriodPolicyTest` |
| RN-03, RN-04 | Sin cambios de modelo, mensajes ni códigos | `clean verify` y Newman |

## 5. Hallazgos y pendientes

- **La máquina de desarrollo ya corre en zona Bogotá** (los logs llevan `-05:00`), así que el registro real por API y MVC no distingue por sí solo entre la zona del servidor y la de negocio. La prueba que sí lo distingue es la unitaria con reloj fijo a las 22:00 de Bogotá (UTC en D+1). Conviene una comprobación en el Tomcat del laboratorio si corre en UTC.
- **Cifras de Newman no comparables con la medición anterior** (240 requests): `develop` ya trae los features de Daniel y Juan José. No se midió una línea base previa al refactor en esta rama; el criterio fue 0 fallos.
- **Frontera de medianoche en integración (CA-08):** las pruebas de integración usan el reloj real; queda una ventana de milisegundos alrededor de las 00:00 de Bogotá. Fijar el reloj en el contexto completo se deja a `refactor-test-contexts`.
- **Pruebas que se dejaron con `LocalDate.now()`** por no depender de reglas de negocio: `@DataJpaTest` de repositorio y de mappers (plan §8).
- **Ramas de B y C:** cualquier rama que agregue `LocalDate.now(...)` en `service/` fallará `NoDirectClockUsageTest`; es el objetivo, pero conviene avisarles.

## 6. Cambios en la memoria

- `architecture.md`: `ClockConfig` en `config`, `BusinessClock` en `util`, `PeriodPolicy` sin zona propia y la nota de «Datos calculados» sobre `BusinessClock`.
- `conventions.md`: regla de no leer la hora del sistema en servicios (con `NoDirectClockUsageTest`) y cómo fijar la hora en las pruebas (`@Spy BusinessClock`, `@Import` en `@DataJpaTest`).
- `AGENTS.md`: fila de `refactor-business-clock` con el estado final.
