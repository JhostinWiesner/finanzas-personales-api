# Spec: Menos contextos de Spring en las pruebas de controladores REST

| Campo | Valor |
|-------|-------|
| Slug | `refactor-test-contexts` |
| Módulo | Transversal (solo pruebas) |
| Responsable | A — Jhostin |
| Estado | Implementado |
| Última actualización | 2026-11-24 |
| Fuentes | `.claude/memory/prd.md` (backlog), `.claude/memory/conventions.md` («Pruebas»), código de `src/test/java/com/icesi/`, petición de la persona |

## 1. Contexto y objetivo

Nueve clases de prueba de controladores REST declaran cada una su propio `@MockitoBean` (con servicios distintos). Para Spring cada conjunto de beans simulados es una configuración de contexto diferente, así que la suite arranca **nueve contextos** donde bastaría uno. Este refactor es **solo de pruebas**: no cambia código de producción, rutas, DTOs, permisos ni la colección de Postman. El objetivo es reducir el número de contextos que arranca `./mvnw clean test` (y con ello su tiempo) sin perder ni relajar ningún caso de prueba.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Equipo de desarrollo (A, B y C) | — | Escribir pruebas de controlador con servicios simulados sobre una base común, sin declarar sus propios `@MockitoBean`. |
| USER / ADMIN (API) | Los de siempre | Nada cambia: no se toca código de producción. |

## 3. Situación actual (verificada en el código)

| Clase de prueba (`controller/rest`) | Servicio(s) simulado(s) | `@Test` |
|-------------------------------------|-------------------------|---------|
| `AcademicProgramRestControllerTest` | `IAcademicProgramService` | 9 |
| `AccountTypeRestControllerTest` | `IFinancialAccountTypeService` | 13 |
| `BudgetRestControllerTest` | `IBudgetService` | 52 |
| `CategoryRestControllerTest` | `ICategoryService` | 20 |
| `CurrencyRestControllerTest` | `ICurrencyService` | 11 |
| `FinancialAccountRestControllerTest` | `IFinancialAccountService`, `IBalanceService` | 24 |
| `RecurringTransactionRestControllerTest` | `IRecurringTransactionService` | 25 |
| `ReportRestControllerTest` | `IReportService` | 14 |
| `TransactionRestControllerTest` | `ITransactionService` | 23 |

Las nueve usan `@SpringBootTest` y `@AutoConfigureMockMvc` y ninguna otra anotación que cambie el contexto. Son **10 servicios** en total. Ninguna configura mocks en `@BeforeAll`, en campos estáticos ni en métodos de clase (comprobado: cero `@BeforeAll`/`@AfterAll` y ningún campo estático no constante). Cada una configura sus mocks dentro de los métodos de prueba.

Otras clases con `@SpringBootTest`, que **no** forman parte del refactor:

- 18 clases con `@SpringBootTest` + `@AutoConfigureMockMvc` y servicios reales (REST con servicios reales, MVC, seguridad, `OpenApiDocsIntegrationTest` y `RestCorsIntegrationTest`) deberían compartir ya un único contexto, según el conteo de 33 clases `@SpringBootTest` menos las 9 de §3, las 3 sin MockMvc, las 2 de concurrencia y la de CORS con propiedades. La cifra de «17» de la petición no coincide con este conteo; no cambia el alcance y la medición de CA-10 lo confirma.
- `RestCorsConfiguredOriginsTest` (necesita su propiedad) y las dos pruebas de concurrencia (`@DirtiesContext` y su propia base H2) tienen contexto propio a propósito.
- Tres clases con `@SpringBootTest` **sin** `@AutoConfigureMockMvc` (`FinanzasPersonalesApplicationTests`, `BusinessClockTest`, `AccessAccountSearchIntegrationTest`) forman hoy otro contexto aparte. **Por decisión de la persona (C-04) sí entran en este refactor**: se les agrega `@AutoConfigureMockMvc` para que usen el contexto compartido de servicios reales (HU-05).
- Las `@DataJpaTest` (`repository/`) tienen contextos de segmento propios y no se tocan.

