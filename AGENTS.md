# AGENTS.md

Índice de la carpeta `.claude/`. Lee este archivo primero; luego abre solo lo que necesites.

## Proyecto

Finanzas Personales (Universidad Icesi, Computación en Internet 2): MVC (Thymeleaf) para la gestión de usuarios, roles y permisos, y API REST con JWT para los módulos financieros que consume un frontend en React.
Spring Boot 4.1.1, Java 17, Maven, empaquetado WAR.
Paquete base: `com.icesi`. Contexto de servlet: `/finanzas-personales`.

## Estructura de `.claude/`

| Carpeta | Contenido | Cuándo usarla |
|---------|-----------|---------------|
| [`.claude/skills/`](.claude/skills/) | Skills del proyecto (una carpeta por skill, con su `SKILL.md` y sus plantillas en `templates/`). | Antes de una tarea que una skill ya cubra. |
| [`.claude/memory/`](.claude/memory/) | Contexto del proyecto: propósito, arquitectura y convenciones. | Siempre, antes de escribir código o specs. |
| [`.claude/specs/`](.claude/specs/) | Especificaciones de funcionalidades, escritas como historias de usuario. | Para saber *qué* se debe construir. |
| [`.claude/plan/`](.claude/plan/) | Planes de implementación derivados de una spec. | Para saber *cómo* se construirá. |
| [`.claude/tasks/`](.claude/tasks/) | Tareas concretas y ejecutables derivadas de un plan. | Para saber *qué hacer ahora*. |

## Memory

| Archivo | Descripción |
|---------|-------------|
| [`memory/prd.md`](.claude/memory/prd.md) | Propósito, usuarios, dominio, alcance del Taller 4, backlog de features y responsables. |
| [`memory/architecture.md`](.claude/memory/architecture.md) | Componentes, capas, las dos cadenas de seguridad (MVC y API/JWT), manejo de errores y estructura de carpetas. |
| [`memory/conventions.md`](.claude/memory/conventions.md) | Convenciones de código, nombres, REST, DTOs, mappers, errores, pruebas, Postman, Swagger y git. |

Fuente de verdad del modelo de datos y sus reglas de negocio: [`docs/modelo_datos.md`](docs/modelo_datos.md) (los `RFxx` se citan desde ahí).

## Skills (flujo SDD)

| Skill | Entrada | Salida | Plantillas |
|-------|---------|--------|------------|
| [`sdd-specify`](.claude/skills/sdd-specify/SKILL.md) | Idea o petición | `specs/<feature>.md` | `templates/spec.md` |
| [`sdd-clarify`](.claude/skills/sdd-clarify/SKILL.md) | Spec | Preguntas en la spec y spec actualizada | `templates/clarifications.md` |
| [`sdd-plan`](.claude/skills/sdd-plan/SKILL.md) | Spec clarificada | `plan/<feature>.md` (diseño, contrato de API, pruebas, datos falsos) | `templates/plan.md` |
| [`sdd-tasks`](.claude/skills/sdd-tasks/SKILL.md) | Plan | `tasks/<feature>.md` (archivos, cambios, validaciones) | `templates/tasks.md` |
| [`sdd-implement`](.claude/skills/sdd-implement/SKILL.md) | Tasks | Código, pruebas, Postman e informe `tasks/<feature>-report.md`; antes analiza qué reutilizar | `templates/reuse-analysis.md`, `templates/implementation-report.md` |

## Flujo de trabajo

### SDD de M2 — Jhostin

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `accounts-categories` | [spec](.claude/specs/accounts-categories.md) | [plan](.claude/plan/accounts-categories.md) | [tareas](.claude/tasks/accounts-categories.md) | T01–T16 verificados (670 pruebas en verde); código REST completo y carpeta de Postman agregada al JSON. Exportación/Runner de Postman y cierre de entrega pendientes. |

| `user-profile` | [spec](.claude/specs/user-profile.md) | [plan](.claude/plan/user-profile.md) | [tareas](.claude/tasks/user-profile.md) | T01–T09 verificados (815 pruebas en verde; colección completa en Newman: 143 requests, 0 fallos). Cierre de entrega pendiente. |

