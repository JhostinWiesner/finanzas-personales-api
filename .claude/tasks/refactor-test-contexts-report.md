# Informe de implementación: Menos contextos de Spring en las pruebas de controladores REST

| Campo | Valor |
|-------|-------|
| Slug | `refactor-test-contexts` |
| Rama | `feature/refactor-test-contexts` |
| Fecha de inicio | 2026-11-24 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `@SpringBootTest`, `@AutoConfigureMockMvc` | las 9 clases y las 18 de servicios reales | Misma configuración de contexto que las 18 clases que ya comparten uno |
| `@MockitoBean` (con `types`) | Spring Framework / Boot | Declaración de mocks a nivel de clase base, sin campos; se comprobó con una prueba desechable que las subclases reciben el mock con `@Autowired`, comparten contexto y el mock se reinicia tras cada prueba |
| `TestSecurityUsers`, constantes y fábricas locales de cada clase | `src/test/...` | Sin cambios |
| Conteo de pruebas con los XML de Surefire y de cobertura con `jacoco.csv` | `target/` | Medición |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| Nueve clases `*RestControllerTest` | `src/test/java/com/icesi/controller/rest/` | `extends` de la base, `@Autowired` en lugar de `@MockitoBean` (T02) |
| `FinanzasPersonalesApplicationTests`, `BusinessClockTest`, `AccessAccountSearchIntegrationTest` | `src/test/java/com/icesi/` | `@AutoConfigureMockMvc` (T03) |
| `conventions.md` («Pruebas»), `prd.md` | `.claude/memory/` | T05, solo si se conserva el cambio |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `RestControllerMockTestBase` | Cada clase declaraba sus propios `@MockitoBean`; no existía ninguna base común |

### Comprobaciones previas del plan (hechas en esta sesión, sobre el código sin tocar)

- Las nueve clases no tienen `@BeforeAll`/`@AfterAll` ni campos estáticos no constantes; configuran sus mocks dentro de los métodos de prueba (CA-08).
- Cada clase usa solo `MockMvc` y su(s) propio(s) mock(s); ninguna ejercita los otros nueve servicios (CA-09).
- Las nueve clases suman 191 anotaciones `@Test`; los campos se llaman `service`, `budgetService`, `balanceService`, `recurringService`, `reportService` y `transactionService`.

### Contradicciones entre el código y la memoria

- Ninguna. La spec habla de «17 clases con servicios reales»; el conteo real es 18 (anotado en la spec).

### Impacto en el plan

- Ninguno.

## 2. Línea base (antes de cambiar nada, `develop` + documentos sin commitear)

Comando: `./mvnw clean test` (sin `-q`, salida completa a un archivo) y, aparte, `./mvnw clean verify`. Fecha: 2026-11-24. Sin otra carga en la máquina.

| Ejecución | `Total time` de Maven | Contextos (`Started … in … seconds`) | Pruebas | Fallos / omitidas |
|-----------|----------------------|--------------------------------------|---------|-------------------|
| `clean test` 1 | 02:55 min | 18 | 2006 | 0 / 0 |
| `clean test` 2 | 02:49 min | 18 | 2006 | 0 / 0 |
| `clean test` 3 | 02:39 min | 18 | 2006 | 0 / 0 |
| **Mediana** | **02:49 min** | **18** | **2006** | — |
| `clean verify` | 02:51 min | 18 | 2006 | 0 / 0 |

Cobertura de JaCoCo (totales de `jacoco.csv`, `clean verify`): **instrucciones 12886 cubiertas y 538 perdidas (95,992 %)**; **ramas 856 cubiertas y 133 perdidas (86,552 %)**.

Los 18 contextos son: las nueve clases de controlador con `@MockitoBean` (una cada una), `OpenApiDocsIntegrationTest` (el contexto compartido de servicios reales, el primero en arrancar: 20,2 s), `FinanzasPersonalesApplicationTests` (compartido por las tres clases sin MockMvc), `RestCorsConfiguredOriginsTest`, las dos pruebas de concurrencia y cuatro `@DataJpaTest` (`TransactionFindAllFiltersTest`, `BudgetFindAllFiltersTest`, `DebtPaymentRepositoryTest`, `AccountCategoryUsageQueriesTest`). Se espera que el refactor lleve 18 a 9 (−8 de las clases con mocks y −1 de las tres sin MockMvc).

