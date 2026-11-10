# Plan: Reloj de negocio único (zona America/Bogota)

| Campo | Valor |
|-------|-------|
| Slug | `refactor-business-clock` |
| Spec | [`specs/refactor-business-clock.md`](../specs/refactor-business-clock.md) |
| Responsable | A — Jhostin (toca código de B y C; sus features `review-*` ya están en `develop`) |
| Rama | `feature/refactor-business-clock` |
| Estado | Implementado |
| Última actualización | 2026-11-09 |

## 1. Resumen y trazabilidad

Se crea un componente `BusinessClock` (paquete `util`) que es la única fuente de «hoy» y «mes en curso» en la zona `America/Bogota`. Envuelve un `java.time.Clock` que Spring inyecta, de modo que las pruebas pueden fijar la hora. Los siete servicios que calculan la fecha actual lo reciben por constructor y dejan de llamar a `LocalDate.now(...)` / `YearMonth.now(...)`. `PeriodPolicy.resolve` recibe el reloj en vez de leer la hora por su cuenta. Ningún endpoint, DTO, entidad ni columna cambia.

| HU | Endpoints | Qué lo cubre |
|----|-----------|--------------|
| HU-01 | Ninguno nuevo; los existentes conservan contrato | `BusinessClock.today()` y `currentMonth()` usados por `AccessAccountServiceImpl`, `TransactionServiceImpl`, `DebtServiceImpl`, `DebtPaymentServiceImpl`, `PlanContributionServiceImpl`, `SavingsPlanServiceImpl`, `ReportServiceImpl`, `BudgetServiceImpl` (vía `PeriodPolicy.resolve`) |
| HU-02 | — | `BusinessClock` con constructor público sobre un `Clock`; pruebas con `Clock.fixed(...)` |

| Criterio | Dónde se verifica (detalle en §8) |
|----------|-----------------------------------|
| CA-01 | `TransactionServiceImplTest`: a las 22:00 de Bogotá (03:00Z del día siguiente) rechaza D+1 y acepta D |
| CA-02 | `AccessAccountServiceImplTest`: los dos métodos fijan la fecha D; `AuthRestControllerRegisterTest` en integración |
| CA-03 | `DebtPaymentServiceImplTest`, `PlanContributionServiceImplTest` |
| CA-04 | `ReportServiceImplTest`, `BudgetServiceImplTest`, `PeriodPolicyTest` (cambio de mes a las 23:30 de Bogotá del último día) |
| CA-05 | `SavingsPlanServiceImplTest` |
| CA-06, CA-09 | `./mvnw clean verify` completo y colección de Postman completa en Newman sin cambios |
| CA-07 | `BusinessClockTest` y los casos límite (23:59 / 00:00) de cada servicio |
| CA-08 | Pruebas de servicio con reloj fijo; pruebas de integración que comparan con `BusinessClock` (ver §8) |

## 2. Contrato de la API

Sin cambios. No hay endpoints nuevos ni modificados; los códigos HTTP y cuerpos se conservan (RN-04, CA-06).

## 3. DTOs

Ninguno.

## 4. Mappers

Ninguno.

## 5. Repositorios

Ninguno.

## 6. Servicios y componentes

### 6.1 `BusinessClock` (nuevo, `com.icesi.util`)

```java
@Component
public class BusinessClock {

    public static final ZoneId ZONE = ZoneId.of("America/Bogota");   // única definición de la zona (RN-01, RN-06)

    private final Clock clock;

    public BusinessClock(Clock clock) { this.clock = clock.withZone(ZONE); }

    public LocalDate today()        { return LocalDate.now(clock); }
    public YearMonth currentMonth() { return YearMonth.now(clock); }
}
```

- `clock.withZone(ZONE)` garantiza que, aunque alguien registre un `Clock` en otra zona, el negocio siga midiendo en Bogotá.
- Sin estado mutable y sin `@Transactional`.

### 6.2 `ClockConfig` (nuevo, `com.icesi.config`)

```java
@Configuration
public class ClockConfig {
    @Bean
    public Clock clock() { return Clock.systemUTC(); }   // la zona de negocio la aplica BusinessClock
}
```

Es el único lugar de producción que toca la hora del sistema (junto con `JwtService`, que mide instantes de expiración, no fechas de negocio, y queda fuera).

### 6.3 `PeriodPolicy` (modificar)

