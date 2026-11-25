# Plan: Menos contextos de Spring en las pruebas de controladores REST

| Campo | Valor |
|-------|-------|
| Slug | `refactor-test-contexts` |
| Spec | [`specs/refactor-test-contexts.md`](../specs/refactor-test-contexts.md) |
| Responsable | A — Jhostin |
| Rama | `feature/refactor-test-contexts` (desde `develop`) |
| Estado | Implementado |
| Última actualización | 2026-11-24 |

## 1. Resumen y trazabilidad

Solo se tocan pruebas. Se crea una clase base abstracta, `RestControllerMockTestBase`, que lleva `@SpringBootTest`, `@AutoConfigureMockMvc` y **una sola** anotación `@MockitoBean` a nivel de clase con los 10 servicios (`@MockitoBean(types = {...})`). Las nueve clases la extienden, dejan de declarar `@SpringBootTest`, `@AutoConfigureMockMvc` y sus `@MockitoBean`, y reciben el mock con `@Autowired` en el **mismo campo, con el mismo nombre y tipo** que ya tienen. Así el cuerpo de los 191 `@Test` no cambia ni una línea y las nueve comparten un contexto. Las tres `@SpringBootTest` sin MockMvc reciben `@AutoConfigureMockMvc` y pasan a compartir el contexto de servicios reales. Se mide antes y después y se decide con datos.

**Comprobado antes de planear** (prueba desechable, ya borrada): un `@MockitoBean(types = {...})` en una clase base abstracta, con `@Autowired` en las subclases, (a) inyecta el mock, (b) arranca **un solo** contexto para dos clases distintas (una sola línea `Started …`, mismo `ApplicationContext`) y (c) reinicia el mock tras cada prueba (la segunda prueba vio el stub de la primera ya borrado).

| HU | Qué la cubre | Dónde |
|----|--------------|-------|
| HU-01 Un solo contexto | `RestControllerMockTestBase` y la herencia de las nueve clases | §2, §6 |
| HU-02 Mocks aislados | `MockReset.AFTER` por defecto de `@MockitoBean`; verificación de ausencia de configuración estática | §8 |
| HU-03 Medir | Protocolo de medición y registro en el informe | §8, §10 |
| HU-04 Sin pérdida | Mismas pruebas, mismo conteo, cobertura sin bajar, diff solo de anotaciones | §8 |
| HU-05 Tres clases sin MockMvc | `@AutoConfigureMockMvc` en las tres | §6 |

| Criterio | Dónde se verifica |
|----------|-------------------|
| CA-01, CA-02, CA-03 | Revisión del diff y `grep` (§8, «Comprobaciones de estructura») |
| CA-04, CA-19 | Conteo de `Started … in … seconds` antes y después (§8, «Medición») |
| CA-05, CA-13, CA-14 | Las 9 clases pasan sin cambios de cuerpo; conteo de pruebas (XML de Surefire) antes y después |
| CA-06, CA-07, CA-08, CA-09 | Prueba desechable de aislamiento + la suite completa en verde (§8) |
| CA-10, CA-11, CA-12 | Mediciones del informe |
| CA-15 | `jacoco.csv` antes y después |
| CA-16 | `git diff --stat develop` |
| CA-17, CA-18 | Revisión del diff de las tres clases y su ejecución |

## 2. Contrato de la API

**No cambia.** No hay endpoints, DTOs ni permisos nuevos. El descriptor `/v3/api-docs` y la colección de Postman quedan intactos.

## 3. DTOs

No aplica.

## 4. Mappers

No aplica.

## 5. Repositorios

No aplica.

## 6. Clases de prueba

### 6.1 La base común

`src/test/java/com/icesi/controller/rest/RestControllerMockTestBase.java` (abstracta, con visibilidad de paquete: las nueve clases están en el mismo paquete):

```java
@SpringBootTest
@AutoConfigureMockMvc
@MockitoBean(types = {
        IAcademicProgramService.class, IFinancialAccountTypeService.class, IBudgetService.class,
        ICategoryService.class, ICurrencyService.class, IFinancialAccountService.class,
        IBalanceService.class, IRecurringTransactionService.class, IReportService.class,
        ITransactionService.class})
abstract class RestControllerMockTestBase {
}
```

Con un Javadoc que explique el porqué: la configuración de contexto debe ser idéntica para todas las subclases; **no** se agregan propiedades, perfiles, `@Import` ni más `@MockitoBean` en las subclases; un servicio nuevo que se quiera simular se agrega a `types` (y se vuelve a medir). No hay campos en la base: los mocks se piden con `@Autowired` en la subclase.

