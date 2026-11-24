# Spec: CORS en la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-cors` |
| Módulo | Transversal (API REST) |
| Responsable | A — Jhostin |
| Estado | Implementado |
| Última actualización | 2026-11-24 |
| Fuentes | `.claude/memory/prd.md`, `.claude/memory/architecture.md` (cadenas de seguridad), petición de la persona |

## 1. Contexto y objetivo

El frontend en React (servido por Vite en `http://localhost:5173` durante el desarrollo) corre en un origen distinto al de la API, así que el navegador bloquea sus peticiones salvo que la API responda con las cabeceras CORS. Hoy la API no las envía: CORS quedó diferido en `rest-foundation` (C-07) y en el PRD. Este feature lo habilita **solo** para `/rest/**`, con los orígenes configurables por propiedad, sin credenciales (el JWT viaja en el header `Authorization`) y sin tocar el MVC ni el resto de rutas. Reabre la decisión de diferir CORS porque el frontend ya va a consumir la API.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Navegador del frontend (origen permitido) | Ninguno para el preflight; el token habitual en las peticiones reales | Enviar el preflight y luego llamar a cualquier endpoint de `/rest/**` con su permiso de siempre. |
| Navegador de otro origen | — | No recibe cabeceras CORS: el navegador impide leer las respuestas. |
| Persona que despliega | — | Define los orígenes permitidos con la propiedad `app.cors.allowed-origins`. |

CORS no cambia los permisos de ningún endpoint ni agrega endpoints.

## 3. Historias de usuario

### HU-01: Preflight desde el frontend permitido
Como frontend en React quiero que el preflight (`OPTIONS`) de mi origen se responda sin token para que el navegador autorice después la petición real.

**Criterios de aceptación**

- **CA-01** — Dado un origen permitido, cuando envía un `OPTIONS` a una ruta de `/rest/**` con `Origin`, `Access-Control-Request-Method` (por ejemplo `POST`) y `Access-Control-Request-Headers: authorization,content-type` y sin token, entonces responde 200 con `Access-Control-Allow-Origin` igual a ese origen, los métodos permitidos y los headers permitidos.
- **CA-02** — Dado un origen permitido, cuando hace el preflight de cada método `GET`, `POST`, `PUT`, `PATCH` y `DELETE`, entonces se acepta.
- **CA-03** — Dado un origen permitido, cuando el preflight es de una ruta pública (`/rest/public/auth/login`) o de una protegida (`/rest/accounts`), entonces el resultado es el mismo y no exige token.
- **CA-04** — Dado un origen permitido, cuando el preflight pide un método o un header fuera de las listas permitidas, entonces responde 403 y no incluye `Access-Control-Allow-Origin`. *(caso de error)*

### HU-02: Llamar a la API desde el origen permitido
Como frontend en React quiero llamar a los endpoints con mi token para leer y escribir datos desde el navegador.

**Criterios de aceptación**

- **CA-05** — Dado un origen permitido y un token válido, cuando hace una petición real (por ejemplo `GET /rest/accounts`) con `Origin` y `Authorization: Bearer`, entonces recibe la respuesta normal del endpoint (mismo código y cuerpo que sin CORS) con `Access-Control-Allow-Origin` igual al origen.
- **CA-06** — Dado un origen permitido y una petición sin token a una ruta protegida, cuando la API responde 401, entonces esa respuesta también lleva `Access-Control-Allow-Origin` para que el frontend pueda leer el error. *(caso de error)*
- **CA-07** — Dado un origen permitido y un token sin permiso para el endpoint, cuando la API responde 403, entonces la respuesta lleva `Access-Control-Allow-Origin`. *(caso de error)*
- **CA-08** — Dado un origen permitido, cuando llama a `POST /rest/public/auth/login`, entonces la respuesta lleva `Access-Control-Allow-Origin` y el frontend puede obtener su token.
- **CA-09** — Las respuestas de CORS no incluyen `Access-Control-Allow-Credentials`: la API no acepta credenciales por cookie.
- **CA-18** — Dado un origen permitido, cuando crea un recurso con éxito (por ejemplo `POST /rest/accounts` con respuesta 201), entonces la respuesta incluye `Access-Control-Expose-Headers` con `Location` para que el frontend pueda leer la URL del recurso creado.

### HU-03: Rechazar los orígenes no permitidos
Como equipo quiero que solo los orígenes configurados puedan usar la API desde un navegador, para no abrirla a cualquier sitio.

**Criterios de aceptación**

