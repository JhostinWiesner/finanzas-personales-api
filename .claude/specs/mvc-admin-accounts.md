# Spec: Gestión de cuentas en el MVC (administración)

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-accounts` |
| Módulo | M1 (MVC) |
| Responsable | A — Jhostin |
| Estado | Implementado |
| Última actualización | 2026-11-24 |
| Fuentes | `docs/modelo_datos.md` §Módulo 1 (RF6, RF9), `.claude/memory/prd.md`, petición de la persona (RF1, RF6, RF7 del enunciado del proyecto) |

## 1. Contexto y objetivo

La administración de cuentas del MVC hoy solo lista (paginado), asigna y quita roles, activa, desactiva y elimina. Faltan crear cuentas (RF1), que el administrador elija el rol inicial incluido ADMIN (RF6), buscar y filtrar el listado, editar los datos básicos de una cuenta y restablecer su contraseña sin conocer la anterior (RF7). Este feature es **solo MVC con Thymeleaf**: no agrega ni cambia nada de la API REST. Además corrige que, al volver a la página anterior tras un error, se pierda la query string (por ejemplo `?page=2` o los filtros).

Patrones del Taller 3 que se respetan: GET devuelve la plantilla; todo POST redirige (PRG) con mensajes flash (`successMessage` / `errorMessage`); los formularios llevan token CSRF; el GET de un formulario y su POST tienen URLs distintas; los errores de negocio los atiende el manejador de excepciones del MVC; las plantillas usan el layout común.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| ADMIN | `USER_READ` | Ver el listado con búsqueda y filtros, y el detalle de una cuenta. |
| ADMIN | `USER_WRITE` | Crear cuentas, editar nombre/correo/foto, restablecer contraseña de otra cuenta, activar, desactivar, eliminar y asignar/quitar roles. |
| USER | — | Sin acceso a `/mvc/admin/**` (acceso denegado). El autorregistro sigue creando solo cuentas USER. |

## 3. Historias de usuario

### HU-01: Crear una cuenta
Como administrador quiero crear una cuenta indicando nombre, correo institucional, contraseña inicial, programa y moneda (opcionales) y su rol inicial (USER o ADMIN) para dar de alta personas sin que se autorregistren.

**Criterios de aceptación**

- **CA-01** — Dado un administrador con `USER_WRITE`, cuando abre el formulario de creación, entonces ve los campos nombre, correo, contraseña inicial, confirmación de la contraseña, programa académico, moneda y rol inicial (USER o ADMIN), con USER preseleccionado.
- **CA-02** — Dados datos válidos y rol USER, cuando envía el formulario, entonces se crea la cuenta activa con rol USER (con su programa y moneda; moneda por defecto si no elige), se redirige (PRG) y se muestra un mensaje de éxito.
- **CA-03** — Dados datos válidos y rol ADMIN, cuando envía el formulario, entonces se crea la cuenta activa con rol ADMIN (sin programa ni moneda: el formulario los oculta al elegir ADMIN y, si llegan en la petición, se ignoran), se redirige (PRG) y se muestra un mensaje de éxito.
- **CA-04** — Dado un correo ajeno a `@u.icesi.edu.co` / `@icesi.edu.co`, un correo ya registrado, un nombre vacío, una contraseña que incumple la política o una confirmación distinta de la contraseña, cuando envía el formulario, entonces no se crea la cuenta, se redirige y se muestra el mensaje de error correspondiente. *(caso de error)*
- **CA-05** — Dado un rol distinto de USER o ADMIN en la petición, cuando envía el formulario, entonces no se crea la cuenta y se muestra un error. *(caso de error)*
- **CA-06** — Dada una persona con rol USER (sin `USER_WRITE`), cuando intenta abrir el formulario o enviarlo, entonces recibe acceso denegado y no se crea nada. *(caso de error)*
- **CA-07** — Dado el autorregistro público, cuando una persona se registra, entonces la cuenta tiene solo el rol USER (sin cambios).

### HU-02: Buscar y filtrar el listado de cuentas
Como administrador quiero buscar por nombre o correo y filtrar por rol y por estado, de forma combinable y paginada, para encontrar cuentas rápido.

**Criterios de aceptación**

- **CA-08** — Dado un texto de búsqueda, cuando lo envía, entonces el listado muestra solo las cuentas cuyo nombre **o** correo lo contienen, sin distinguir mayúsculas y sin contar espacios en los extremos.
- **CA-09** — Dado un filtro por rol y/o por estado (A/I), cuando lo aplica, entonces el listado muestra solo las cuentas que cumplen **todos** los criterios activos (búsqueda, rol y estado combinados con "y").
- **CA-10** — Dados filtros activos y varias páginas, cuando pasa a la página anterior o siguiente, entonces los filtros se conservan.
- **CA-11** — Dados filtros vacíos, cuando abre el listado, entonces ve todas las cuentas paginadas como hoy.
- **CA-12** — Dados filtros sin coincidencias, cuando los aplica, entonces ve el mensaje de listado vacío y los filtros siguen visibles para limpiarlos.
- **CA-13** — Dado el listado filtrado, cuando desactiva, activa o elimina una cuenta o falla una acción, entonces vuelve al listado en la misma página y con los mismos filtros (ver HU-06).
- **CA-14** — Dada una persona sin `USER_READ`, cuando abre el listado, entonces recibe acceso denegado. *(caso de error)*
- **CA-34** — Dado un filtro inválido en la URL (estado distinto de A/I, rol inexistente) o una página negativa, cuando abre el listado, entonces ese criterio se descarta (la página negativa se toma como 0) y no se muestra error.
- **CA-35** — Dado un texto de búsqueda con `%` o `_`, cuando lo envía, entonces se buscan como caracteres literales; un texto de más de 100 caracteres se recorta a 100.
- **CA-36** — Dado el listado sin otro criterio de orden, cuando se muestra, entonces las cuentas aparecen ordenadas ascendentemente por nombre completo.

### HU-03: Editar nombre, correo y foto
Como administrador quiero editar el nombre, el correo y la foto de una cuenta para corregir sus datos.

**Criterios de aceptación**

- **CA-15** — Dada una cuenta existente, cuando el administrador abre su formulario de edición, entonces ve nombre, correo y foto con los valores actuales.
- **CA-16** — Dados datos válidos, cuando envía el formulario, entonces los datos se guardan, se redirige (PRG) y se muestra un mensaje de éxito.
- **CA-17** — Dado un correo nuevo fuera de los dominios permitidos o ya usado por otra cuenta, cuando envía el formulario, entonces no se guarda nada y se muestra el error. *(caso de error)*
- **CA-18** — Dado que el correo no cambia (se conserva el mismo, aunque con otras mayúsculas), cuando envía el formulario, entonces no se valida duplicado contra sí misma y se guarda.
- **CA-19** — Dado un nombre vacío, cuando envía el formulario, entonces se muestra el error y los datos no cambian. *(caso de error)*
- **CA-20** — Dado un id inexistente, cuando abre el formulario o lo envía, entonces vuelve a la página anterior con "Recurso no encontrado". *(caso de error)*
- **CA-21** — Dada una persona sin `USER_WRITE`, cuando intenta enviar la edición, entonces recibe acceso denegado. *(caso de error)*
- **CA-37** — Dada la propia cuenta del administrador, cuando abre su formulario de edición, entonces puede cambiar nombre y foto pero el correo aparece de solo lectura; si la petición trae otro correo, este se ignora y el correo no cambia.
- **CA-38** — Dado un campo de foto vacío, cuando envía el formulario, entonces la foto actual no cambia (la foto solo se reemplaza, no se quita).

### HU-04: Restablecer la contraseña de otra cuenta
Como administrador quiero restablecer la contraseña de cualquier otra cuenta con una nueva contraseña y su confirmación, sin pedir la anterior, para recuperar el acceso de quien la olvidó.

**Criterios de aceptación**

- **CA-22** — Dada una cuenta distinta de la propia, cuando el administrador envía una nueva contraseña válida y su confirmación igual, entonces la contraseña queda cambiada (la persona inicia sesión con la nueva y no con la anterior; se acepta aunque sea igual a la actual y aunque la cuenta esté inactiva), se redirige (PRG) y se muestra un mensaje de éxito sin revelar la contraseña.
- **CA-23** — Dada una contraseña que incumple la política (mínimo 8 caracteres, mayúscula, minúscula y número), cuando la envía, entonces no cambia nada y se muestra el error. *(caso de error)*
- **CA-24** — Dada una confirmación distinta de la nueva contraseña, cuando envía, entonces no cambia nada y se muestra el error. *(caso de error)*
- **CA-25** — Dada la propia cuenta del administrador, cuando intenta restablecerla por esta vía, entonces no cambia nada y se le indica que use el cambio de contraseña propio. La pantalla no ofrece la acción sobre la propia cuenta. *(caso de error)*
- **CA-26** — Dado un id inexistente, cuando envía, entonces vuelve a la página anterior con "Recurso no encontrado". *(caso de error)*
- **CA-27** — Dada una persona sin `USER_WRITE`, cuando intenta restablecer, entonces recibe acceso denegado. *(caso de error)*

### HU-05: Mantener las autoprotecciones del administrador
Como administrador quiero que el sistema me impida desactivarme, eliminarme o quitarme el rol ADMIN para no perder el acceso por error.

**Criterios de aceptación**

- **CA-28** — Dado un administrador sobre su propia cuenta, cuando intenta desactivarla, eliminarla o quitarse el rol ADMIN, entonces la operación no se ejecuta y ve el mensaje de error correspondiente (comportamiento actual, sin cambios).
- **CA-29** — Dado un administrador sobre otra cuenta, cuando desactiva, elimina o quita roles, entonces la operación se ejecuta como hoy.

### HU-06: Volver a la página anterior conservando la query string
Como administrador quiero que, si una acción falla, vuelva a la página desde la que la hice con la misma query string (página y filtros) para no perder mi contexto.

**Criterios de aceptación**

- **CA-30** — Dado un error de negocio provocado desde una página con query string (por ejemplo `?page=2&q=ana`), cuando se atiende el error, entonces la redirección vuelve a esa página con la misma query string.
- **CA-31** — Dado un Referer sin query string, cuando se atiende el error, entonces la redirección vuelve a la ruta sin query string (como hoy).
- **CA-32** — Dado un Referer de otro host, sin ruta válida, con ruta fuera del contexto, que empiece por `//` o que sea la misma URL que falló, entonces se redirige a la página por defecto del listado, sin query string (como hoy).
- **CA-33** — Dada la corrección, cuando se ejecutan las pruebas existentes del manejador, entonces la que documentaba la pérdida de la query string se actualiza al nuevo comportamiento y el resto de casos de Referer siguen pasando.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Todas las pantallas de este feature están bajo `/mvc/admin/users`; lectura exige `USER_READ` y toda escritura `USER_WRITE`. | Petición; RF8 |
| RN-02 | Solo un administrador puede crear cuentas ADMIN; como la pantalla es solo de administradores, crear con rol ADMIN reutiliza la creación de administradores existente; el programa y la moneda no aplican a un administrador y se ignoran. El autorregistro sigue dando solo USER. | RF6 |
| RN-03 | Crear con rol USER reutiliza el registro de estudiante/colaborador existente (programa y moneda opcionales; moneda por defecto si no se elige). No se duplica su lógica. | RF1; petición |
| RN-04 | El correo debe pertenecer a `@u.icesi.edu.co` o `@icesi.edu.co`, ser único y se guarda en minúsculas y sin espacios en los extremos; el nombre es obligatorio. | RF9 |
| RN-05 | La contraseña inicial y la restablecida cumplen la política de contraseñas existente (8+ caracteres, mayúscula, minúscula, número). Al crear y al restablecer se pide confirmación igual a la contraseña. | Política existente; C-05 |
| RN-06 | Restablecer contraseña no pide la anterior y requiere confirmación igual a la nueva. El administrador no puede restablecer la suya por esta vía; para eso existe el cambio propio. No se compara con la contraseña actual y se pueden restablecer cuentas inactivas. | RF7; C-02 |
| RN-07 | Editar cambia solo nombre, correo y foto. Si cambia el correo se aplican la validación de dominio y de duplicado de la actualización existente. Roles y estado no se editan aquí. La foto solo se reemplaza (vacío = no cambia). En la propia cuenta del administrador el correo no se modifica. | RF1; C-03, C-04 |
| RN-08 | La búsqueda es "contiene" sobre nombre o correo, sin distinguir mayúsculas; el filtro de estado acepta solo `A` o `I`; el filtro de rol es por nombre de rol existente; los tres se combinan con "y" y se paginan. Un filtro inválido se descarta sin error. Los `%` y `_` del texto son literales y el texto se recorta a 100 caracteres. Orden por defecto: nombre completo ascendente. | RF1; C-06, C-07, C-08 |
| RN-09 | Un administrador no puede desactivarse, eliminarse ni quitarse el rol ADMIN a sí mismo. | Comportamiento actual |
| RN-10 | Todo POST responde con redirección y mensaje flash (`successMessage` / `errorMessage`); el GET de un formulario y su POST tienen URLs distintas; los formularios incluyen el token CSRF. | Patrones del Taller 3 |
| RN-11 | Los errores de validación, conflicto, no encontrado e integridad los atiende el manejador de excepciones del MVC, que vuelve a la página anterior (Referer) con la query string; el filtro de seguridad del Referer (mismo host, bajo el contexto, sin `//`, distinta de la URL que falló) se conserva. Cuando un formulario falla, se vuelve a él vacío (sin conservar lo escrito) con el mensaje de error. | Petición; C-09 |
| RN-12 | La API REST, sus controladores, DTOs y pruebas no se modifican. | Petición; PRD |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Página del listado | Cuentas que cumplen búsqueda, rol y estado, ordenadas por nombre y divididas en páginas de 10. | HU-02 |
| Total de páginas | Total de coincidencias dividido entre el tamaño de página, redondeado hacia arriba. | HU-02 |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Listar cuentas con búsqueda y filtros | Mostrar la página de cuentas que cumplen texto, rol y estado. | HU-02 |
| Mostrar formulario de creación | Pedir los datos de la nueva cuenta y su rol inicial. | HU-01 |
| Crear cuenta | Crear una cuenta USER o ADMIN y redirigir con mensaje. | HU-01 |
| Mostrar formulario de edición | Mostrar nombre, correo y foto actuales. | HU-03 |
| Editar cuenta | Guardar nombre, correo y foto y redirigir con mensaje. | HU-03 |
| Mostrar formulario de restablecimiento | Pedir nueva contraseña y confirmación para otra cuenta. | HU-04 |
| Restablecer contraseña | Cambiar la contraseña de otra cuenta y redirigir con mensaje. | HU-04 |
| Activar / desactivar / eliminar / asignar y quitar rol | Existentes; conservan sus autoprotecciones y vuelven con la query string. | HU-05, HU-06 |

## 7. Dependencias

- **Necesita de:** `user-profile` y el módulo 1 existente — registro de estudiante/colaborador, creación de administrador, actualización de cuenta y política de contraseñas; `MvcExceptionHandler` y el layout compartido.
- **Ofrece a:** nadie. El manejador corregido también lo usan los controladores MVC de roles y permisos, que ganan el mismo comportamiento de conservar la query string.

## 8. Fuera de alcance

- Cualquier cambio en la API REST (RN-12).
- Cambiar roles o estado desde el formulario de edición (ya existen sus acciones).
- Quitar la foto de una cuenta; conservar en el formulario lo escrito tras un error.
- Editar programa académico o moneda de una cuenta existente.
- Restablecer la propia contraseña desde la administración; recuperación por correo o enlace; "olvidé mi contraseña".
- Orden configurable del listado y exportación.
- Cambios al modelo de datos y a los módulos de roles y permisos, salvo el efecto indirecto del arreglo del manejador.

## 9. Preguntas abiertas

Ninguna (resueltas en la ronda 1; ver §10).

## 10. Clarificaciones

### Ronda 1 — 2026-11-24

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | Con rol ADMIN, ¿qué pasa con programa y moneda? | A) Ignorar y ocultar · B) Rechazar si vienen llenos | A: se ocultan en el formulario y se ignoran en el servidor; encaja con la creación de administradores existente. | HU-01, CA-03, RN-02 |
| C-02 | Restablecer contraseña: ¿igual a la actual o cuenta inactiva? | A) Permitir ambas · B) Rechazar igual · C) Solo activas | A: solo política y confirmación; se permiten ambas. | HU-04, CA-22, RN-06 |
| C-03 | ¿El admin edita su propia cuenta? | A) Sin restricción · B) Sin cambiar el correo · C) No | B: nombre y foto sí; el correo es de solo lectura y se ignora si llega otro (la spec adopta "ignorar" en vez de "rechazar"). | HU-03, CA-37, RN-07 |
| C-04 | ¿Cómo se quita la foto? | A) Solo reemplazar · B) Vacío la quita | A: vacío = no cambia; quitar la foto queda fuera de alcance. | HU-03, CA-38, RN-07, §8 |
| C-05 | ¿Confirmación de la contraseña inicial al crear? | A) Un campo · B) Con confirmación | B: igual que el restablecimiento. | HU-01, CA-01, CA-04, RN-05 |
| C-06 | ¿Datos del formulario tras un error de validación? | A) Vacío + error · B) Conservar lo escrito | A: encaja con el manejador (Referer + flash) y PRG. | RN-11, §8 |
| C-07 | ¿Filtros inválidos por URL? | A) Ignorarlos · B) Mostrar error | A: se descartan; página negativa = 0. | HU-02, CA-34, RN-08 |
| C-08 | ¿Orden por defecto y tratamiento del texto de búsqueda? | Orden: nombre / id / fecha · Texto: literal + máx. 100 / sin tratamiento | Orden por nombre ascendente; `%` y `_` literales y máximo 100 caracteres. | HU-02, CA-35, CA-36, RN-08, §5 |
| C-09 | ¿Faltan reglas de RF1, RF6 o RF7 del enunciado? | Sí / No | No: la spec está completa. | Toda la spec |

**Cambios aplicados a la spec**

- HU-01: confirmación de contraseña (CA-01, CA-04); programa y moneda ignorados con ADMIN (CA-03).
- HU-02: nuevos CA-34 (filtros inválidos), CA-35 (búsqueda literal y máx. 100) y CA-36 (orden por nombre).
- HU-03: nuevos CA-37 (propia cuenta, correo solo lectura) y CA-38 (foto solo se reemplaza).
- HU-04: CA-22 acepta contraseña igual a la actual y cuentas inactivas.
- RN-02, RN-05, RN-06, RN-07, RN-08 y RN-11 ajustadas; §5 y §8 actualizadas; §9 vacía.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno: `prd.md`, `conventions.md` y `docs/modelo_datos.md` no cambian.
