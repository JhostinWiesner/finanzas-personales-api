# Postman M6: carpeta 5 - Planes de ahorro

Estado: Implementado al 2026-11-09. Autorizada excepción de generación programática mediante script Node.js y validación con Newman 6.2.3 (310 requests, 807 assertions, 0 fallos en la colección completa; carpeta `5 - Planes de ahorro` con 78 requests + login Mateo). T14 completada.

## Preparación

Agregar la carpeta a la colección única, entre `4 - Deudas` y `6 - Reportes`, con `Casos felices` y `Casos de error`. Conservar otras carpetas. Login de Laura/Mateo en `0 - Login`, variables `tokenUser`/`tokenMateo`; todos los logins responden `accessToken`. Crear cuentas financieras propias en la preparación de esta carpeta y guardar `planAccountId`/`planMateoAccountId`. No reutilizar cuentas creadas por otro módulo ni ids fijos de semilla. Base `{{baseUrl}}/rest/savings-plans`.

Fechas en pre-request de carpeta: obtener hoy Bogotá y fecha objetivo futura. Usar `planId`, `planParticipantId`, `planContributionId` y `planMateoContributionId` como variables de colección. Cada request comprueba HTTP y cuerpo; cada POST comprueba Location y guarda id.

## Orden de casos felices

1. Preparar cuenta propia de Laura y de Mateo; consultar saldos iniciales con M2.
2. POST plan compartido con meta100 y fecha futura; guardar planId. GET lista/detalle y participantes: propietario accepted automático.
3. Invitar Mateo, guardar planParticipantId; GET invitaciones de Mateo. Antes de aceptar, GET plan404.
4. Aceptar con Mateo, GET plan200; PUT meta individual por propietario, consultar miembro.
5. Aportar50 con Laura y60 con Mateo desde sus cuentas; conservar ambos ids.
6. GET progreso: accumulatedAmount110, percentage110, remainingAmount0, monthlyRequired0 para meta vigente; cada participante incluye participantName, sin correo/hash/cuenta financiera ajena.
7. Consultar saldos M2: descuentan aportes activos. GET listado compartido y lectura de aporte individual.
8. Editar el aporte de Mateo de60 a30; avance80 y restante20, cuota =20/max(1,meses completos), CEILING2.
9. PATCH `/{planId}/participants/me/withdraw` con Mateo:200 withdrawn. Repetir200. GET plan404; GET contributions?mine=true conserva su historial. El saldo/avance conserva su aporte activo30.
10. PATCH retiro del aporte propio con Mateo:200R, repetir200R; cuenta recupera30 y avance queda50.
11. Reinvitar Mateo:200 y mismo planParticipantId, aceptar y aportar60 nuevamente.
12. Cerrar por propietario al alcanzar110; GET estadoC. Retirar aporte propio de Mateo aun cerrado; archivar plan; retirar aporte propio de Laura aun archivado. No borrar historial.
13. Crear plan individual vacío, PUT válido y DELETE204. La cuota null de una meta vencida se acredita en JUnit; Postman solo puede probarla si existe un fixture histórico autorizado. No enviar fecha pasada a POST para preparar un caso que viola validación.

## Errores

400: monto inválido/futuro, meta pasada al crear, cuenta propia archivada (mediante PUT /rest/accounts/{id} con status R), invitar individual, cambiar modalidad con historial, cuota/fecha inválidas, salida del propietario o de invited/rejected, cambios/aportes en C/R y edición de aporteR.

401: sin bearer/token inválido. 403: sin SAVINGS_MANAGE o miembro accepted administra plan. 404: plan ajeno, cuenta ajena, aporte bajo otro plan, escritura de aporte ajeno y no miembro intentando salida propia. 409: invitación duplicada y DELETE de plan con historial/miembros extra.

La ruta con id `participants/{id}/withdraw` sigue siendo administración del propietario; no sustituye la ruta `me` del actor. Mantener los dos contratos.

## Cierre

Validar la colección completa desde dev recién iniciado. Los planes con historial permanecen; no borrar auditoría para limpiar. El informe debe distinguir ejecución con Newman, según la excepción autorizada, de un Runner/exportación del workspace compartido. No acreditar lo que no se ejecute.

## Guía de generación y ejecución (Actualizada al 2026-11-09)

1. **Generación del JSON:** Con el script generador validado, ejecutar:
   ```bash
   node src/test/postman/generate-debts-savings.cjs
   ```
2. **Pruebas unitarias del generador (4/4 pruebas):**
   ```bash
   node --test src/test/postman/generate-debts-savings.test.cjs
   ```
3. **Ejecución de la colección completa con Newman:**
   ```bash
   npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json
   ```
*Contratos de referencia (cuota vencida verificada con JUnit):*
- Cuenta archivada M2 se prepara con `PUT /rest/accounts/{id}` con `status: "R"` (no `PATCH /rest/accounts/{id}/archive`).
- Cuota mensual usa meses completos entre fechas (`max(1, meses_completos)` si está vigente con menos de 1 mes), redondeo `CEILING` a 2 decimales y `null` si ya venció.
- Respuestas de progreso y participantes incluyen `participantName`.
- Participante retirado voluntariamente (pasa de `accepted` a `withdrawn` en un plan A) conserva sus aportes activos en el acumulado y avance del plan, conservando lectura e historial propio.
*Nota de transparencia:* La colección fue generada y validada vía script y Newman; no se afirma haber realizado exportación directa manual desde el workspace de Postman. Se preservaron las variables y logins anteriores; se añadió el login auxiliar de Mateo y variables propias de M5/M6. Las demás carpetas permanecen intactas.