- **CA-10** — Dado un origen no permitido, cuando envía un preflight a `/rest/**`, entonces responde 403 y no incluye `Access-Control-Allow-Origin`. *(caso de error)*
- **CA-11** — Dado un origen no permitido, cuando envía una petición real con token, entonces responde 403 y no incluye `Access-Control-Allow-Origin` (Spring rechaza las peticiones CORS de orígenes no permitidos). *(caso de error)*
- **CA-12** — Dado un cliente sin cabecera `Origin` (Postman, curl, Newman), cuando llama a la API, entonces funciona exactamente igual que antes.

### HU-04: Configurar los orígenes por propiedad
Como persona que despliega quiero definir los orígenes permitidos en una propiedad para cambiarlos por ambiente sin recompilar.

**Criterios de aceptación**

- **CA-13** — Dado que no se define `app.cors.allowed-origins`, cuando arranca la aplicación, entonces solo `http://localhost:5173` está permitido.
- **CA-14** — Dado `app.cors.allowed-origins` con varios orígenes separados por comas, cuando llega una petición de cualquiera de ellos, entonces se permite; los demás, no.
- **CA-15** — La propiedad se puede definir por variable de entorno o por configuración del despliegue, y el README documenta cómo en su sección de despliegue, incluido que en el despliegue real se debe definir el origen del frontend.
- **CA-19** — Dado un valor con espacios alrededor de las comas (`http://a.com, http://b.com`) o con entradas vacías (`http://a.com,,`), cuando arranca la aplicación, entonces se recortan los espacios, se descartan las entradas vacías y se permiten los orígenes restantes.
- **CA-20** — Dada la propiedad definida pero vacía, cuando llega cualquier petición con `Origin`, entonces ningún origen está permitido (se comporta como CA-10 y CA-11).
- **CA-21** — Dado un valor que contiene `*`, cuando arranca la aplicación, entonces falla al iniciar con un mensaje claro y no queda ningún origen abierto por error. *(caso de error)*
- **CA-22** — Dados los perfiles `dev` y `prod`, cuando no se define la propiedad, entonces el valor por defecto es el mismo (`http://localhost:5173`) en ambos.

### HU-05: No afectar al resto de la aplicación
Como equipo quiero que CORS no cambie el MVC ni las demás rutas para no introducir regresiones.

**Criterios de aceptación**

- **CA-16** — Dado un `OPTIONS` con `Origin` a una ruta del MVC (`/mvc/**`) o a una ruta de la cadena `@Order(3)` (documentación Swagger), cuando se procesa, entonces se comporta como hoy y no recibe cabeceras CORS.
- **CA-17** — Dado el conjunto de pruebas existente (REST, seguridad, MVC), cuando se ejecuta, entonces sigue en verde sin modificaciones de comportamiento.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | CORS se aplica únicamente a las rutas `/rest/**` (cadena `@Order(1)`); las cadenas `@Order(2)` (MVC) y `@Order(3)` no cambian. | Petición |
| RN-02 | Los orígenes permitidos salen de la propiedad `app.cors.allowed-origins`: una lista separada por comas, con `http://localhost:5173` por defecto en todos los perfiles. Se recortan espacios y se descartan entradas vacías; una propiedad vacía no permite ningún origen; `*` no se acepta y hace fallar el arranque. | Petición; C-03, C-04, C-05 |
| RN-03 | Métodos permitidos: `GET`, `POST`, `PUT`, `PATCH`, `DELETE` y `OPTIONS`. | Petición |
| RN-04 | Headers permitidos: `Authorization` y `Content-Type`. | Petición; `rest-foundation` C-02 |
| RN-05 | No se permiten credenciales (cookies): el token viaja en el header `Authorization`. | Petición |
| RN-06 | El preflight de un origen permitido responde 200 y no exige token; un preflight no autorizado (origen no permitido, o método/header fuera de las listas) responde 403 y no recibe `Access-Control-Allow-Origin`. | Petición; C-01 |
| RN-07 | La API sigue stateless y sin CSRF (cadena `@Order(1)`); CORS no cambia la autenticación ni los permisos de ningún endpoint. | `architecture.md` |
| RN-08 | No se agregan endpoints, permisos ni cambios al modelo de datos. | Petición |
| RN-10 | Se expone el header `Location` (`Access-Control-Expose-Headers`) en las respuestas a orígenes permitidos. | C-02 |
| RN-11 | La duración del caché del preflight (`Access-Control-Max-Age`) queda en el valor por defecto de Spring; no se fija. | C-06 |
| RN-09 | La documentación se actualiza: `architecture.md` deja de decir que CORS está diferido, el README documenta la propiedad en la sección de despliegue y `prd.md` cambia su línea «CORS queda diferido por ahora» a «CORS habilitado en `rest-cors`». | Petición; C-07 |

