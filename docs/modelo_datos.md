# Finanzas Personales — Universidad Icesi
## Documentación del modelo de datos relacional

Este documento acompaña al archivo `finanzas_personales_modelo.sql` y explica las decisiones de diseño detrás del modelo, además de las reglas de negocio que **no quedan reforzadas por la base de datos** y que deben implementarse en la capa de servicio de Spring Boot.

> **Nota sobre el motor de base de datos:** el DDL está escrito en sintaxis Oracle (para generar el diagrama en Data Modeler), pero la aplicación real se construirá con Spring Boot / JPA, probablemente sobre otro motor (PostgreSQL, MySQL o H2). Por eso el modelo evita triggers de Oracle: cualquier regla que en un entorno "puro SQL" resolveríamos con un trigger, aquí queda explícitamente marcada como responsabilidad del código Java.

---

## Convenciones generales

- Todos los campos de estado usan códigos cortos (`CHAR(1)` o similar) en vez de texto libre, para mantener consistencia e integridad.
- **Ningún dato derivable se almacena.** Saldos, montos consumidos, porcentajes de avance, etc. siempre se calculan con consultas (`SUM`, `JOIN`) sobre las tablas base. Esto evita que un valor "se desincronice" si alguien olvida actualizarlo tras un INSERT/UPDATE/DELETE. La contrapartida es que algunas consultas de reporte son un poco más elaboradas — se considera un costo aceptable frente al riesgo de inconsistencia, dado el volumen de datos esperado (uso de un estudiante, no un sistema masivo).
- Las tablas con nombres que podían confundirse (`Cuenta` de acceso vs. `Cuenta` financiera) se renombraron explícitamente: **`cuenta_acceso`** (login) y **`cuenta_financiera`** (dinero), para que ningún nombre de tabla quede ambiguo.

---

## Módulo 1 — Cuentas de acceso, roles y permisos

**Tablas:** `cuenta_acceso`, `perfil_usuario`, `rol`, `permiso`, `rol_permiso`, `cuenta_acceso_rol`

- `cuenta_acceso` es la **superclase**: guarda lo que toda cuenta necesita para autenticarse (correo, contraseña, nombre, foto), sin importar si es administrador o usuario.
- `perfil_usuario` es la **subclase** (relación 1:1 vía `cuenta_acceso_id` como PK y FK a la vez): solo existe una fila aquí para cuentas con rol "Usuario" (estudiante/colaborador), y guarda lo que un administrador no necesita (`programa_academico`, `moneda`). Una cuenta de administrador simplemente no tiene fila en esta tabla.
- `rol` y `permiso` son catálogos administrables (no `ENUM` fijo), porque el enunciado permite crearlos/editarlos/eliminarlos dinámicamente (RF2–RF4).
- `rol_permiso` y `cuenta_acceso_rol` son tablas de relación N:M.

**Validaciones que quedan para la aplicación:**
- El dominio del correo debe ser `u.icesi.edu.co` (RF9) — no se puede forzar con `CHECK` de forma robusta (habría que validar formato de correo completo), se valida en el backend.
- Las cuentas de administrador solo las puede crear otro administrador (RF6) — es una regla de autorización, no de estructura.
- Restringir el acceso a los módulos de administración solo al rol Administrador (RF8) — se resuelve con el sistema de permisos ya modelado, verificado en cada endpoint.

---

## Módulo 2 — Cuentas financieras y categorías

**Tablas:** `tipo_cuenta_financiera`, `cuenta_financiera`, `categoria`

- `tipo_cuenta_financiera` es catálogo administrable (efectivo, cuenta bancaria, billetera digital, y lo que el admin agregue después).
- `categoria` usa **un solo esquema con dueño opcional**: `cuenta_acceso_id = NULL` significa categoría predefinida por el admin; con valor, es una categoría propia del usuario. Esto evita tener dos tablas separadas (`categoria_predefinida` / `categoria_usuario`) que complicarían las FKs desde `movimiento` y `presupuesto`.
- **El saldo de una cuenta financiera no se almacena.** Se calcula como:
  ```
  saldo_actual = saldo_inicial
               + SUM(monto de movimiento, con signo según ingreso/gasto)
               - SUM(monto de aporte_plan hecho desde esa cuenta)
  ```
  Como es una fórmula, cualquier INSERT/UPDATE/DELETE sobre `movimiento` o `aporte_plan` queda reflejado automáticamente la próxima vez que se consulta — no requiere lógica adicional para mantenerlo sincronizado.