## 4. Historias de usuario

### HU-01: Un solo contexto para las pruebas de controladores con servicios simulados
Como persona que mantiene la suite quiero que las nueve clases compartan un único contexto de Spring para que la suite arranque menos contextos y corra más rápido.

**Criterios de aceptación**

- **CA-01** — Dada una clase base abstracta común, cuando las nueve clases de §3 la extienden, entonces Spring reutiliza **un solo contexto** para todas.
- **CA-02** — Dadas las nueve clases, cuando se revisa su código, entonces ninguna declara `@MockitoBean` propios ni anotaciones que cambien la configuración del contexto (propiedades, perfiles, `@Import`, otros beans simulados); toda esa configuración vive en la base común.
- **CA-03** — La base común declara como `@MockitoBean` los 10 servicios de §3, y tiene la misma configuración base que usan hoy (`@SpringBootTest` y `@AutoConfigureMockMvc`).
- **CA-04** — Dada la suite completa, cuando se ejecuta `./mvnw clean test`, entonces el número de contextos arrancados baja en **al menos 8** respecto de la medición previa (de 9 a 1 para estas clases; con HU-05 se espera una baja de 9).
- **CA-05** — Dada cualquier prueba de las nueve clases, cuando se ejecuta con la base común, entonces su resultado es el mismo que antes (mismos códigos HTTP, cuerpos y verificaciones).

### HU-02: Mocks aislados entre pruebas y entre clases
Como persona que mantiene la suite quiero que un mock configurado en una prueba no afecte a otra para que el contexto compartido no contamine resultados.

**Criterios de aceptación**

- **CA-06** — Dado que `@MockitoBean` reinicia sus mocks después de cada prueba (comportamiento por defecto, `MockReset.AFTER`), cuando una prueba configura un mock y termina, entonces la siguiente prueba —de la misma o de otra clase— ve el mock sin configurar.
- **CA-07** — Dado un caso que dependa de que un mock no tenga estado previo (por ejemplo, una verificación de «sin interacciones»), cuando se ejecuta con el contexto compartido, entonces sigue pasando sin cambios de aserciones.
- **CA-08** — Dado un mock configurado fuera de un método de prueba (`@BeforeAll`, campo estático o método de clase), cuando exista en alguna de las nueve clases, entonces se mueve a un `@BeforeEach` o se documenta; hoy no existe ninguno (CA satisfecho con la situación actual, se vuelve a comprobar al implementar).
- **CA-09** — Dado un servicio que hoy se usa **real** en alguna de las nueve clases y que la base común simula, cuando se revisan las clases, entonces ninguna depende de su implementación real (si la hubiera, se detecta antes de cambiar nada).

### HU-03: Medir antes y después y decidir con datos
Como equipo quiero medir el efecto del cambio para quedarnos con él solo si mejora la suite.

**Criterios de aceptación**

- **CA-10** — Antes de cambiar nada, se registra en el informe: el tiempo total de `./mvnw clean test` (3 ejecuciones y su mediana), el número de contextos arrancados (veces que aparece `Started … in … seconds` en la salida completa, sin `-q`, guardada en un archivo), el número de pruebas ejecutadas y, con `./mvnw clean verify` aparte, la cobertura de JaCoCo (instrucciones y ramas totales) (C-02, C-03).
- **CA-11** — Después del cambio, se repite exactamente la misma medición y se registra junto a la anterior.
- **CA-12** — Dado que la **mediana** del tiempo total de 3 ejecuciones de `./mvnw clean test` después del cambio **no es menor** que la mediana de 3 ejecuciones antes (C-01), cuando se documenta el resultado, entonces el informe lo dice y propone revertir el cambio.

### HU-04: Sin pérdida de pruebas ni de cobertura
Como equipo quiero que el refactor no pierda ni debilite ningún caso.

**Criterios de aceptación**