## 5. Datos calculados

No aplica.

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Responder el preflight `OPTIONS` en `/rest/**` | Autorizar al navegador la petición real de un origen permitido | HU-01, HU-03 |
| Agregar las cabeceras CORS a las respuestas de `/rest/**` (incluidos 401 y 403) | Permitir que el frontend lea respuestas y errores | HU-02 |
| Exponer el header `Location` a los orígenes permitidos | Que el frontend lea la URL de los recursos creados | HU-02 |
| Leer `app.cors.allowed-origins` | Configurar los orígenes por ambiente | HU-04 |
| Documentar la propiedad (README y `architecture.md`) | Que quien despliega sepa cómo configurarla | HU-04 |

Pruebas pedidas: integración con MockMvc del preflight permitido, del preflight rechazado y de una petición real con token.

## 7. Dependencias

- **Necesita de:** `rest-foundation` y `auth-jwt` — cadena `@Order(1)`, filtro JWT y `/rest/public/**`.
- **Ofrece a:** el frontend en React (otro taller) — acceso desde el navegador; y a `rest-docs`/despliegue — la propiedad nueva.

## 8. Fuera de alcance

- Cambios al MVC (`/mvc/**`), a la cadena `@Order(3)` y a la documentación Swagger.
- Autenticación por cookies o sesión en la API.
- El frontend en React en sí.
- Reglas de CORS por endpoint o por método distintas de las globales.
- Cambios al modelo de datos y al contrato de los endpoints.

## 9. Preguntas abiertas

Ninguna (resueltas en la ronda 1; ver §10).

## 10. Clarificaciones

### Ronda 1 — 2026-11-24

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué código devuelve un preflight no autorizado (origen no permitido, o método/header fuera de las listas)? | A) 403 sin cabeceras CORS · B) Libre | A: 403, que es lo que Spring hace de forma nativa; se prueba. | CA-04, CA-10, RN-06 |
| C-02 | ¿Se expone `Location` en las respuestas 201? | A) Sí · B) No | A: `Access-Control-Expose-Headers: Location`. | CA-18, RN-10, §6 |
| C-03 | ¿Cómo se interpreta `app.cors.allowed-origins` (espacios, vacíos, `*`)? | A) Recortar, ignorar vacíos, sin `*` · B) Aceptar `*` · C) Texto tal cual | A: se recortan espacios y se descartan entradas vacías; propiedad vacía = ningún origen. | CA-19, CA-20, RN-02 |
| C-04 | ¿Qué hace la aplicación si la propiedad contiene `*`? | A) No arranca · B) Lo ignora con aviso | A: falla al iniciar con un mensaje claro. | CA-21, RN-02 |
| C-05 | ¿Valor por defecto en producción? | A) El mismo en todos los perfiles · B) `prod` sin default | A: `http://localhost:5173` en todos; el README indica definir el origen real del frontend al desplegar. | CA-15, CA-22, RN-02 |
| C-06 | ¿`Access-Control-Max-Age`? | A) Valor por defecto de Spring · B) 1 h · C) 0 | A: no se fija. | RN-11 |
| C-07 | ¿Se actualiza en `prd.md` la línea «CORS queda diferido por ahora»? | A) Sí · B) No | A: sí, a «CORS habilitado en `rest-cors`». Reabre además la decisión C-07 de `rest-foundation`. | RN-09, §1 |

**Cambios aplicados a la spec**

- HU-01: CA-04 fija 403. HU-02: nuevo CA-18 (`Location` expuesto). HU-03: CA-10 fija 403.
- HU-04: CA-15 ampliado; nuevos CA-19 (espacios y vacíos), CA-20 (propiedad vacía), CA-21 (`*` impide el arranque) y CA-22 (mismo default en todos los perfiles).
- RN-02, RN-06 y RN-09 ajustadas; nuevas RN-10 (`Location`) y RN-11 (`Max-Age` por defecto); §6 con la operación de exponer `Location`; §9 vacía.

**Ajuste posterior (2026-11-24, al aprobar el plan, decisión D-1):** CA-11 pasa a «responde 403 y no incluye `Access-Control-Allow-Origin`», porque Spring rechaza las peticiones reales de orígenes no permitidos; se descarta dejarlas pasar sin cabeceras (exigiría un procesador CORS propio).

**Cambios pendientes fuera de la spec** (confirmados por la persona)

- `prd.md`: cambiar la línea «El frontend en React (otro taller); CORS queda diferido por ahora.» (hecho en esta ronda al confirmarse).
- `architecture.md` y README: se actualizan al implementar (RN-09).