| Cambio | Detalle |
|--------|---------|
| Se elimina `BUSINESS_ZONE` | Pasa a `BusinessClock.ZONE`. Un solo lugar (RN-02). |
| `resolve(Integer month, Integer year)` → `resolve(Integer month, Integer year, BusinessClock clock)` | El mes y año faltantes salen de `clock.currentMonth()`. Mismo resultado y mismas excepciones que antes. |
| `validate` | Sin cambios. |

### 6.4 Servicios que migran

Todos añaden `private final BusinessClock clock;` (el constructor lo genera `@RequiredArgsConstructor`; `AccessAccountServiceImpl` y los demás no tienen otros constructores).

| Servicio | Sitio actual | Pasa a |
|----------|--------------|--------|
| `AccessAccountServiceImpl` | `LocalDate.now()` en `registerStudentOrStaff` (línea 61) y `createAdminAccount` (línea 111) | `clock.today()` |
| `TransactionServiceImpl` (línea 177) | `LocalDate.now(PeriodPolicy.BUSINESS_ZONE)` | `clock.today()` |
| `DebtServiceImpl.getSummary` (línea 40) | `LocalDate.now(ZoneId.of("America/Bogota"))` | `clock.today()` |
| `DebtPaymentServiceImpl` (línea 125) | `LocalDate.now(BUSINESS_ZONE)` con constante propia | `clock.today()`; se elimina la constante |
| `PlanContributionServiceImpl` (línea 131) | zona en línea | `clock.today()` |
| `SavingsPlanServiceImpl` (líneas 73 y 170) | zona en línea | `clock.today()` |
| `ReportServiceImpl` (línea 56) y `PeriodPolicy.resolve` (líneas 77 y 148) | `LocalDate.now(PeriodPolicy.BUSINESS_ZONE)` y `resolve(m, y)` | `clock.today()` y `PeriodPolicy.resolve(m, y, clock)` |
| `BudgetServiceImpl` (líneas 117 y 138) | `PeriodPolicy.resolve(m, y)` | `PeriodPolicy.resolve(m, y, clock)` |

Reglas aplicadas: RN-02 (única fuente), RN-04 (no cambia ninguna regla ni mensaje), RN-05 (fecha de movimiento no posterior a hoy). Las transacciones, excepciones y mensajes quedan como están.

### 6.5 Alcance MVC (C-03)

`AccessAccountServiceImpl` también lo usa el registro del MVC. El cambio es solo de dónde sale la fecha: no se toca `controller/mvc`, `templates/` ni la cadena `@Order(2)`. **Excepción explícita a la regla «no modificar el MVC»**: la tarea que modifica ese servicio lo declara, y debe verificarse que las pruebas MVC siguen en verde.

## 7. Seguridad y configuración

- Se agrega `ClockConfig` (bean `Clock`). Sin propiedades nuevas, sin cambios en `WebSecurityConfig` y sin tocar `user.timezone` (C-04).
- Efecto en el contexto de Spring: un bean más (`Clock`) y un componente (`BusinessClock`). Los `@SpringBootTest` existentes lo cargan sin cambios.
- Los `@WebMvcTest` o `@DataJpaTest` no cargan servicios, así que no necesitan el bean (verificar al implementar; si alguno falla por `BusinessClock` ausente, se añade `@Import`).

## 8. Estrategia de pruebas

**Convención para pruebas unitarias con Mockito.** En cada `*ServiceImplTest` de los servicios migrados se agrega un reloj fijo como espía, que `@InjectMocks` inyecta por constructor:

```java
@Spy
private BusinessClock clock = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));
// 03:00Z = 22:00 del 14 de marzo en Bogotá: UTC ya está en el día siguiente
```

Los métodos auxiliares que hoy calculan «hoy» (`today()` de `DebtPaymentServiceImplTest` y `TransactionServiceImplTest`, los `LocalDate.now(...)` de las demás) pasan a leer `clock.today()`. Se reemplazan, no se borran, las aserciones existentes (CA-09).