**Validaciones que quedan para la aplicación:**
- Una categoría propia solo se puede editar/eliminar si no tiene movimientos asociados (RF13). La FK `movimiento.categoria_id` no tiene `ON DELETE CASCADE` (Oracle usa `RESTRICT` por defecto), así que la base de datos ya impide el borrado si hay movimientos — pero conviene validar en la aplicación para dar un mensaje de error claro en vez de dejar que falle el `DELETE`.

---

## Módulo 3 — Movimientos y movimientos recurrentes

**Tablas:** `movimiento_recurrente`, `movimiento`

- Son dos entidades **conceptualmente distintas** (no superclase/subclase): `movimiento_recurrente` es una plantilla/previsión, `movimiento` es un registro real ya ocurrido. Comparten nombres de columna (`monto`, `descripcion`) pero no representan el mismo hecho — por eso no se fusionan.
- `movimiento.categoria_id` es **nullable**, igual que `movimiento.movimiento_recurrente_id`. El `CHECK ck_mov_origen` obliga a que se dé **exactamente una** de las dos rutas:
  - Movimiento manual → tiene `categoria_id`, no tiene `movimiento_recurrente_id`.
  - Movimiento generado desde un recurrente → tiene `movimiento_recurrente_id`, **no** tiene `categoria_id` propia (la hereda siempre del recurrente vía `JOIN`).
  
  Esto refleja que, según RF17, al confirmar una ocurrencia solo se puede ajustar el **monto**, no la categoría — con este diseño es estructuralmente imposible que un movimiento generado desde un recurrente termine con una categoría distinta a la de su plantilla.
- **Un movimiento recurrente no afecta el saldo por sí solo.** Solo cuando se confirma (se inserta una fila real en `movimiento`) se refleja en el cálculo de saldo.

**Validaciones que quedan para la aplicación:**
- La imagen de soporte (`imagen_soporte`) solo debería diligenciarse cuando el movimiento es un gasto (RF14). No se puede expresar con `CHECK` porque requeriría consultar el tipo de la categoría en otra tabla — se valida en el backend.
- Al confirmar una ocurrencia de un recurrente, actualizar `proxima_fecha` según la periodicidad — es lógica de aplicación, no de la base de datos.

---

## Módulo 4 — Presupuestos

**Tabla:** `presupuesto`

- **Diseño con histórico:** un presupuesto por combinación `(cuenta_acceso_id, categoria_id, mes, anio)` — cada mes es independiente, así que cambiar el tope en un mes no afecta el registro de meses anteriores ni futuros.
- El "consumido", "disponible" y "% de avance" (RF19) se calculan siempre contra el presupuesto del **mes en curso**, filtrando `movimiento` por fecha:
```
  consumido = SUM(monto de movimiento de esa categoría, del usuario, en el mes/año del presupuesto)
  disponible = monto_tope - consumido
```
  Como `movimiento.fecha` guarda la fecha real de cada registro, y ahora `presupuesto` también guarda su propio mes/año, se puede reconstruir el estado de cualquier mes pasado sin ambigüedad.
 
**Validaciones que quedan para la aplicación:**
- Un presupuesto solo debe poder crearse sobre una categoría de tipo gasto ('G'), nunca ingreso (RF18). No se puede forzar con `CHECK` (requeriría subconsulta a `categoria`); se valida en el backend.
- La alerta de "tope superado o por superarse" (RF19) es pura lógica de presentación al cargar el panel — no requiere ninguna columna ni tabla adicional.
- Si se quiere que el presupuesto de un mes se sugiera o copie automáticamente a partir del mes anterior, esa copia es una operación de la aplicación (p. ej. al iniciar sesión o al consultar un mes sin presupuesto definido) — no algo que la base de datos haga por sí sola. Comportamiento sugerido: al detectar que el mes/año consultado no tiene ninguna fila en `presupuesto` para ese usuario, el backend consulta los presupuestos del mes anterior y se los presenta como **sugerencia editable** (no los inserta todavía); solo si el usuario confirma (aceptando todos, ajustando algunos, o descartando la sugerencia) se hace el `INSERT` real con el `mes`/`anio` actual. Así se evita crear presupuestos que el usuario no pidió explícitamente.

---

## Módulo 5 — Deudas

**Tablas:** `deuda`, `abono_deuda`

- `contraparte` es **texto libre**, no una FK a `cuenta_acceso`. El enunciado aclara explícitamente que la plataforma "no es un sistema de cobro entre compañeros" y no gestiona ni reclama las deudas — es un registro unilateral de quien la crea, no una relación bidireccional entre dos cuentas.
- El saldo pendiente de una deuda tampoco se almacena:
  ```
  saldo_pendiente = monto_total - SUM(abonos de esa deuda)
  ```