- **CA-13** — Dado el conteo de pruebas antes y después (casos en los XML de Surefire), cuando se comparan, entonces es **el mismo número**, todas en verde.
- **CA-14** — Dadas las nueve clases, cuando se revisa el diff, entonces no hay `@Disabled`, ningún caso borrado ni ninguna aserción cambiada o relajada; solo cambian las anotaciones y la herencia de las clases (y se quitan los campos `@MockitoBean` que pasan a la base).
- **CA-15** — Dada la cobertura de JaCoCo, cuando se ejecuta `./mvnw clean verify` después del cambio, entonces las instrucciones y las ramas totales **no quedan por debajo** de la medición previa (tolerancia 0; si bajan, se explica en el informe y se revisa) (C-02).
- **CA-16** — Dado el diff completo del feature, cuando se revisa, entonces no hay cambios en `src/main`, en la colección de Postman, en `data.sql` ni en las clases fuera de alcance de §9.

### HU-05: Las tres `@SpringBootTest` sin MockMvc usan el contexto compartido
Como persona que mantiene la suite quiero que `FinanzasPersonalesApplicationTests`, `BusinessClockTest` y `AccessAccountSearchIntegrationTest` dejen de arrancar un contexto aparte para bajar uno más.

**Criterios de aceptación**

- **CA-17** — Dadas esas tres clases, cuando se revisa su código, entonces la única diferencia es agregar `@AutoConfigureMockMvc` (misma configuración que las 18 clases de servicios reales) y, con ello, comparten su contexto.
- **CA-18** — Dadas esas tres clases, cuando se ejecutan, entonces sus casos y aserciones son los mismos y pasan.
- **CA-19** — Dado el conjunto del refactor, cuando se compara el número de contextos antes y después, entonces se espera una baja de **9** (8 de HU-01 y 1 de HU-05); si baja menos de 9 pero al menos 8, el informe explica por qué.

## 5. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | El refactor es solo de pruebas: no se toca `src/main`, ni el contrato de la API, ni Postman, ni `data.sql`. | Petición |
| RN-02 | Las nueve clases comparten exactamente la misma configuración de contexto (la de la base común) para que Spring reutilice un solo contexto. | Petición |
| RN-03 | `@MockitoBean` reinicia sus mocks tras cada prueba (`MockReset.AFTER`); ninguna prueba depende de estado dejado por otra. | Petición |
| RN-04 | No se borra, deshabilita ni relaja ninguna prueba (sin `@Disabled`); mismo número de pruebas ejecutadas, todas en verde. | Petición |
| RN-05 | La cobertura de JaCoCo (instrucciones y ramas totales) no baja; tolerancia 0. | Petición; C-02 |
| RN-06 | Los contextos arrancados bajan en al menos 8. | Petición |
| RN-07 | Se mide antes y después (tiempo de `clean test`: mediana de 3 ejecuciones; contextos arrancados; cobertura con `clean verify` aparte) y se registra en el informe; si la mediana del tiempo después no es menor que la de antes, se documenta y se propone revertir. | Petición; C-01, C-03 |
| RN-08 | Quedan fuera de alcance: las 18 clases con servicios reales que ya comparten contexto, `RestCorsConfiguredOriginsTest`, las dos pruebas de concurrencia y las `@DataJpaTest`. Las tres `@SpringBootTest` sin `@AutoConfigureMockMvc` **sí** entran (solo agregarles esa anotación). | Petición; C-04 |
| RN-09 | De las tres clases de HU-05 solo cambia la anotación `@AutoConfigureMockMvc`: ningún caso, aserción ni dato de prueba. | C-04 |

## 6. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Contextos arrancados | Veces que aparece `Started … in … seconds` en la salida completa de `./mvnw clean test` | HU-03, CA-04, CA-10, CA-11 |
| Tiempo total | Duración total de `./mvnw clean test` (la que imprime Maven); se toma la mediana de 3 ejecuciones | HU-03, CA-12 |
| Pruebas ejecutadas | Suma de casos de los XML de Surefire | CA-13 |
| Cobertura | Instrucciones y ramas totales de `target/site/jacoco/jacoco.csv` | CA-15 |