**`BusinessClockTest`** (`src/test/java/com/icesi/util/`, nueva)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `ZONE` es `America/Bogota` | RN-01, RN-06 | igual a `ZoneId.of("America/Bogota")` (reemplaza la aserción que estaba en `PeriodPolicyTest`) |
| `today()` a las 03:00Z (22:00 Bogotá) | CA-01, CA-07 | el día anterior al de UTC |
| `today()` a las 04:59Z / 05:00Z del día siguiente | CA-07 | 23:59 → día D; 00:00 → día D+1 |
| `currentMonth()` el último día del mes a las 23:30 de Bogotá (04:30Z del mes siguiente en UTC) | CA-04, CA-07 | el mes que termina |
| Un `Clock` en otra zona se normaliza | RN-06 | mismo resultado que con UTC |
| El bean `Clock` y `BusinessClock` se cargan en el contexto (`@SpringBootTest`) | HU-02 | `BusinessClock.today()` coincide con `LocalDate.now(ZONE)` |

**`NoDirectClockUsageTest`** (`src/test/java/com/icesi/util/`, nueva): recorre `src/main/java/com/icesi/service` y falla si alguna clase llama `LocalDate.now`, `LocalDateTime.now`, `YearMonth.now`, `Instant.now` o `ZoneId.of`. Protege RN-02 hacia adelante (también para los features de Daniel y Juan José).

**`PeriodPolicyTest`** (modificar)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `resolve(null, null, clock)` con reloj fijo | CA-04 | mes y año de «hoy (negocio)» |
| `resolve(3, null, clock)` y `resolve(null, 2025, clock)` | CA-04 | completa solo lo faltante |
| `resolve(null, null, clock)` en el cambio de mes de Bogotá | CA-04, CA-07 | no avanza al mes siguiente hasta las 00:00 de Bogotá |
| `resolve(2, 2025, clock)` | RN-04 | `2025-02`, sin importar el reloj |

**Servicios** (`src/test/java/com/icesi/mocks/`): a cada clase se le agrega el espía y, además de ajustar lo existente, los casos límite:

| Clase | Casos nuevos | Cubre |
|-------|--------------|-------|
| `AccessAccountServiceImplTest` | `registerStudentOrStaff` y `createAdminAccount` sin fecha → fecha D con reloj a las 22:00 de Bogotá (UTC en D+1); con fecha ya informada se conserva | CA-02, CA-07 |
| `TransactionServiceImplTest` | fecha D+1 rechazada y fecha D aceptada a las 22:00 de Bogotá; fecha D aceptada a las 23:59 y D+1 a las 00:00 | CA-01, CA-07, RN-05 |
| `DebtServiceImplTest` | `getSummary` usa D como corte de vencidas/próximas a las 22:00 de Bogotá | CA-06, CA-07 |
| `DebtPaymentServiceImplTest` | abono con fecha D+1 rechazado, D aceptado, a las 22:00 de Bogotá | CA-03 |
| `PlanContributionServiceImplTest` | aporte con fecha D+1 rechazado, D aceptado | CA-03 |
| `SavingsPlanServiceImplTest` | meta anterior a D vencida y meta igual a D no vencida, a las 22:00 de Bogotá | CA-05 |
| `ReportServiceImplTest` | mes sin parámetros = mes de D; en el último día del mes a las 23:30 de Bogotá sigue siendo ese mes; ventana de 30 días de deudas desde D | CA-04, CA-07 |
| `BudgetServiceImplTest` | mes y año por defecto = los de D, también en el cambio de mes | CA-04 |

Los casos de `ReportServiceImplTest` y `BudgetServiceImplTest` que hoy calculan `YearMonth.now(...)` pasan a derivar su esperado de `clock.currentMonth()`.

**Pruebas de integración y de controlador** (sin servicio mockeado; comparan con la misma fuente en vez de con la hora del sistema):

| Clase | Cambio |
|-------|--------|
| `AuthRestControllerRegisterTest` (línea 81) | `LocalDate.now()` → `BusinessClock` inyectado (`today()`): hoy esperaba la zona del servidor |
| `DebtSummaryRestControllerTest` (línea 31), `SavingsPlanRestControllerTest` (línea 151) | `ZoneId.of("America/Bogota")` → `BusinessClock.ZONE` (o el bean inyectado) |
| `DebtRestControllerTest`, `DebtPaymentRestControllerTest` | solo fixtures de `registrationDate`: `LocalDate.now()` → `BusinessClock` inyectado, por consistencia |
| `DebtPaymentConcurrencyTest`, `PlanContributionConcurrencyTest` (`repository/`) | `ZoneId.of("America/Bogota")` → `BusinessClock.ZONE` |

