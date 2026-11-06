# Preparación de Postman: deudas y abonos

Estado: guía preparada; exportación desde workspace y Collection Runner pendientes. T08 no se considera completada con esta guía.

Agregar la carpeta `Deudas` a la colección compartida `Finanzas Personales API`, después de `0 - Login`. No editar a mano el JSON exportado ni modificar las carpetas ajenas.

## Preparación

El PR #20 proporciona `POST {{baseUrl}}/rest/public/auth/login`, body `{"email":"laura.perez@icesi.edu.co","password":"password123"}` y respuesta `accessToken`. `baseUrl` incluye `/finanzas-personales`.

Variables de colección: `tokenUser` (Laura), `tokenMateo`, `tokenNoPermissions` (fixture del PR #19), `debtId`, `otherDebtId`, `paymentId`, `secondPaymentId`, `today`.

Pre-request de carpeta:

```javascript
pm.collectionVariables.set("today", new Date(Date.now() - 5 * 60 * 60 * 1000).toISOString().slice(0, 10));
```

Rutas base `{{baseUrl}}/rest/debts`. Header `Authorization: Bearer {{tokenUser}}`, excepto los casos señalados. Separar `Casos felices` y `Casos de error`, manteniendo el orden de creación y limpieza.

## Secuencia

| Orden | Request | Resultado esperado |
|---|---|---|
| 1 | POST base: `{"counterparty":"Prueba Runner","type":"D","totalAmount":100,"originDate":"{{today}}","dueDate":"{{today}}","description":"Prueba"}` | 201 + Location; guardar debtId. |
| 2 | GET base y GET `/{debtId}` | 200, deuda propia y status P. |
| 3 | POST `/{debtId}/payments`: `{"amount":40,"date":"{{today}}"}` | 201 + Location anidado; guardar paymentId. |
| 4 | GET `/{debtId}/balance` | pagado40, pendiente60, P. |
| 5 | POST abono61 | 400, conserva pagado40. |
| 6 | POST abono60 | 201; guardar secondPaymentId. |
| 7 | GET balance y deuda | pagado100, pendiente0, C. |
| 8 | PUT `/{debtId}/payments/{secondPaymentId}` con monto30 y fecha today | 200; balance pagado70, pendiente30, P: reapertura. |
| 9 | PUT `/{debtId}` con total60 y demás campos originales | 400: total menor que lo pagado. |
| 10 | PUT deuda con total70 | 200; C al igualar lo pagado. |
| 11 | GET lista de abonos y GET abono individual | 200, ids correctos y sin entidad de usuario anidada. |
| 12 | DELETE deuda con abonos | 409. |
| 13 | DELETE segundo abono | 204; deuda reabierta, saldo30. |
| 14 | DELETE primer abono y DELETE deuda | 204 ambos; no quedan recursos creados. |

Para cada POST, capturar id y comprobar Location:

```javascript
pm.test("Creado", () => pm.response.to.have.status(201));
pm.test("Location presente", () => pm.expect(pm.response.headers.get("Location")).to.be.ok);
pm.collectionVariables.set("debtId", pm.response.json().id);
```

Validación de saldo (cambiar números según el paso):

```javascript
pm.test("Saldo y estado coherentes", () => {
  const body = pm.response.json();
  pm.expect(body.paidAmount).to.eql(40);
  pm.expect(body.pendingAmount).to.eql(60);
  pm.expect(body.status).to.eql("P");
});
```

## Errores y aislamiento

- 400: monto cero/negativo, más de dos decimales, contraparte vacía, tipo inválido, vencimiento anterior al origen, abono futuro o anterior al origen. Cambiar origen a una fecha posterior a un abono existente también se rechaza.
- 401: GET sin token o token inválido; cuerpo vacío de la cadena de seguridad.
- 403: usuario sin FINANCE_READ consulta; sin FINANCE_WRITE crea/edita/elimina.
- 404: Mateo intenta leer/editar/eliminar deuda o abono de Laura; un paymentId correcto se solicita bajo otra deuda propia. Crear y limpiar la segunda deuda para este caso.
- 409: DELETE de deuda con abonos; la eliminación debe hacerse después de sus pagos.

Agregar `pm.test` para HTTP y contenido de todos los requests, incluidos DELETE sin cuerpo. Los errores de dominio usan ProblemDetail; no deben filtrar datos ajenos.

Exportar desde el workspace a `src/test/postman/finanzas-personales.postman_collection.json`. Ejecutar toda la colección desde login sobre `dev` recién iniciado y registrar número de requests y fallos reales. La integración local con JWT no sustituye el resultado del Collection Runner.
