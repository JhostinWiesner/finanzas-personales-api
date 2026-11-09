# Spec: Pendientes de revisión de deudas y ahorro

| Campo | Valor |
|-------|-------|
| Slug | `review-debts-savings` |
| Módulo | M5 y M6 |
| Responsable | C — Juan José Aponza |
| Estado | Implementado — validado con Maven y Newman |
| Última actualización | 2026-11-09 |
| Fuentes | Petición de Juan José e imagen de pendientes de Jhostin; `docs/modelo_datos.md` §§M5/M6; specs `debts`, `savings-plans` y `reports` |

## 1. Contexto y objetivo

Completar RF22, RF25, RF28 y RF30 sobre los módulos ya integrados en develop, y terminar las carpetas pendientes de Postman M5/M6. Mantener contratos existentes y añadir únicamente las capacidades solicitadas.

## 2. Actores y permisos

Resumen de deudas: FINANCE_READ y datos del principal. Avance y retiro voluntario: SAVINGS_MANAGE. ADMIN no omite la pertenencia ni puede elegir al actor desde el body.

## 3. Historias y aceptación

### HU-01 — Resumen personal de deudas (RF22)
Como usuario quiero conocer mi saldo por pagar y cobrar, con las deudas vencidas y próximas.

- CA-01: GET `/rest/debts/summary` devuelve200, total pendiente tipoD y tipoA, sin contar abonos dos veces ni deudas cerradas.
- CA-02: vencidas = vencimiento anterior a hoy Bogotá; próximas = hoy hasta hoy+30 inclusive, ventana ya establecida en reports CA-03/04. Listas separadas ordenadas por fecha/id, con saldo pendiente, contraparte, tipo e id.
- CA-03: sin deudas devuelve ceros y listas vacías; nunca datos de otro usuario. 401 sin JWT y 403 sin FINANCE_READ.
- CA-04: varias consultas del resumen deben representar la misma instantánea, incluso si se confirma un abono durante la lectura.

### HU-02 — Avance accionable y participante identificado (RF25/RF28)
Como participante aceptado quiero ver cuánto falta para la meta, cuánto aportar mensualmente y el nombre de cada participante.

- CA-05: GET progreso conserva los campos previos y agrega remainingAmount y monthlyRequired al avance global; cada entrada individual agrega participantName.
- CA-06: aportesR no suman; si se supera la meta remainingAmount es0.00 y monthlyRequired es0.00 mientras la fecha siga vigente (null si venció), sin limitar el porcentaje existente.
- CA-07: meta actual, futura y vencida no producen división por cero. Meses completos entre hoy y meta, mínimo 1 para metas vigentes; cuota restante/meses redondeada hacia arriba a centavos; null si venció.
- CA-08: las sumas global e individual se obtienen de una misma lectura de aportes; el nombre se obtiene de la cuenta del participante, sin correo/hash.
- CA-09: ajeno o membresía no aceptada no accede al avance completo (404); conservar acceso propio histórico de aportes.

### HU-03 — Retiro voluntario (RF30)
Como participante aceptado quiero abandonar un plan activo por decisión propia.

- CA-10: PATCH `/rest/savings-plans/{planId}/participants/me/withdraw` devuelve200 y la membresía del actor en withdrawn, sin body que permita escoger otra persona.
- CA-11: conservar todos los aportes; pierde acceso al plan y nuevas aportaciones, conserva lectura/retiro de aportes propios, y puede ser reinvitado en la misma fila.
- CA-12: propietario400, no miembro404, invited/rejected400 (invitación se responde con reject), C/R400 por la política existente de cambios de membresía; repetir el retiro propio en plan activo devuelve200 withdrawn.
- CA-13: la ruta del propietario para retirar a otros continúa funcionando con sus permisos previos. Sin JWT401 y sin SAVINGS_MANAGE403.

### HU-04 — Validación compartida en Postman
Como equipo quiero ejecutar M5/M6 desde login y comprobar estados, pertenencia, nuevos contratos y efectos sobre el saldo de cuenta.

- CA-14: carpetas `4 - Deudas` y `5 - Planes de ahorro`, Casos felices/errores, fechas dinámicas, ids creados, dos usuarios, scripts pm.test y limpieza viable; sin modificar carpetas ajenas.
- CA-15: colección ejecutada sobre dev recién iniciado; Juan José autorizó generación programática reproducible y Newman el2026-11-09 en lugar de exportación/Runner del workspace. No presentar una guía ni MockMvc como Newman. No borrar historial para limpiar.

## 4. Reglas de negocio y origen

| Regla | Fuente |
|-------|--------|
| RN-01: resumen privado de saldos pendientes D/A, no montos originales ni suma de otras personas | RF22 solicitado; saldo definido en modeloM5 |
| RN-02: vencidas antes de hoy; próximas desde hoy hasta30 días inclusive | reports CA-03/04, sin reabrir esa ventana |
| RN-03: restante no negativo y cuota mensual calculada, no persistida | RF25; C-01 resuelta por Juan José (meses completos, null vencida) |
| RN-04: nombre visible de cada participante en progreso, sin datos sensibles | RF28 solicitado |
| RN-05: actor puede retirarse, propietario no; aportes e historial conservados | RF30 solicitado y decisiones previas C-02/C-02b |
| RN-06: solo planesA admiten cambios de membresía; no se añaden fondos, reactivaciones ni cierres automáticos | savings-plans RN-09..15 |

## 5. Datos calculados

Saldo de deuda = total−SUM(abonos). Totales separados por tipoD/A sobre pendientes. remainingAmount = max(meta−SUM(aportesA),0). monthlyRequired = null si objetivo < hoy; en otro caso restante / max(1, meses completos entre hoy y objetivo), redondeado hacia arriba a dos decimales.

## 6. Operaciones

GET resumen; GET progreso ampliado; PATCH retiro propio; carpetas Postman de módulos completos, incluidas operaciones existentes.

## 7. Dependencias y fuera de alcance

Necesita auth-jwt, M2 y M5/M6 de develop. Para Postman se aplicó la excepción autorizada de generación programática y validación Newman. Sin cambios de entidades, MVC, reglas de otros módulos, paginación, infraestructura Swagger, refactor de reloj compartido ni lookup global de pertenencia. Swagger sigue diferido a rest-docs.

## 8. Clarificaciones

- C-01: Juan José eligió «Usar meses completos restantes y null si la fecha ya venció». Para metas vigentes con menos de un mes completo se usa divisor1 para evitar división por cero; no se cuentan ambos meses calendario. Redondeo hacia arriba a centavos conservado de la propuesta.
- Alcance RF30 solicitado por Juan José el2026-11-09 sustituye la restricción previa de solo propietario para la salida de la propia membresía; no cambia la administración de terceros ni la prohibición de salida del propietario.