| `review-accounts` | [spec](.claude/specs/review-accounts.md) | [plan](.claude/plan/review-accounts.md) | [tareas](.claude/tasks/review-accounts.md) | T01–T13 verificados (1014 pruebas en verde; colección completa en Newman: 240 requests, 0 fallos). Cierre de entrega pendiente. |

Informe de ejecución de `user-profile`: [user-profile-report](.claude/tasks/user-profile-report.md).

Informe de ejecución de M2: [accounts-categories-report](.claude/tasks/accounts-categories-report.md).

### SDD de M3, M4 y M7 — Daniel

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `transactions` | [spec](.claude/specs/transactions.md) | [plan](.claude/plan/transactions.md) | [tareas](.claude/tasks/transactions.md) | Implementado y unido a `develop`. Swagger documentado en `review-transactions-budgets`. |
| `budgets` | [spec](.claude/specs/budgets.md) | [plan](.claude/plan/budgets.md) | [tareas](.claude/tasks/budgets.md) | T01–T09 verificados; código REST completo y carpeta `3 - Presupuestos` en el JSON de Postman. Unido a `develop`. Swagger documentado en `review-transactions-budgets`. |
| `reports` | [spec](.claude/specs/reports.md) | [plan](.claude/plan/reports.md) | [tareas](.claude/tasks/reports.md) | Implementado (T01–T12, 953 pruebas en verde con `clean verify`); 4 endpoints `GET /rest/reports/...` y carpeta `6 - Reportes` en el JSON de Postman (colección completa en verde con newman). Unido a `develop`. Swagger documentado en `review-transactions-budgets`. |
| `review-transactions-budgets` | [spec](.claude/specs/review-transactions-budgets.md) | [plan](.claude/plan/review-transactions-budgets.md) | [tareas](.claude/tasks/review-transactions-budgets.md) | Implementado (T01–T11, 1565 pruebas en verde con `clean verify`): `GET /rest/transactions` paginado y filtrable (RF15), `?status=` en recurrentes (RF17), `alertLevel` y `exceededAmount` en la ejecución de presupuestos y en el resumen del mes (RF19), y "hoy" en America/Bogota. Además documenta con Swagger sus 4 controladores (24 operaciones): el descriptor llega a 57 operaciones documentadas y 12 etiquetas. Colección completa en verde con newman (246 requests, 509 aserciones). Cierre de entrega pendiente. |

Informes de ejecución: [transactions-report](.claude/tasks/transactions-report.md), [budgets-report](.claude/tasks/budgets-report.md), [reports-report](.claude/tasks/reports-report.md) y [review-transactions-budgets-report](.claude/tasks/review-transactions-budgets-report.md). Guía de la carpeta de movimientos: [transactions-postman](.claude/tasks/transactions-postman.md).

### SDD de M5 y M6 — Juan José

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `debts` | [spec](.claude/specs/debts.md) | [plan](.claude/plan/debts.md) | [tareas](.claude/tasks/debts.md) | Implementado: T00–T09, código y carpeta4 verificados con Maven/Newman; Swagger documentado (T06 de revisión). |
| `savings-plans` | [spec](.claude/specs/savings-plans.md) | [plan](.claude/plan/savings-plans.md) | [tareas](.claude/tasks/savings-plans.md) | Implementado: T00–T15, código y carpeta5 verificados con Maven/Newman; Swagger documentado (T06 de revisión). |

Informe parcial de ejecución de M5: [debts-report](.claude/tasks/debts-report.md).

Informe de código y verificación local de M6: [savings-plans-report](.claude/tasks/savings-plans-report.md).

Guía para completar la carpeta compartida de Postman: [debts-postman](.claude/tasks/debts-postman.md). Generada y validada con Newman por excepción autorizada; no acredita exportación de workspace.

### Documentación Swagger — transversal

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `rest-docs` | [spec](.claude/specs/rest-docs.md) | [plan](.claude/plan/rest-docs.md) | [tareas](.claude/tasks/rest-docs.md) | Implementado: T01–T11 verificados (1273 pruebas en verde; colección completa en Newman: 240 requests, 0 fallos); documentación base y 8 controladores de A (33 operaciones). Daniel ya anotó los suyos en `review-transactions-budgets`; Juan José anota los suyos en `review-debts-savings`. Cierre de entrega pendiente. |