### 6.2 Las nueve clases (`controller/rest`)

| Clase | Campo(s) que conservan nombre y tipo | Cambio |
|-------|--------------------------------------|--------|
| `AcademicProgramRestControllerTest` | `IAcademicProgramService service` | `extends RestControllerMockTestBase`; se quitan `@SpringBootTest`, `@AutoConfigureMockMvc`; `@MockitoBean` → `@Autowired` |
| `AccountTypeRestControllerTest` | `IFinancialAccountTypeService service` | ídem |
| `BudgetRestControllerTest` | `IBudgetService budgetService` | ídem |
| `CategoryRestControllerTest` | `ICategoryService service` | ídem |
| `CurrencyRestControllerTest` | `ICurrencyService service` | ídem |
| `FinancialAccountRestControllerTest` | `IFinancialAccountService service`, `IBalanceService balanceService` | ídem (dos campos) |
| `RecurringTransactionRestControllerTest` | `IRecurringTransactionService recurringService` | ídem |
| `ReportRestControllerTest` | `IReportService reportService` | ídem |
| `TransactionRestControllerTest` | `ITransactionService transactionService` | ídem |

El `@Autowired MockMvc mockMvc` de cada clase se queda igual. Se conservan `@DisplayName`, constantes, métodos auxiliares y todos los casos. Se eliminan los imports que queden sin uso (`SpringBootTest`, `AutoConfigureMockMvc`, `MockitoBean`).

### 6.3 Las tres clases sin MockMvc (HU-05)

| Clase | Cambio |
|-------|--------|
| `FinanzasPersonalesApplicationTests` | Agregar `@AutoConfigureMockMvc` (import `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`) |
| `util/BusinessClockTest` | ídem |
| `repository/AccessAccountSearchIntegrationTest` | ídem |

Con eso su configuración queda igual a la de las 18 clases de servicios reales (`@SpringBootTest` + `@AutoConfigureMockMvc`, sin propiedades ni mocks) y comparten su contexto. Ningún caso ni aserción cambia.

## 7. Seguridad y configuración

Ninguno. No se toca `src/main`, `application*.properties`, `pom.xml` ni las cadenas de seguridad. `conventions.md` («Pruebas») recibe una viñeta (§11).

## 8. Estrategia de pruebas

No se agregan ni se quitan casos: el número de pruebas ejecutadas es el mismo antes y después (CA-13). Lo que se verifica:

### Medición (HU-03; CA-04, CA-10, CA-11, CA-12, CA-15, CA-19)

Protocolo único, aplicado antes de cambiar nada (en `develop`, con la spec y el plan ya presentes) y otra vez al terminar, con las mismas condiciones (misma máquina, sin otra carga):

| Medida | Cómo | Dónde se anota |
|--------|------|----------------|
| Tiempo total | 3 ejecuciones de `./mvnw clean test` (sin `-q`, salida completa a un archivo cada vez); se toma la línea `Total time:` de Maven y se calcula la **mediana** | Tabla del informe con las 3 mediciones y la mediana (antes y después) |
| Contextos arrancados | `grep -c "Started .* in [0-9.]* seconds"` sobre la salida completa de cada ejecución (cuenta contextos `@SpringBootTest` y `@DataJpaTest`) | Ídem |
| Pruebas ejecutadas | Suma de `<testcase>` de `target/surefire-reports/TEST-*.xml`; sin fallos, errores ni omitidas | Ídem |
| Cobertura | Una ejecución de `./mvnw clean verify`; totales de instrucciones y ramas (cubiertas y perdidas) de `target/site/jacoco/jacoco.csv` | Ídem; tolerancia 0 |

Criterio de reversión (C-01): si la mediana del tiempo después **no es menor** que la de antes, el informe lo documenta y propone revertir (los commits son independientes, ver §10). Con ese criterio el ruido puede dar un falso «mejor», por eso el informe muestra las seis mediciones y no solo la mediana. Si los contextos bajan menos de 9 pero al menos 8, el informe explica por qué; si bajan menos de 8, el cierre falla.

### Comprobaciones de estructura (CA-01, CA-02, CA-03, CA-16, CA-17)