**Validaciones que quedan para la aplicación:**
- Cerrar automáticamente la deuda (`estado = 'C'`) cuando el saldo pendiente llegue a 0 (RF21) — se ejecuta en el servicio de Spring Boot cada vez que se registra un abono.
- Impedir que la suma de abonos supere `monto_total` — no se puede expresar con `CHECK` simple (requeriría subconsulta); se valida en el backend.

---

## Módulo 6 — Planes de ahorro (individuales y compartidos)

**Tablas:** `plan_ahorro`, `participante_plan`, `aporte_plan`

- `es_compartido` es solo una bandera informativa — **todo plan**, compartido o no, tiene siempre al menos una fila en `participante_plan` (el propietario, creada automáticamente al crear el plan con estado `'aceptado'`). Esto unifica el modelo: no hay dos caminos distintos para aportar según si el plan es compartido.
- `aporte_plan` apunta a `participante_plan`, **no directamente a `plan_ahorro`**. Esto hace estructuralmente imposible que alguien aporte a un plan sin antes haber sido invitado y haber aceptado (RF27) — la integridad referencial refuerza la regla de negocio, no depende solo de la validación en código.
- `meta_individual` es nullable (RF31: la meta individual es opcional, la asigna el propietario).
- El saldo de una cuenta financiera (Módulo 2) descuenta los aportes hechos desde ella — ver fórmula en el Módulo 2.
- `aporte_plan.estado` ('A' activo / 'R' retirado): retirar un aporte (RF24) **no borra la fila**, la marca como retirado. Esto conserva el historial para auditoría y transparencia entre participantes de un plan compartido. Todos los cálculos de avance y de saldo de cuenta financiera deben filtrar `WHERE estado = 'A'`:
```
  monto_acumulado_plan = SUM(monto) FROM aporte_plan WHERE ... AND estado = 'A'
  saldo_actual (cuenta financiera) = saldo_inicial + SUM(movimiento con signo) - SUM(aporte_plan.monto WHERE estado = 'A')
```

**Validaciones que quedan para la aplicación:**
- Retirar un aporte es un `UPDATE ... SET estado = 'R'`, no un `DELETE` — la aplicación debe usar siempre esta operación en vez de eliminar la fila.
- Un participante solo puede editar/eliminar sus **propios** aportes (RF29) — se valida comparando el usuario autenticado contra el dueño de la fila en `participante_plan`, no hay forma de expresarlo en la estructura relacional (la BD no sabe "quién pregunta").
- Solo el propietario puede retirar participantes, cerrar o archivar el plan (RF30) — regla de autorización en el backend.
- Visibilidad: quien no sea participante no debe poder ver el plan ni sus aportes (RF32) — se resuelve filtrando siempre por `participante_plan` en las consultas del backend; la base de datos no impone esto por sí sola.
- El plan se cierra automáticamente al alcanzar la meta — es opcional/manual según RF30 ("cerrar el plan cuando se alcance la meta"), se dispara desde el servicio.

---

## Módulo 7 — Reportes (RF33)

No agrega tablas nuevas. Cada elemento del panel de reportes se resuelve con consultas sobre las tablas anteriores:

| Elemento del reporte | Fuente de datos |
|---|---|
| Resumen del mes en curso | `movimiento` (ingresos/gastos del mes) + `presupuesto` (estado) + `deuda` (próximas a vencer) |
| Distribución de gastos por categoría | `movimiento` agrupado por categoría efectiva (propia o heredada del recurrente) |
| Comparación ingresos vs. gastos por mes | `movimiento` agrupado por mes y por `categoria.tipo` |
| Evolución del ahorro acumulado | `aporte_plan` agrupado por fecha, vía `participante_plan` (se interpretó como aportes a planes de ahorro, no como balance general de ingresos−gastos) |

---

## Resumen de reglas de negocio a implementar en Spring Boot (no reforzadas por la BD)

1. Validar que el correo de registro termine en `u.icesi.edu.co`.
2. Solo un administrador puede crear otra cuenta de administrador.
3. Restringir endpoints de administración al rol Administrador.
4. No permitir editar/eliminar una categoría propia con movimientos asociados (mensaje amigable antes de que falle la FK).
5. La imagen de soporte en movimientos solo aplica a gastos.
6. Actualizar `proxima_fecha` de un recurrente al confirmar una ocurrencia.
7. Un presupuesto solo se puede crear sobre categorías de tipo gasto.
8. Cerrar automáticamente una deuda cuando su saldo pendiente llegue a 0.
9. No permitir abonos que superen el saldo pendiente de una deuda.
10. Un participante solo puede editar/eliminar sus propios aportes a un plan.
11. Solo el propietario de un plan compartido puede retirar participantes, cerrarlo o archivarlo.
12. Filtrar siempre por participación al consultar planes de ahorro y sus aportes (control de visibilidad).
