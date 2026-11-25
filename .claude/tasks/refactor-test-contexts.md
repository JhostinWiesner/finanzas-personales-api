# Tasks: Menos contextos de Spring en las pruebas de controladores REST

| Campo | Valor |
|-------|-------|
| Slug | `refactor-test-contexts` |
| Plan | [`plan/refactor-test-contexts.md`](../plan/refactor-test-contexts.md) |
| Responsable | A — Jhostin |
| Rama | `feature/refactor-test-contexts` (desde `develop`) |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`refactor-ownership-lookup` y `rest-cors` ya están en `develop`) |

Refactor **solo de pruebas**: no se toca `src/main`, `pom.xml`, `data.sql`, la colección de Postman ni las clases fuera de alcance (las 18 con servicios reales, `RestCorsConfiguredOriginsTest`, las dos pruebas de concurrencia y las `@DataJpaTest`). No se borra ni deshabilita ninguna prueba y no cambia ninguna aserción: el número de pruebas ejecutadas es el mismo antes y después. Cada tarea deja el build en verde. Por preferencia de la persona (memoria `feedback_no-commits`), el agente no hace `git commit` ni `git push` salvo que se lo pida expresamente; al terminar una tarea la marca `[x]` y deja sugerido el mensaje de commit.

**Protocolo de medición** (se usa en T01 y T04, siempre igual y sin otra carga en la máquina): 3 ejecuciones de `./mvnw clean test` **sin `-q`**, cada una con la salida completa a un archivo (por ejemplo en el directorio temporal de la sesión); de cada una se toman la línea `Total time:` de Maven (se calcula la mediana de las 3), el número de contextos (`grep -c "Started .* in [0-9.]* seconds"`) y el número de pruebas (suma de `<testcase>` en `target/surefire-reports/TEST-*.xml`, con 0 fallos, errores y omitidas). Una ejecución aparte de `./mvnw clean verify` da la cobertura: totales de instrucciones y ramas (cubiertas y perdidas) de `target/site/jacoco/jacoco.csv`.

## Progreso

- [x] T01 — Rama y línea base (medición previa)
- [x] T02 — Base común y las nueve clases de controlador
- [x] T03 — `@AutoConfigureMockMvc` en las tres `@SpringBootTest` sin MockMvc [P]
- [x] T04 — Medición posterior y decisión
- [x] T05 — Documentación: `conventions.md` y `prd.md`
- [x] T06 — Verificación final

Orden: T01 primero (la medición previa debe hacerse antes de cambiar nada). T02 y T03 son independientes entre sí `[P]` (archivos distintos), pero ambas después de T01. T04 después de T02 y T03. T05 solo si T04 decide conservar el cambio. T06 al final.

---

## T01 — Rama y línea base (medición previa)

**Cubre:** §8 («Medición») del plan; HU-03; CA-10; RN-07
**Depende de:** —

**Archivos**

- `[nuevo]` `.claude/tasks/refactor-test-contexts-report.md` (análisis de reutilización y medición previa)

**Cambios**

- Crear la rama `feature/refactor-test-contexts` desde `develop` (los documentos sin commitear viajan con ella).
- Con el código sin tocar, aplicar el protocolo de medición: 3 ejecuciones de `./mvnw clean test` (tiempo de cada una y mediana, contextos arrancados, pruebas ejecutadas) y una de `./mvnw clean verify` (cobertura). Anotar las cifras en el informe, junto con el comando exacto y la fecha.
- Comprobar en el código lo que el plan da por supuesto y anotarlo: las nueve clases sin `@BeforeAll`/`@AfterAll` ni campos estáticos no constantes (CA-08), y que ninguna usa los otros nueve servicios reales (CA-09).
- Escribir en el informe el análisis de reutilización (qué se reutiliza: `@MockitoBean`, `@SpringBootTest`, `@AutoConfigureMockMvc`, `TestSecurityUsers`; qué se crea: la base) y los conteos de §3 de la spec (nueve clases, 191 `@Test`, 18 clases de servicios reales, tres sin MockMvc).

**Validación**