**Observación para interpretar el tiempo:** los contextos de las nueve clases tardan entre 2 y 6 s cada uno en arrancar (solo el primero, el de servicios reales, tarda 20 s), así que ahorrar 9 arranques equivale a unos 15–25 s sobre una suite de unos 170 s. Las tres ejecuciones previas bajaron 02:55 → 02:49 → 02:39 (efecto de caché y calentamiento): una diferencia de ese tamaño entre ejecuciones es del orden del ahorro esperado, por eso la comparación final usa seis cifras y no una.

## 3. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `3850ef1` | spec, plan, tareas, informe y `AGENTS.md` | — (medición previa: 3 × `clean test` y 1 × `clean verify`) | La primera medición automática falló por `JAVA_HOME` en el subproceso; se corrió Maven directamente desde el shell y solo se resumió la salida con un script. |
| T02 | `ed32ffc` | `RestControllerMockTestBase.java` (nuevo) y las 9 clases `*RestControllerTest` con `@MockitoBean` (diff: `extends`, imports, `@SpringBootTest`/`@AutoConfigureMockMvc` y `@MockitoBean` → `@Autowired`) | Ninguna (mismas 2006). Comprobación desechable de aislamiento (2 clases con 2 pruebas ordenadas cada una: el mock llega reiniciado) pasó y se borró. `clean test`: 10 contextos (antes 18), 2006 pruebas, 0 fallos, 02:31 min (medición informal; la formal es la de T04) | Ninguna. Los campos conservan nombre y tipo; los cuerpos de las pruebas no cambian |
| T03 | `8a37bd8` | `FinanzasPersonalesApplicationTests.java`, `BusinessClockTest.java`, `AccessAccountSearchIntegrationTest.java` (diff: import y `@AutoConfigureMockMvc`) | Ninguna (mismas 2006). `clean test`: 9 contextos (antes 10 tras T02 y 18 al inicio), 2006 pruebas, 0 fallos, 02:23 min (medición informal) | Ninguna |
| T04 | `5321031` | informe | — (mediciones: 3 × `clean test` y 1 × `clean verify` posteriores) | Ninguna. Decisión: conservar el cambio (contextos 18 → 9, 2006 pruebas, cobertura idéntica, mediana 02:49 → 02:39) |
| T05 | `e6feaa8` | `.claude/memory/conventions.md` | — (solo documentación; sin cambios de código desde la última ejecución en verde de T04) | `prd.md` **no** se modificó: el ajuste de la fila queda pendiente porque la persona no lo confirmó |
| T06 | `45a4c41` | estados de spec, plan y tareas; `AGENTS.md` | — | Ninguna |

## 4. Medición posterior y decisión (T04)

Mismo protocolo que la línea base (`./mvnw clean test` sin `-q`, salida completa a archivo, misma máquina), con el código final de T02 y T03.

| Ejecución | Antes: `Total time` | Después: `Total time` |
|-----------|--------------------|-----------------------|
| `clean test` 1 | 02:55 min | 02:39 min |
| `clean test` 2 | 02:49 min | 02:27 min |
| `clean test` 3 | 02:39 min | 02:48 min |
| **Mediana** | **02:49 min** | **02:39 min** |
| `clean verify` | 02:51 min | 02:55 min |

| Medida | Antes | Después | Resultado |
|--------|-------|---------|-----------|
| Contextos arrancados (`Started … in … seconds`) | 18 | **9** | −9 (esperado −9; mínimo −8) |
| Pruebas ejecutadas | 2006 | 2006 | igual, 0 fallos, 0 omitidas, sin `@Disabled` |
| Cobertura, instrucciones | 12886 / 538 perdidas (95,992 %) | 12886 / 538 perdidas (95,992 %) | idéntica |
| Cobertura, ramas | 856 / 133 perdidas (86,552 %) | 856 / 133 perdidas (86,552 %) | idéntica |
| Mediana de `clean test` | 02:49 | 02:39 | −10 s (−5,9 %) |