**Fuera de la cirugía de esta tarea (sin cambio, con justificación):** las pruebas `@DataJpaTest` de repositorio (`PlanContributionRepositoryTest`, `PlanParticipantRepositoryTest`, `SavingsPlanRepositoryTest`) y `DebtMapperTest` / `DebtPaymentMapperTest` / `SavingsPlanMapperTest` usan `LocalDate.now()` solo para armar datos; ningún servicio las evalúa ni las comparan con una regla de negocio, por lo que no dependen de la hora a la que corren. Se dejan como están para limitar el diff. Si alguna se vuelve inestable, se registra en el informe.

**Límite conocido (CA-08).** Las pruebas de integración usan el reloj real de `BusinessClock`; sin reloj fijo, entre el cálculo de la prueba y el del servicio puede pasar la medianoche de Bogotá (una ventana de milisegundos). Se acepta: fijar un `Clock` en el contexto completo exigiría contextos adicionales de Spring, que es justo lo que ataca `refactor-test-contexts`. Los casos de frontera horaria se prueban en las unitarias con reloj fijo.

## 9. Datos falsos

**Fixtures de prueba:** `Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC)` como instante base (22:00 del 14 de marzo en Bogotá). Otros instantes límite:

| Instante UTC | Hora en Bogotá | Para qué |
|--------------|----------------|----------|
| `2026-03-15T04:59:59Z` | 23:59:59 del 14 | último segundo de D |
| `2026-03-15T05:00:00Z` | 00:00:00 del 15 | primer segundo de D+1 |
| `2026-04-01T04:30:00Z` | 23:30 del 31 de marzo | cambio de mes |

Sin cambios en `data.sql`.

## 10. Postman

Sin requests nuevos: el refactor no cambia ningún contrato. Verificación: la colección completa pasa en Newman contra `./mvnw spring-boot:run` (`dev`), igual que antes (240 requests / 0 fallos en la última medición de A; la cifra vigente de `develop` se registra en el informe al correrla).

## 11. Riesgos y decisiones

- **`Clock` como bean + `BusinessClock` como envoltorio**, en vez de un `Clock` suelto inyectado en cada servicio — con un `Clock` crudo cada servicio tendría que acordarse de pasar la zona (el error que dio origen al refactor); `BusinessClock` la aplica una vez.
- **Zona fija como constante pública `BusinessClock.ZONE`**, no propiedad (C-01) — `application.properties` no necesita una clave nueva y no hay estado de despliegue que se pueda configurar mal.
- **Componente de Spring, no clase estática** — un helper estático (`BusinessTime.today()`) no se puede fijar por prueba sin `mockStatic`, que es frágil y no cumple HU-02.
- **`@Spy` con reloj fijo en las pruebas de servicio** — `@Mock` obligaría a stubbear `today()` en cada prueba y dispararía `UnnecessaryStubbingException` donde el método no se llama; el espía con instancia real no tiene ese costo.
- **`PeriodPolicy.resolve` cambia de firma** — afecta solo a `BudgetServiceImpl` y `ReportServiceImpl` y sus pruebas (`PeriodPolicyTest`); la alternativa de dejar `resolve` leyendo la hora por su cuenta mantendría una segunda fuente de «hoy».
- **Cambia código de B y C** (servicios de movimientos, presupuestos, reportes, deudas y planes): ya están en `develop`, así que no hay conflicto con sus ramas actuales; aun así hay que avisarles, porque cualquier rama suya que agregue `LocalDate.now(...)` en un servicio fallará `NoDirectClockUsageTest` (es el objetivo).
- **Rama `feature/refactor-business-clock`**: no sigue el patrón `feature/rest-<feature>` que verifica `sdd-implement` en el paso 0 (igual que `feature/rest-docs`); se acepta por ser un refactor transversal, no un feature REST.
- **`JwtService` usa `new Date()`** para emitir y vencer tokens — es un instante absoluto, independiente de la zona; queda fuera y `NoDirectClockUsageTest` solo escanea `service/`.
- **Contradicción menor con la memoria**: `architecture.md` dice «Las fechas usan America/Bogota» sin indicar de dónde salen; al implementar se actualizan `architecture.md` (componente `BusinessClock`/`ClockConfig`) y `conventions.md` (§Pruebas: cómo fijar la hora, y la regla de no usar `LocalDate.now` en servicios). Se propone el cambio aquí y se aplica en la tarea de cierre.