### CORS — transversal

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `rest-cors` | [spec](.claude/specs/rest-cors.md) | [plan](.claude/plan/rest-cors.md) | [tareas](.claude/tasks/rest-cors.md) | Implementado: T01–T05 verificados (1905 pruebas en verde con `clean verify`; comprobación real con curl); CORS solo en la cadena `@Order(1)`, orígenes por `app.cors.allowed-origins` / `CORS_ALLOWED_ORIGINS`. Cierre de entrega pendiente. Informe: [rest-cors-report](.claude/tasks/rest-cors-report.md). |

### Refactors transversales — Jhostin

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `refactor-business-clock` | [spec](.claude/specs/refactor-business-clock.md) | [plan](.claude/plan/refactor-business-clock.md) | [tareas](.claude/tasks/refactor-business-clock.md) | Implementado: T01–T09 verificados (1873 pruebas en verde con `clean verify`; Newman completo: 371 requests, 944 aserciones, 0 fallos). Cierre de entrega pendiente (`BusinessClock` + bean `Clock`; 8 servicios migran). |
| `refactor-ownership-lookup` | [spec](.claude/specs/refactor-ownership-lookup.md) | [plan](.claude/plan/refactor-ownership-lookup.md) | [tareas](.claude/tasks/refactor-ownership-lookup.md) | Spec `Clarificada` (4 decisiones, 17 CA; único cambio de texto: el mensaje de «id positivo» en M6); Implementado: T01–T10 verificados (2006 pruebas en verde con `clean verify`; Newman completo: 371 requests, 944 aserciones, 0 fallos, igual que la línea base). `OwnershipLookup` e `IdPolicy` reemplazan las copias; único cambio de texto: el 400 por id no positivo en M6. Cierre de entrega pendiente. Informe: [refactor-ownership-lookup-report](.claude/tasks/refactor-ownership-lookup-report.md). |
| `refactor-test-contexts` | [spec](.claude/specs/refactor-test-contexts.md) | [plan](.claude/plan/refactor-test-contexts.md) | [tareas](.claude/tasks/refactor-test-contexts.md) | Spec `Clarificada` (4 decisiones, 19 CA; incluye las 3 `@SpringBootTest` sin MockMvc); Implementado: T01–T06 verificados (contextos de Spring 18 → 9, 2006 pruebas en verde, cobertura idéntica, mediana de `clean test` 02:49 → 02:39). Base `RestControllerMockTestBase` para las pruebas de controlador con servicios simulados. Cierre de entrega pendiente. Informe: [refactor-test-contexts-report](.claude/tasks/refactor-test-contexts-report.md). |

### Permisos — Jhostin

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `backend-admin-permissions` | [spec](.claude/specs/backend-admin-permissions.md) | [plan](.claude/plan/backend-admin-permissions.md) | [tareas](.claude/tasks/backend-admin-permissions.md) | Implementado: T01–T11 verificados (2075 pruebas en verde con `clean verify`; colección completa en Newman: 385 requests, 973 aserciones, 0 fallos). El rol `ADMIN` pierde `FINANCE_*` y `SAVINGS_MANAGE` y gana `CATALOG_ADMIN` (categorías globales y lectura de tipos de cuenta); `docs/migracion_permisos_admin.sql` aplica el cambio en bases `prod`. Cierre de entrega pendiente. Informe: [backend-admin-permissions-report](.claude/tasks/backend-admin-permissions-report.md). |

### Edición personal — Jhostin

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `personal-edition` | [spec](.claude/specs/personal-edition.md) | [plan](.claude/plan/personal-edition.md) | [tareas](.claude/tasks/personal-edition.md) | Implementado: T01–T14 verificados (1999 pruebas en verde con `clean verify`; colección completa en Newman: 340 requests, 886 aserciones, 0 fallos). Registro con cualquier correo, moneda base fija, sin catálogos de programas ni monedas y datos de demo relativos a hoy. El frontend aún no consume estos cambios. Informe: [personal-edition-report](.claude/tasks/personal-edition-report.md). |