- El informe tiene las seis cifras de tiempo, los contextos, las pruebas y la cobertura previos, y todas las pruebas pasan. Si la línea base ya falla, detenerse y reportarlo antes de seguir.

**Commit:** `docs(test-contexts): add spec, plan, tasks and baseline (refactor-test-contexts T01)`

---

## T02 — Base común y las nueve clases de controlador

**Cubre:** §6.1 y §6.2 del plan; HU-01, HU-02; CA-01, CA-02, CA-03, CA-05, CA-06, CA-07, CA-08, CA-09, CA-14; RN-02, RN-03, RN-04
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/test/java/com/icesi/controller/rest/RestControllerMockTestBase.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/AcademicProgramRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/AccountTypeRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/BudgetRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/CategoryRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/CurrencyRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/FinancialAccountRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/RecurringTransactionRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/ReportRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/TransactionRestControllerTest.java`

**Cambios**

- `RestControllerMockTestBase`: clase abstracta con visibilidad de paquete, `@SpringBootTest`, `@AutoConfigureMockMvc` y un único `@MockitoBean(types = {...})` con los 10 servicios (`IAcademicProgramService`, `IFinancialAccountTypeService`, `IBudgetService`, `ICategoryService`, `ICurrencyService`, `IFinancialAccountService`, `IBalanceService`, `IRecurringTransactionService`, `IReportService`, `ITransactionService`). Sin campos. Javadoc con las reglas: configuración idéntica para todas las subclases, nada de propiedades, perfiles, `@Import` ni más `@MockitoBean` en las subclases, y los servicios nuevos se agregan a `types`.
- Cada una de las nueve clases: `extends RestControllerMockTestBase`; se quitan `@SpringBootTest` y `@AutoConfigureMockMvc`; cada campo `@MockitoBean` pasa a `@Autowired` **conservando nombre y tipo** (`service`, `budgetService`, `balanceService`, `recurringService`, `reportService`, `transactionService`...); se eliminan los imports sin uso. Ni un caso, aserción, constante ni método auxiliar cambia.
- Comprobación de aislamiento (desechable, no se commitea): una clase de prueba temporal con dos pruebas ordenadas sobre la base, la primera configura un mock y la segunda comprueba que llega reiniciado (CA-06); se borra antes de cerrar la tarea para no cambiar el número de pruebas.

**Validación**

- `./mvnw clean test` en verde, con **el mismo número de pruebas** que la línea base de T01.
- `grep -rn "@MockitoBean" src/test/java/com/icesi/controller/rest` solo encuentra la base; `grep -rn "@SpringBootTest\|@AutoConfigureMockMvc"` no encuentra nada en las nueve clases; `grep -rln "RestControllerMockTestBase"` encuentra exactamente las nueve más la base.
- `git diff` de cada clase muestra solo `extends`, imports y las anotaciones de la clase y de los campos de servicio.
- En la salida completa de un `clean test`, las nueve clases comparten una sola línea `Started …` (verlo formalmente en T04).

**Commit:** `test(controllers): share one Spring context among REST controller tests with mocked services (refactor-test-contexts T02)`

---

## T03 — `@AutoConfigureMockMvc` en las tres `@SpringBootTest` sin MockMvc [P]

**Cubre:** §6.3 del plan; HU-05; CA-17, CA-18; RN-09
**Depende de:** T01

**Archivos**

- `[modificar]` `src/test/java/com/icesi/FinanzasPersonalesApplicationTests.java`
- `[modificar]` `src/test/java/com/icesi/util/BusinessClockTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/AccessAccountSearchIntegrationTest.java`

**Cambios**

- Agregar `@AutoConfigureMockMvc` (import `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`) a las tres clases, junto a su `@SpringBootTest`. Nada más: ningún caso, aserción ni dato cambia.

**Validación**

- `./mvnw clean test` en verde, con el mismo número de pruebas que la línea base.
- `git diff` de las tres clases: solo el import y la anotación.

**Commit:** `test(contexts): reuse the shared Spring context in three SpringBootTest classes (refactor-test-contexts T03)`

---

## T04 — Medición posterior y decisión

**Cubre:** §8 («Medición») del plan; HU-03, HU-04; CA-04, CA-11, CA-12, CA-13, CA-15, CA-19; RN-05, RN-06, RN-07
**Depende de:** T02, T03

**Archivos**

- `[modificar]` `.claude/tasks/refactor-test-contexts-report.md`

**Cambios**

- Aplicar el mismo protocolo de T01 con el código final: 3 ejecuciones de `./mvnw clean test` (tiempo, mediana, contextos, pruebas) y una de `./mvnw clean verify` (cobertura). Anotar las cifras al lado de las previas.
- Comparar y decidir:
  - **Pruebas:** el mismo número, todas en verde (CA-13).
  - **Contextos:** baja esperada de 9; si baja menos de 9 pero al menos 8, explicar por qué; si baja menos de 8, el cierre falla y se investiga (CA-04, CA-19).
  - **Tiempo:** si la mediana de tiempo después **no es menor** que la de antes, documentarlo y proponer revertir (C-01, CA-12); mostrar las seis mediciones.
  - **Cobertura:** instrucciones y ramas totales no por debajo de la previa, tolerancia 0 (CA-15); si bajan, explicarlo.
- Escribir la decisión (conservar o revertir) y, si propone revertir, detener el flujo y esperar a la persona.

**Validación**

- El informe tiene la tabla antes/después con las seis medidas de tiempo, los contextos, las pruebas y la cobertura, y la decisión escrita.

**Commit:** `docs(test-contexts): record the before/after measurement and the decision (refactor-test-contexts T04)`

---

## T05 — Documentación: `conventions.md` y `prd.md`

**Cubre:** §11 («Cambios de memoria propuestos») del plan; HU-01; RN-02
**Depende de:** T04 (solo si la decisión es conservar el cambio)

**Archivos**

- `[modificar]` `.claude/memory/conventions.md`
- `[modificar]` `.claude/memory/prd.md`

**Cambios**

- `conventions.md` («Pruebas»): una viñeta: las pruebas de controlador REST con servicios simulados extienden `RestControllerMockTestBase` y piden el mock con `@Autowired`; no declaran `@MockitoBean` propios (un contexto por conjunto de mocks); un servicio nuevo a simular se agrega a `types` de la base. Mencionar que las clases con servicios reales usan `@SpringBootTest` + `@AutoConfigureMockMvc` sin más configuración para compartir contexto.
- `prd.md`: ajustar la redacción de la fila `refactor-test-contexts` («pruebas de controlador y tres `@SpringBootTest` sin MockMvc»), **solo si la persona lo confirmó** (queda pendiente en la spec); si no, dejar la fila como está y anotarlo en el informe.

**Validación**

- Solo documentación: `./mvnw clean test` en verde sin cambios de código.
- `grep -n "RestControllerMockTestBase" .claude/memory/conventions.md` muestra la viñeta nueva.

**Commit:** `docs(test-contexts): document the shared base for mocked controller tests (refactor-test-contexts T05)`

---

## T06 — Verificación final

**Cubre:** todo el feature; CA-01 a CA-19

**Validación**

- [x] `./mvnw clean verify` en verde (la misma ejecución de cobertura de T04 sirve si no hubo cambios de código después).
- [x] Comprobaciones de estructura del plan §8: `@MockitoBean` solo en la base (y en las dos pruebas de concurrencia, fuera de alcance), las nueve clases heredan de la base, ninguna repite `@SpringBootTest`/`@AutoConfigureMockMvc`, sin `@Disabled` nuevos.
- [x] `git diff --stat develop` solo muestra `src/test/**`, `.claude/**` y `AGENTS.md`; nada en `src/main`, `pom.xml`, `data.sql`, `src/test/postman` ni en las clases fuera de alcance.
- [x] Mismo número de pruebas ejecutadas que en la línea base, todas en verde, y cobertura sin bajar.
- [x] Contextos arrancados: baja de 9 (o al menos 8, explicado); tiempo: mediana menor, o decisión de revertir documentada.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día; informe `.claude/tasks/refactor-test-contexts-report.md` completo (análisis de reutilización, bitácora, resultado, trazabilidad y hallazgos).

**Commit:** `chore(test-contexts): verify feature (refactor-test-contexts T06)` (solo si hubo cambios)
