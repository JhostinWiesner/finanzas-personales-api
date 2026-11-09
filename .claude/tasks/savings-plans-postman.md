# Postman M6: carpeta 5 - Planes de ahorro

Estado: preparación; faltan autorización para generación programática o acceso al workspace compartido, exportación y Runner. No marcar T14 ni review-debts-savings T04 completos con esta guía.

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

400: monto inválido/futuro, meta pasada al crear, cuenta propia archivada, invitar individual, cambiar modalidad con historial, cuota/fecha inválidas, salida del propietario o de invited/rejected, cambios/aportes en C/R y edición de aporteR.

401: sin bearer/token inválido. 403: sin SAVINGS_MANAGE o miembro accepted administra plan. 404: plan ajeno, cuenta ajena, aporte bajo otro plan, escritura de aporte ajeno y no miembro intentando salida propia. 409: invitación duplicada y DELETE de plan con historial/miembros extra.

La ruta con id `participants/{id}/withdraw` sigue siendo administración del propietario; no sustituye la ruta `me` del actor. Mantener los dos contratos.

## Cierre

Validar la colección completa desde dev recién iniciado. Los planes con historial permanecen; no borrar auditoría para limpiar. El informe debe distinguir ejecución con Newman, si se autoriza esa excepción, de un Runner/exportación del workspace compartido. No acreditar lo que no se ejecute.
