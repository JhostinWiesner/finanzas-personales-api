# Spec: Suite de pruebas más rápida (contextos de Spring reutilizados)

| Campo | Valor |
|-------|-------|
| Slug | `refactor-test-contexts` |
| Módulo | Transversal (solo pruebas) |
| Responsable | A — Jhostin |
| Estado | Borrador |
| Última actualización | 2026-11-09 |
| Fuentes | `.claude/memory/conventions.md` (§Pruebas); `.claude/memory/architecture.md` (estructura de `src/test`); reportes de `target/surefire-reports`; barrido del 2026-11-09 |

## 1. Contexto y objetivo

Las pruebas de controlador REST son `@SpringBootTest` con `@AutoConfigureMockMvc` y reemplazan el servicio de cada controlador con `@MockitoBean`. Spring cachea los contextos por su configuración, y cada combinación distinta de `@MockitoBean` produce un contexto nuevo. Los datos de hoy:

- 23 clases usan `@SpringBootTest` (20 con `@AutoConfigureMockMvc`); ninguna usa `@WebMvcTest`.
- Doce clases de controlador declaran un conjunto distinto de servicios simulados, por lo que no comparten contexto entre sí.
- Dos pruebas de concurrencia usan `@DirtiesContext`, que fuerza a recrear el contexto.
- La suma de los tiempos de las clases de prueba en un `clean verify` es de unos 79 segundos (no es el tiempo total de reloj, pero es el orden de magnitud); `AuthControllerRegisterTest` tarda 19 s, en parte por ser la primera en arrancar la aplicación.

El objetivo es reducir el tiempo de la suite, que se ejecuta antes de cada commit (`conventions.md`), **sin perder ninguna prueba, ningún caso ni cobertura y sin tocar código de producción**.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Equipo de desarrollo | — | Es el beneficiario: feedback más rápido antes de cada commit. |
| USER / ADMIN | los de cada endpoint existente | Sin cambios: no se toca código de producción. |

## 3. Historias de usuario

### HU-01: Una suite que corre más rápido
Como equipo de desarrollo quiero que la suite de pruebas termine antes para poder correrla en cada tarea sin costo.

**Criterios de aceptación**

- **CA-01** — Dado el estado actual, cuando se mide `./mvnw clean test` de punta a punta (reloj de pared, tres corridas, misma máquina), entonces el promedio queda registrado como línea base en el informe del feature.
- **CA-02** — Dado el refactor terminado, cuando se vuelve a medir de la misma forma, entonces el tiempo promedio es menor que la línea base en el porcentaje acordado (ver preguntas abiertas).
- **CA-03** — Dado el refactor terminado, cuando se cuentan los contextos de Spring que arranca la suite, entonces son menos que los de hoy.

### HU-02: Sin pérdida de pruebas ni de cobertura
Como equipo de desarrollo quiero la garantía de que acelerar la suite no quita verificaciones.

**Criterios de aceptación**

- **CA-04** — Dado el refactor terminado, cuando se compara la lista de pruebas (clase y método) antes y después, entonces ninguna desaparece ni queda deshabilitada; el total de pruebas ejecutadas es el mismo o mayor.
- **CA-05** — Dado el refactor terminado, cuando se compara la cobertura de JaCoCo por clase de producción, entonces ninguna baja.
- **CA-06** — Dado el refactor terminado, cuando se ejecuta la suite en orden aleatorio de clases y dos veces seguidas, entonces pasa las dos veces (las pruebas que comparten contexto no dependen unas de otras).
- **CA-07** — Dado el refactor terminado, entonces la colección de Postman y el código de `src/main` no tienen ningún cambio.

### HU-03: Las pruebas de seguridad siguen siendo de punta a punta
Como equipo de desarrollo quiero que las pruebas que validan la cadena de seguridad real sigan usando la aplicación completa.

**Criterios de aceptación**

- **CA-08** — Dadas `RestSecurityIntegrationTest`, `AuthRestControllerIntegrationTest` y las pruebas de concurrencia, entonces siguen usando la aplicación completa y la base real de pruebas.
- **CA-09** — Dadas las pruebas de controlador que simulan el servicio, cuando comprueban `401` y `403`, entonces lo hacen con el filtro JWT y `@PreAuthorize` reales, no con una seguridad simulada.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Prohibido `@Disabled` o borrar pruebas para pasar el build. | `conventions.md` §Pruebas |
| RN-02 | Las pruebas de controlador se autentican con un JWT real o con `user(new SecurityUser(...))`; no con `@WithMockUser`. | `conventions.md` §Pruebas |
| RN-03 | `@DisplayName` en español citando la regla o el criterio; el refactor no los cambia. | `conventions.md` §Pruebas |
| RN-04 | Este feature no modifica código de `src/main`, `data.sql` ni la colección de Postman. | Decisión de esta spec |
| RN-05 | Ninguna prueba depende del orden de ejecución ni del estado que deja otra. | Decisión de esta spec |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Línea base de tiempo | Promedio de tres corridas de `./mvnw clean test`, en segundos de reloj | HU-01 |
| Número de contextos | Veces que la suite arranca la aplicación Spring | HU-01 |
| Inventario de pruebas | Lista de clase y método de cada prueba ejecutada | HU-02 |

## 6. Operaciones expuestas

Ninguna. Solo cambian las pruebas.

## 7. Dependencias

- **Necesita de:** todos los features con pruebas de controlador (`accounts-categories`, `review-accounts`, `transactions`, `budgets`, `reports`, `debts`, `savings-plans`, `user-profile`).
- **Coordinar con:** B y C, porque unas veinte clases de prueba son suyas; cualquier feature que añada o cambie pruebas de controlador al mismo tiempo puede generar conflictos de fusión.
- **Ofrece a:** todos los features futuros, con un patrón de prueba de controlador que reutiliza el contexto.

## 8. Fuera de alcance

- Cambiar el código de producción para que las pruebas sean más rápidas.
- Cambiar qué se prueba o cómo se redactan los casos.
- Paralelizar la ejecución de clases de prueba, salvo que se decida en las preguntas abiertas.
- Las pruebas de repositorio (`@DataJpaTest`), que ya usan una porción de la aplicación.

## 9. Preguntas abiertas

- [NECESITA ACLARACIÓN] ¿Cuál es la meta? Se propone una reducción del 30 % en el reloj de `./mvnw clean test`; la línea base real se mide primero (CA-01) y, si el 30 % no es alcanzable, se acuerda otra.
- [NECESITA ACLARACIÓN] ¿Entra la ejecución en paralelo de clases (configuración de Surefire)? Acelera más pero exige que las pruebas con base de datos compartida y las de concurrencia queden aisladas. Opciones: A) no, solo reutilizar contextos; B) sí, además.
- [NECESITA ACLARACIÓN] ¿Se acepta tocar las pruebas de B y C (unas veinte clases) o se limita a las de A y se deja un patrón para que cada quien migre las suyas?
- [NECESITA ACLARACIÓN] ¿Se debe dejar documentado el patrón de prueba de controlador en `conventions.md` (§Pruebas) al terminar?

## 10. Clarificaciones

<Lo llena `sdd-clarify`.>