### MVC — Jhostin

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `mvc-admin-accounts` | [spec](.claude/specs/mvc-admin-accounts.md) | [plan](.claude/plan/mvc-admin-accounts.md) | [tareas](.claude/tasks/mvc-admin-accounts.md) | Implementado: T01–T09 verificados (1958 pruebas en verde con `clean verify`); crear, listar con filtros, editar y restablecer contraseña en `/mvc/admin/users`, y `MvcExceptionHandler` conserva la query string. Revisión visual manual y cierre de entrega pendientes. Informe: [mvc-admin-accounts-report](.claude/tasks/mvc-admin-accounts-report.md). |
| `mvc-admin-only` | [spec](.claude/specs/mvc-admin-only.md) | [plan](.claude/plan/mvc-admin-only.md) | [tareas](.claude/tasks/mvc-admin-only.md) | Implementado: T01–T08 verificados (2024 pruebas en verde con `clean verify`; colección completa en Newman: 340 requests, 886 aserciones, 0 fallos). Panel MVC solo para `ADMIN` con la cuenta comprobada en cada petición, registro solo en la API y marca Squared². Revisión visual manual y cierre de entrega pendientes. Informe: [mvc-admin-only-report](.claude/tasks/mvc-admin-only-report.md). |

### Despliegue — Jhostin

| Feature | Spec | Plan | Tareas | Estado actual |
|---------|------|------|--------|----------------|
| `prod-deploy` | [spec](.claude/specs/prod-deploy.md) | [plan](.claude/plan/prod-deploy.md) | [tareas](.claude/tasks/prod-deploy.md) | Implementado: T01–T14 verificados (2157 pruebas en verde con `clean verify` y Docker; colección completa en Newman: 341 requests, 888 aserciones, 0 fallos). Flyway en `dev` y `prod`, cuenta inicial por variables, salud con Actuator, Dockerfile y guía de Render + Neon. Falta crear la base y el servicio reales. Informe: [prod-deploy-report](.claude/tasks/prod-deploy-report.md). |

Los seis documentos base se prepararon juntos por petición de la persona como primer commit documental. Su existencia no salta los estados del flujo: no implementar antes de clarificar las specs, aprobar los planes y activar las tareas.

`specify` → `clarify` → `plan` → `tasks` → `implement`
(`specs/` → `plan/` → `tasks/` → código).

### Revisión M5/M6 — 2026-11-09

`review-debts-savings`: [spec](.claude/specs/review-debts-savings.md), [plan](.claude/plan/review-debts-savings.md), [tareas](.claude/tasks/review-debts-savings.md), [informe](.claude/tasks/review-debts-savings-report.md). Implementado: RF22/RF25/RF28/RF30 y Postman4/5 verificados con Newman por excepción autorizada. Swagger M5/M6 completado en T06 con descriptor/UI verificados; tests de esta continuación no ejecutados. Cambios previos de M6 conservados en stash `Preserve local M6 reports before review fixes 2026-11-09`.

Nombra los archivos de un mismo feature con el mismo slug: `specs/<feature>.md`, `plan/<feature>.md`, `tasks/<feature>.md`. Los slugs válidos están en el backlog de [`memory/prd.md`](.claude/memory/prd.md).

Cada documento lleva un estado en su encabezado (`Borrador` → `Clarificada` / `Aprobado` → `Implementado`). Ninguna skill avanza sobre un documento que no esté en el estado que necesita.

## Reglas para agentes

- Respeta la arquitectura y convenciones de `memory/`; si el código las contradice, avisa en vez de asumir.
- No implementes nada que no esté en una tarea de `tasks/`. Si falta algo, propón actualizar la spec o el plan.
- Nunca inventes una regla de negocio: si no está en la spec ni en `docs/modelo_datos.md`, es una pregunta para `sdd-clarify`.
- No modifiques el módulo MVC (`controller/mvc`, `templates/`, la cadena `@Order(2)`) salvo que la tarea lo pida explícitamente; debe seguir funcionando igual.
- No toques `target/`, `logs/`, `PROMPT.md` ni archivos generados.
- Ejecuta `./mvnw clean test` al cerrar cada tarea; no marques una tarea como hecha con pruebas en rojo.
- Actualiza `memory/` cuando cambie la arquitectura o una convención.
- Mantén este índice al día cuando agregues o elimines archivos en `.claude/`.

Informe de revisión: [review-debts-savings-report](.claude/tasks/review-debts-savings-report.md).

Guías Postman verificadas con Newman: [deudas](.claude/tasks/debts-postman.md) y [planes](.claude/tasks/savings-plans-postman.md).
