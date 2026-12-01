# Tasks: CORS en la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-cors` |
| Plan | [`plan/rest-cors.md`](../plan/rest-cors.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-cors` |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`rest-foundation` y `auth-jwt` ya están en `develop`) |

Cada tarea deja el build en verde por sí sola y lleva sus pruebas. Por preferencia de la persona (memoria `feedback_no-commits`), el agente no hace `git commit` ni `git push` salvo que se lo pida expresamente; al terminar una tarea la marca `[x]` y deja sugerido el mensaje de commit. No se tocan el MVC, la cadena `@Order(2)` ni la `@Order(3)`, el modelo, `data.sql` ni la colección de Postman. Estas tareas piden explícitamente modificar `WebSecurityConfig` (solo la cadena `@Order(1)`).

## Progreso

- [x] T01 — `CorsConfig`, propiedad `app.cors.allowed-origins` y su prueba unitaria
- [x] T02 — Activar CORS en la cadena `@Order(1)` y prueba de integración
- [x] T03 — Prueba de la propiedad con orígenes configurados
- [x] T04 — Documentación: `architecture.md` y README [P]
- [x] T05 — Verificación final

Orden: T01 primero. T02 necesita T01 (usa el bean) y T03 necesita T02 (comprueba la propiedad de punta a punta). T04 solo documenta y puede hacerse en cualquier momento después de T01 `[P]`. T05 al final.

---

## T01 — `CorsConfig`, propiedad `app.cors.allowed-origins` y su prueba unitaria

**Cubre:** §6 y §7 (`application.properties`) del plan; HU-03, HU-04; CA-09, CA-13, CA-14, CA-19, CA-20, CA-21, CA-22; RN-01 a RN-05, RN-10, RN-11
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/config/CorsConfig.java`
- `[modificar]` `src/main/resources/application.properties`
- `[nuevo]` `src/test/java/com/icesi/config/CorsConfigTest.java`

**Cambios**

- `CorsConfig` (`@Configuration`) con el bean `restCorsConfigurationSource(@Value("${app.cors.allowed-origins}") String)` que devuelve un `UrlBasedCorsConfigurationSource` con una única `CorsConfiguration` registrada en `/rest/**`: orígenes de la propiedad, métodos `GET`, `POST`, `PUT`, `PATCH`, `DELETE` y `OPTIONS`, headers `Authorization` y `Content-Type`, `exposedHeaders = Location`, `allowCredentials = false` y sin `maxAge`. El nombre del bean no es `corsConfigurationSource`.
- `static List<String> parseOrigins(String raw)` (package-private): separa por comas, aplica `trim()`, descarta vacías; `null` o vacío → lista vacía; si alguna entrada contiene `*` lanza `IllegalStateException` con el mensaje «app.cors.allowed-origins no admite '*'; indica los orígenes exactos».
- `application.properties`: agregar con su comentario `app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:http://localhost:5173}`. `application-dev.properties` y `application-prod.properties` no la redefinen.
- `CorsConfigTest` (unitaria, sin contexto de Spring) con los casos de la tabla de `CorsConfigTest` del plan §8: parseo con espacios y vacíos, `null`/vacío/en blanco, `*` solo, junto a otro origen y como patrón `https://*.ejemplo.com`; la configuración del bean en `/rest/accounts` (métodos, headers, `Location` expuesto, sin credenciales, `maxAge` nulo); `null` para `/mvc/admin/users` y `/v3/api-docs`; lista vacía → `checkOrigin("http://localhost:5173")` nulo; un origen de la lista permitido y otro no.

**Validación**

- `./mvnw clean test` en verde.
- Todos los casos de `CorsConfigTest` pasan; el contexto de Spring arranca con la propiedad nueva (las pruebas `@SpringBootTest` existentes siguen en verde).

**Commit:** `feat(cors): add the REST CORS configuration source and allowed-origins property (rest-cors T01)`

---

## T02 — Activar CORS en la cadena `@Order(1)` y prueba de integración

**Cubre:** §2 (P1–P12), §7 (`WebSecurityConfig`) del plan; HU-01, HU-02, HU-03, HU-05; CA-01 a CA-12, CA-13, CA-16, CA-17, CA-18, CA-22; RN-01, RN-06, RN-07
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[nuevo]` `src/test/java/com/icesi/security/RestCorsIntegrationTest.java`

**Cambios**

- `securityRestFilterChain` recibe `@Qualifier("restCorsConfigurationSource") CorsConfigurationSource corsSource` y agrega `.cors(cors -> cors.configurationSource(corsSource))` justo después de `.securityMatcher("/rest/**")`. Las cadenas `@Order(2)` y `@Order(3)` y el resto de la `@Order(1)` quedan idénticos.
- `RestCorsIntegrationTest` (`@SpringBootTest @AutoConfigureMockMvc`, propiedad por defecto; tokens con `TestTokens.forEmail(secret, email)` y `@Value("${app.jwt.secret}")`) con los casos de la tabla de `RestCorsIntegrationTest` del plan §8: preflight permitido (con y sin ruta pública), uno por cada método GET/POST/PUT/PATCH/DELETE, método y header fuera de las listas (403), origen no permitido (403 y sin `Access-Control-Allow-Origin`), `GET /rest/accounts` con token (200, `Access-Control-Allow-Origin`, `Vary: Origin`, sin `Access-Control-Allow-Credentials`), 401 sin token, 403 de `laura.perez` en `POST /rest/currencies`, login con `Origin`, `POST /rest/currencies` de `admin.sistema` con `@Transactional` (201 y `Access-Control-Expose-Headers` con `Location`), petición real de origen no permitido (403, sin `Access-Control-Allow-Origin`), petición sin `Origin` igual que antes, y `OPTIONS` con `Origin` a `/mvc/admin/users` y `/v3/api-docs` sin `Access-Control-Allow-Origin`.

**Validación**

- `./mvnw clean test` en verde (incluye `RestSecurityIntegrationTest`, las pruebas de controladores REST, MVC y JWT sin modificar).
- Todos los casos de `RestCorsIntegrationTest` pasan.

**Commit:** `feat(cors): enable CORS on the /rest/** security chain (rest-cors T02)`

---

## T03 — Prueba de la propiedad con orígenes configurados

**Cubre:** §8 (`RestCorsConfiguredOriginsTest`) del plan; HU-04; CA-14, CA-19
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/test/java/com/icesi/security/RestCorsConfiguredOriginsTest.java`

**Cambios**

- `@SpringBootTest(properties = "app.cors.allowed-origins=http://a.test, http://b.test,") @AutoConfigureMockMvc` con MockMvc: el preflight de `http://a.test` y de `http://b.test` responde 200 con su origen en `Access-Control-Allow-Origin`; el de `http://localhost:5173` responde 403 y sin `Access-Control-Allow-Origin` (al definir la propiedad ya no aplica el valor por defecto).

**Validación**

- `./mvnw clean test` en verde.
- `RestCorsConfiguredOriginsTest` pasa (agrega un contexto de Spring a la suite; ya aceptado en el plan §11).

**Commit:** `test(cors): cover configured allowed origins end to end (rest-cors T03)`

---

## T04 — Documentación: `architecture.md` y README [P]

**Cubre:** §7 (documentación) del plan; HU-04; CA-15; RN-09
**Depende de:** T01

**Archivos**

- `[modificar]` `.claude/memory/architecture.md`
- `[modificar]` `README.md`

**Cambios**

- `architecture.md`: quitar «CORS queda diferido (decisión: nada de React por ahora)» de la sección de la cadena de la API y describir CORS (solo `/rest/**`, orígenes por `app.cors.allowed-origins`, sin credenciales, `Location` expuesto, 403 para orígenes no permitidos); en la fila `config` quitar «**(diferido)** CORS (cuando se integre React)» y mencionar `CorsConfig`; en la tabla de cadenas anotar que `@Order(1)` lleva CORS.
- `README.md`: en «Cómo funciona la seguridad de la API» agregar la viñeta de CORS; en «Generar el WAR y desplegar en Tomcat», en el bloque de `setenv`, agregar `export CORS_ALLOWED_ORIGINS="https://<frontend>,http://localhost:5173"` con la explicación (lista separada por comas, sin `*`, por defecto solo `http://localhost:5173`, definir el origen real del frontend desplegado) y el `curl` de verificación del plan §10.
- `prd.md` ya está actualizado desde la clarificación; `conventions.md` no cambia.

**Validación**

- `grep -in "cors" .claude/memory/architecture.md README.md` no muestra ninguna frase que diga que CORS está diferido.
- `./mvnw clean test` en verde (no cambia código).

**Commit:** `docs(cors): document allowed origins in architecture and README (rest-cors T04)`

---

## T05 — Verificación final

**Cubre:** todo el feature

**Validación**

- [x] `./mvnw clean verify` en verde (1905 pruebas, 0 fallos).
- [x] Verificación en un servidor real (`./mvnw spring-boot:run`, perfil `dev`), con el `curl` del plan §10: preflight de `http://localhost:5173` → 200 con `Access-Control-Allow-Origin`; **`GET /rest/accounts` sin token y con `Origin: http://localhost:5173` → 401 con `Access-Control-Allow-Origin`** (comprueba el riesgo del `sendError` del plan §11); preflight de `http://evil.example` → 403 sin `Access-Control-Allow-Origin`.
- [x] Postman: `git diff` no toca `src/test/postman` y no se ejecutó Newman (el feature no cambia ningún endpoint; Postman no envía `Origin`).
- [x] El login, el registro y el MVC siguen cubiertos por sus pruebas (en verde); `OpenApiDocsIntegrationTest` sigue en verde. No se revisó a mano en el navegador.
- [x] `git diff --stat` no muestra cambios en `controller/`, `service/`, `model/`, `data.sql`, ni en las cadenas `@Order(2)` y `@Order(3)`.
- [x] Toda HU, CA y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día; se escribe `.claude/tasks/rest-cors-report.md` (lo hace `sdd-implement`).

**Commit:** `chore(cors): verify feature (rest-cors T05)` (solo si hubo cambios)