- `grep -rn "@MockitoBean" src/test/java/com/icesi/controller/rest` solo encuentra la base.
- `grep -rln "RestControllerMockTestBase"` encuentra las nueve clases y ninguna otra.
- `grep -n "@SpringBootTest\|@AutoConfigureMockMvc" ` en las nueve clases: sin resultados.
- `git diff --stat develop`: solo `src/test/**`, `.claude/**` y `AGENTS.md`; nada en `src/main`, `pom.xml`, `data.sql`, `src/test/postman` ni en las clases fuera de alcance (las 18 con servicios reales, `RestCorsConfiguredOriginsTest`, las dos de concurrencia y las `@DataJpaTest`).
- Diff de cada una de las nueve clases: solo `extends`, los imports y las anotaciones de la clase y de los campos de servicio; el resto de líneas idéntico (CA-14).

### Aislamiento de mocks (HU-02; CA-06, CA-07, CA-08, CA-09)

- **Reinicio:** `@MockitoBean` usa `MockReset.AFTER` por defecto; se comprobó con la prueba desechable (el stub de una prueba no es visible en la siguiente). Se repite al implementar con dos clases reales sobre la base y se borra antes del commit para no cambiar el número de pruebas.
- **Configuración fuera de métodos de prueba (CA-08):** `grep -n "@BeforeAll\|@AfterAll"` y campos `static` no constantes en las nueve clases: hoy ninguno. Si apareciera alguno, se mueve a `@BeforeEach`.
- **Servicios reales que pasan a simulados (CA-09):** las nueve clases solo usan `MockMvc` y el mock propio; los otros nueve servicios de la base nunca los ejercitaba su controlador. Se confirma con la ejecución de las nueve clases en verde, con `verifyNoInteractions` y demás verificaciones intactas.
- **Orden de clases:** JUnit no garantiza el orden; la suite completa debe pasar al menos dos veces seguidas (las tres de la medición) sin fallos.

## 9. Datos falsos

Ninguno. Las clases siguen usando sus constantes y fábricas locales y `TestSecurityUsers`.

## 10. Postman

No aplica: no se cambia ningún endpoint ni la colección.

**Reversibilidad:** el trabajo se divide en commits independientes (base y nueve clases; tres clases sin MockMvc; documentación), de modo que si la medición no justifica el cambio se puede revertir con `git revert` sin tocar nada más.

## 11. Riesgos y decisiones

- **`@MockitoBean(types = {...})` a nivel de clase en lugar de campos en la base:** los campos obligarían a nombres distintos por servicio (hoy cinco clases usan `service` con tipos diferentes) y a renombrar referencias en los cuerpos de las pruebas, lo que contradice CA-14 y deja un diff enorme. Con la anotación de clase cada subclase solo cambia `@MockitoBean` por `@Autowired`. Alternativa descartada: campos `protected` en la base con alias en `@BeforeEach` (frágil y más código).
- **Las nueve clases pasan a ver los 10 servicios como mocks:** ninguna ejercita los otros nueve (su controlador solo depende del suyo); el riesgo es que un bean real use un servicio ahora simulado en un camino que una de las nueve pruebe. No se espera; la ejecución en verde lo confirma. Si apareciera, se separa esa clase en otro contexto.
- **Un contexto más grande:** la base simula servicios que una clase no necesita; costo despreciable frente a arrancar un contexto.
- **Costo de un servicio nuevo:** quien agregue un controlador con servicio simulado debe añadirlo a `types`; si en cambio declara su propio `@MockitoBean`, vuelve a crear un contexto aparte. Se documenta en `conventions.md` y en el Javadoc de la base.
- **`@AutoConfigureMockMvc` en las tres clases (C-04):** agrega la autoconfiguración de MockMvc a un contexto que no la usaba; efecto despreciable. Si una de ellas dependiera de un contexto sin MockMvc (no se espera), se revisa y se devuelve a su configuración original.
- **Criterio de tiempo «cualquier reducción» (C-01):** puede validar una mejora que es ruido. Mitigación: tres mediciones por lado, mediana y las seis cifras visibles en el informe; la reducción de contextos (−9) es la señal principal.
- **Máximo de contextos en caché:** Spring conserva hasta 32 contextos; con menos contextos no hay presión nueva.
- **Cambios de memoria propuestos (se aplican en la tarea de documentación, con confirmación):**
  - `conventions.md` («Pruebas»): «Las pruebas de controlador REST con servicios simulados extienden `RestControllerMockTestBase` y piden el mock con `@Autowired`; no declaran `@MockitoBean` propios (un contexto por conjunto de mocks). Un servicio nuevo a simular se agrega a `types` de la base.»
  - `prd.md`: ajustar la redacción de la fila `refactor-test-contexts` («pruebas de controlador» → «pruebas de controlador y tres `@SpringBootTest` sin MockMvc»); pendiente de tu confirmación (queda anotado en la spec).