## 7. Operaciones expuestas

No hay operaciones de la API. El trabajo es de organización de pruebas:

| Operación | Propósito | HU |
|-----------|-----------|----|
| Introducir una clase base abstracta de pruebas de controlador con servicios simulados | Fijar la configuración común y los 10 `@MockitoBean` | HU-01 |
| Hacer que las nueve clases la extiendan y quiten sus `@MockitoBean` | Compartir un único contexto | HU-01 |
| Agregar `@AutoConfigureMockMvc` a las tres `@SpringBootTest` sin MockMvc | Que usen el contexto compartido de servicios reales | HU-05 |
| Medir antes y después y registrarlo en el informe | Decidir con datos si se conserva | HU-03 |
| Comprobar aislamiento de mocks y ausencia de configuración estática | Evitar contaminación entre pruebas | HU-02 |

## 8. Dependencias

- **Necesita de:** ninguno (`refactor-ownership-lookup` y `rest-cors` ya están en `develop`).
- **Ofrece a:** todas las pruebas de controlador futuras con servicios simulados (una base reutilizable); a `conventions.md` («Pruebas») la regla de usarla en vez de declarar `@MockitoBean` por clase.

## 9. Fuera de alcance

- Código de producción, contrato de la API, Postman y `data.sql`.
- Las 18 clases con servicios reales, `RestCorsConfiguredOriginsTest`, las pruebas de concurrencia y las `@DataJpaTest`.
- Cambiar el comportamiento, los casos o las aserciones de cualquier prueba.

## 10. Preguntas abiertas

Ninguna (resueltas en la ronda 1; ver §11).

## 11. Clarificaciones

### Ronda 1 — 2026-11-24

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué cuenta como mejora medible de tiempo? | A) Cualquier reducción de la mediana de 3 · B) ≥5 % de reducción · C) Umbral fijo en segundos | A: basta con que la mediana de 3 ejecuciones después sea menor que la de 3 antes. Si no lo es, se documenta y se propone revertir. (Con A el ruido normal entre ejecuciones puede dar un falso «mejor»; el informe debe mostrar las 6 mediciones y no solo la mediana.) | CA-10, CA-12, RN-07 |
| C-02 | ¿Qué significa que la cobertura «no baja»? | Tolerancia 0 · Tolerancia 0,1 punto | Tolerancia 0 en instrucciones y ramas totales; si bajan, se explica y se revisa. | CA-15, RN-05 |
| C-03 | ¿Cómo se hacen las mediciones? | `clean test` + `clean verify` aparte · Solo `clean verify` | `clean test` (sin `-q`, salida completa a archivo) para tiempo y contextos; `clean verify` una vez antes y una después para la cobertura. | CA-10, RN-07, §6 |
| C-04 | ¿Se incluyen las tres `@SpringBootTest` sin `@AutoConfigureMockMvc`? | Dejarlas fuera · Incluirlas | Incluirlas: se les agrega `@AutoConfigureMockMvc` y nada más; se espera una baja de 9 contextos. | HU-05, CA-17 a CA-19, RN-08, RN-09, §3, §9 |

**Cambios aplicados a la spec**

- Nueva HU-05 (CA-17 a CA-19) para las tres clases; §3 y RN-08 las mueven al alcance; nueva RN-09.
- CA-04 y CA-19: se espera una baja de 9 contextos (el cierre sigue exigiendo al menos 8).
- CA-10, CA-12, CA-15 y RN-05, RN-07 con las decisiones de medición; CA-16 apunta a §9; §10 vacía.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- `prd.md`: la fila del backlog dice «reutilizando contextos de Spring en las pruebas de controlador»; con C-04 también toca tres pruebas que no son de controlador. Se puede ajustar la redacción si lo confirmas; no cambia responsable ni dependencias.
- `conventions.md` («Pruebas»): al implementar, agregar la regla de usar la clase base de controladores con servicios simulados en vez de declarar `@MockitoBean` por clase.
