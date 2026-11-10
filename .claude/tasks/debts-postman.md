# Preparación de Postman: deudas y abonos

## Adición RF22 — revisión del 2026-11-09

Nombrar esta carpeta `4 - Deudas`, con Casos felices/errores y variables prefijadas `debt*`. Agregar GET `{{baseUrl}}/rest/debts/summary` con bearer de Laura: totalOwed/totalReceivable descontando abonos y excluyendo cerradas; overdueDebts para fecha anterior a hoy Bogotá, upcomingDebts entre hoy y hoy+30 inclusive. Probar hoy+31 fuera de listas pero incluido en total pendiente; deudas ajenas nunca aparecen. Verificar cero/listas vacías con una cuenta propia sin deudas, 401 sin bearer y403 sin FINANCE_READ. Este request no requiere body ni cambia datos.

Estado: Implementado al 2026-11-09. Generación programática autorizada por el usuario mediante script Node.js y validación completa con Newman 6.2.3 (310 requests, 807 assertions, 0 fallos en la colección completa; carpeta `4 - Deudas` con 46 requests). T08 completada.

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

La instrucción inicial de exportar desde workspace fue sustituida para esta entrega por la excepción autorizada de generación con script y Newman. Ejecutar toda la colección desde login sobre `dev` recién iniciado y registrar los resultados reales. El generador es la fuente exacta de las 46 peticiones; la tabla anterior es una guía de diseño.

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
*Nota de transparencia:* La colección fue generada y validada vía script y Newman; no se afirma haber realizado exportación directa manual desde el workspace de Postman. Se preservaron las variables y logins anteriores; se añadió el login auxiliar de Mateo y variables propias de M5/M6. Las demás carpetas permanecen intactas.