Mediciones informales intermedias: 02:31 min con 10 contextos (tras T02) y 02:23 min con 9 (tras T03).

**Decisión: conservar el cambio.** Cumple los criterios de la spec: mismas pruebas y todas en verde (CA-13), cobertura sin bajar con tolerancia 0 (CA-15), contextos −9 (CA-04, CA-19) y la mediana de tiempo después es menor que la de antes (CA-12, criterio C-01 «cualquier reducción»).

**Advertencia sobre la lectura del tiempo:** la mejora de 10 s en la mediana es del orden de la variación entre ejecuciones (las tres previas variaron 16 s y las tres posteriores 21 s; la tercera posterior, 02:48, quedó casi igual a la mediana previa). Con el criterio C-01 el cambio califica como mejora, pero el tiempo por sí solo no la demuestra con firmeza; la señal sólida es la reducción de 18 a 9 contextos, y cada contexto de servicios simulados tardaba 2–6 s en arrancar, lo que equivale a un ahorro esperado de unos 15–25 s.

## 5. Resultado y trazabilidad

| Criterio | Resultado |
|----------|-----------|
| CA-01, CA-02, CA-03 | Las 9 clases extienden `RestControllerMockTestBase`; `@MockitoBean` solo aparece en la base; ninguna repite `@SpringBootTest` ni `@AutoConfigureMockMvc` |
| CA-04, CA-19 | Contextos 18 → 9 (−9) |
| CA-05, CA-13, CA-14 | 2006 pruebas antes y después, 0 fallos, 0 omitidas, sin `@Disabled`; diff de las 9 clases solo con `extends`, imports y anotaciones |
| CA-06 a CA-09 | Prueba desechable de aislamiento (2 clases × 2 pruebas ordenadas) pasó y se borró; sin `@BeforeAll` ni campos estáticos; ninguna clase usa los otros servicios |
| CA-10 a CA-12 | Seis mediciones de tiempo (§2 y §4); mediana 02:49 → 02:39; decisión: conservar |
| CA-15 | Cobertura idéntica (instrucciones 95,992 %, ramas 86,552 %) |
| CA-16 | `git diff --name-only develop`: solo `src/test/**`, `.claude/**` y `AGENTS.md` |
| CA-17, CA-18 | Las 3 clases sin MockMvc solo ganaron la anotación y sus casos pasan |

## 6. Hallazgos y pendientes

- **Mejora de tiempo modesta:** −10 s en la mediana (−5,9 %), del orden de la variación entre ejecuciones; la señal firme es la reducción de contextos. Cada contexto de servicios simulados tardaba 2–6 s en arrancar. El grueso del tiempo de la suite está en otra parte (el primer contexto de servicios reales tarda ~20 s y los `@DataJpaTest` y las pruebas de concurrencia no se tocaron).
- **Quedan 9 contextos:** servicios reales (1), servicios simulados (1), CORS con propiedades (1), concurrencia (2) y `@DataJpaTest` (4). Los 4 `@DataJpaTest` son una oportunidad futura (fuera de alcance).
- **Pendiente de la persona:** confirmar el ajuste de la fila `refactor-test-contexts` de `prd.md` («pruebas de controlador y tres `@SpringBootTest` sin MockMvc»); revisar los commits y abrir el PR hacia `develop`.
- **Medición:** el primer intento de automatizar `./mvnw` desde un subproceso falló por `JAVA_HOME`; se corrió Maven desde el shell y solo se resumió la salida.

## 7. Cambios en la memoria

- `conventions.md` («Pruebas»): viñeta sobre `RestControllerMockTestBase`, contextos y mocks.
- `prd.md`: sin cambios (pendiente de confirmación).
