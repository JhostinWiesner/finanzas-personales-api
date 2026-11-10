# Carpeta `Transactions` de Postman: especificación

> Preparada antes de que exista `auth-jwt`. El plan §10 indica que la colección se exporta desde el workspace compartido y que **el JSON no se edita a mano**. Por eso esto es una especificación para crear la carpeta en Postman, no un archivo de colección.
>
> Cuando `auth-jwt` publique la colección, esta carpeta se crea dentro de ella con estos mismos requests y scripts.

## 0. Pendiente de `auth-jwt`

| Dato | Estado |
|---|---|
| Ruta del login | `POST /rest/public/auth/login` (según el PRD y el plan §2). Confirmar con Jhostin |
| Campos del cuerpo del login | Desconocido. Se asume `email` y `password`. Confirmar |
| Campo del token en la respuesta | Desconocido (`token`, `accessToken`...). Confirmar |
| Variables `tokenUser` y `tokenNoPermissions` | Las llena la carpeta `0 - Login` de `auth-jwt` |

Las peticiones 11, 18 y 24 dependen de `tokenNoPermissions`. Los demás requests dependen de `tokenUser`.

## 1. Convenciones

- **URL completa:** `{{baseUrl}}/rest/...`. Ejemplo: `{{baseUrl}} = http://localhost:8080/finanzas-personales`.
- **Autorización:** `Authorization: Bearer {{tokenUser}}`, salvo donde la tabla indica otra cosa.
- **Script común de cada request** (post-response):

```javascript
pm.test("HTTP " + EXPECTED, () => pm.response.to.have.status(EXPECTED));
```

`EXPECTED` es el código de la columna "Esperado". Los tests adicionales se agregan debajo de este.

### 1.1 Fechas dinámicas

Ninguna fecha de los cuerpos es fija. Un script **pre-request de la carpeta** las calcula al correr cada petición, así el resultado no depende del día de la ejecución:

```javascript
const ahora = new Date();
const iso = (anio, mes, dia) =>
    `${anio}-${String(mes + 1).padStart(2, "0")}-${String(dia).padStart(2, "0")}`;

const anio = ahora.getFullYear();
const mes = ahora.getMonth();

pm.collectionVariables.set("fechaHoy", iso(anio, mes, ahora.getDate()));
pm.collectionVariables.set("fechaOcurrencia", iso(anio, mes - 1, 1));
pm.collectionVariables.set("fechaDia10", iso(anio, mes - 1, 10));
pm.collectionVariables.set("fechaSiguienteOcurrencia", iso(anio, mes, 1));
```

Con esto:

| Variable | Valor | Por qué es válida |
|---|---|---|
| `fechaHoy` | Hoy | Límite superior de los filtros |
| `fechaOcurrencia` | Primer día del mes anterior | Siempre es pasada. Es la `nextDate` del recurrente y la `occurrence` de la confirmación |
| `fechaDia10` | Día 10 del mes anterior | Siempre es pasada (RN-16) y cae dentro del rango de los filtros |
| `fechaSiguienteOcurrencia` | Primer día del mes actual | Es `fechaOcurrencia` + un mes, y nunca es futura |

**Importante:** `fechaOcurrencia` debe ser igual a la `nextDate` del recurrente. Si no coinciden, la confirmación responde 409.

Las fechas **futuras a propósito** (2099-01-01 en las peticiones 14 y 20) son fijas. Sirven para probar el rechazo de fechas futuras y no dependen de la ejecución.

- **Categoría de prueba:** `2` (Transporte, gasto). No tiene presupuesto de la semilla.

## 2. Cuerpos reutilizables

**B1 — gasto con soporte** (peticiones 1 y 4, y base de los casos de error 12 a 16):

```json
{
  "financialAccountId": 2,
  "categoryId": 2,
  "amount": 45000.00,
  "date": "{{fechaDia10}}",
  "description": "Taxi al campus",
  "receiptImage": "taxi.jpg"
}
```

**B2 — recurrente mensual:**

```json
{
  "financialAccountId": 2,
  "categoryId": 2,
  "name": "Transporte mensual",
  "description": "Bus universitario",
  "amount": 99000.00,
  "frequency": "M",
  "cutoffDate": "{{fechaOcurrencia}}",
  "nextDate": "{{fechaOcurrencia}}"
}
```

**B3 — confirmación:**

```json
{
  "amount": 45000.00,
  "date": "{{fechaOcurrencia}}",
  "occurrence": "{{fechaOcurrencia}}",
  "description": "Bus noviembre"
}
```

**Variables de colección** (se inicializan vacías): `fechaHoy`, `fechaOcurrencia`, `fechaDia10`, `fechaSiguienteOcurrencia`, `transactionId`, `recurringId`, `recurringNextDate`, `confirmedTransactionId`, `tokenNoPermissions`, `archivedAccountId`.

## 3. Casos felices

| # | Método y ruta | Cuerpo | Variables que guarda | Esperado | Tests adicionales |
|---|---|---|---|---|---|
| 1 | `POST /rest/transactions` | B1 | `transactionId` = `id` de la respuesta | 201 | Cabecera `Location` presente; `receiptImage` = "taxi.jpg" |
| 2 | `GET /rest/transactions?accountId=2&from={{fechaOcurrencia}}&to={{fechaHoy}}` | — | — | 200 | Todos los elementos tienen `financialAccountId` = 2 y `date` entre `fechaOcurrencia` y `fechaHoy` |
| 3 | `GET /rest/transactions/{{transactionId}}` | — | — | 200 | `amount` = 45000 y `description` = "Taxi al campus" |
| 4 | `PUT /rest/transactions/{{transactionId}}` | B1 con `amount` 50000.00 | — | 200 | `amount` = 50000 |
| 5 | `POST /rest/recurring-transactions` | B2 | `recurringId` = `id`; `recurringNextDate` = `nextDate` | 201 | `status` = "A" |
| 6 | `GET /rest/recurring-transactions` | — | — | 200 | Ningún elemento tiene `financialAccountId` = 3 (cuenta de Mateo); incluye `recurringId` |
| 7 | `GET /rest/recurring-transactions/{{recurringId}}` | — | — | 200 | `id` = `recurringId` |
| 8 | `PUT /rest/recurring-transactions/{{recurringId}}` | B2 con `name` "Transporte mensual (actualizado)" y `status` "A" | — | 200 | `name` actualizado |
| 9 | `POST /rest/recurring-transactions/{{recurringId}}/confirm` | B3 | `confirmedTransactionId` = `id` | 201 | `categoryId` = 2; `recurringTransactionId` = `recurringId`; cabecera `Location` apunta a `/rest/transactions/` |
| 10 | `GET /rest/recurring-transactions/{{recurringId}}` | — | `recurringNextDate` = `nextDate` | 200 | `nextDate` = `fechaSiguienteOcurrencia` (avanzó un mes) |

**Nota:** la petición 9 usa `occurrence` = `fechaOcurrencia`, que coincide con la `nextDate` de la petición 5. Si la 8 cambiara `nextDate`, la 9 fallaría con 409.

## 4. Casos de error y limpieza

Las peticiones 11 a 26 son errores esperados. Las peticiones 27 a 30 son la limpieza: borran los recursos creados en los casos felices. Deben correr en el orden de la tabla, porque usan los ids que guardaron las peticiones anteriores.

| # | Método y ruta | Autorización | Cuerpo | Esperado | Tests adicionales |
|---|---|---|---|---|---|
| 11 | `POST /rest/public/auth/login` como `sin.permisos@icesi.edu.co` | — | `{"email": "sin.permisos@icesi.edu.co", "password": "password123"}` (campos por confirmar) | 200 | Guarda `tokenNoPermissions` con el campo del token (por confirmar) |
| 12 | `POST /rest/transactions` con ingreso | B1 con `categoryId` 3 (Nómina, ingreso) | — | 400 | El mensaje indica que el ingreso no admite soporte |
| 13 | `POST /rest/transactions` con monto 0 | B1 con `amount` 0 | — | 400 | `errors.amount` = "El monto debe ser mayor que cero." |
| 14 | `POST /rest/transactions` con fecha futura | B1 con `date` "2099-01-01" | — | 400 | Mensaje de fecha futura |
| 15 | `POST /rest/transactions` en cuenta archivada | B1 con `financialAccountId` = `{{archivedAccountId}}` | — | 400 | Mensaje de cuenta archivada |
| 16 | `POST /rest/transactions` en cuenta de Mateo | B1 con `financialAccountId` 3 | — | 404 | — |
| 17 | `GET /rest/transactions/{{transactionId}}` | **Sin cabecera `Authorization`** | — | 401 | — |
| 18 | `GET /rest/transactions` | `Bearer {{tokenNoPermissions}}` | — | 403 | `ProblemDetail` con `detail` |
| 19 | `POST /rest/recurring-transactions/{{recurringId}}/confirm` sin `occurrence` | `{"amount": 45000.00, "date": "{{fechaOcurrencia}}"}` | — | 400 | `errors.occurrence` = "La ocurrencia es obligatoria." |
| 20 | `POST /rest/recurring-transactions/{{recurringId}}/confirm` con fecha futura | B3 con `date` "2099-01-01" y `occurrence` = `fechaSiguienteOcurrencia` (tras la 9 la `nextDate` ya avanzó; con la ocurrencia anterior respondería 409) | — | 400 | — |
| 21 | Repetir la petición 9 (doble clic) | B3 (la ocurrencia ya no coincide) | — | 409 | — |
| 22 | `DELETE /rest/recurring-transactions/{{recurringId}}` con movimiento asociado | — | — | 409 | — |
| 23 | `GET /rest/recurring-transactions/2` (de Mateo) | — | — | 404 | — |
| 24 | `POST /rest/recurring-transactions` | `Bearer {{tokenNoPermissions}}`; B2 | — | 403 | — |
| 25 | `PUT /rest/recurring-transactions/{{recurringId}}` con estado "S" | B2 con `status` "S" | — | 200 | — |
| 26 | `POST /rest/recurring-transactions/{{recurringId}}/confirm` en estado "S" | B3 | — | 400 | Mensaje de solo activos |
| 27 | `DELETE /rest/transactions/{{confirmedTransactionId}}` | — | — | 204 | — |
| 28 | `GET /rest/recurring-transactions/{{recurringId}}` | — | — | 200 | `nextDate` = `fechaSiguienteOcurrencia` (no cambió tras la 25 ni al borrar el movimiento; CA-52) |
| 29 | `DELETE /rest/recurring-transactions/{{recurringId}}` | — | — | 204 | — |
| 30 | `DELETE /rest/transactions/{{transactionId}}` | — | — | 204 | — |

**Orden de la limpieza:** 27 borra el movimiento confirmado y deja libre el recurrente, así que 29 puede borrarlo. 30 borra el movimiento de la petición 1.

**Estado del recurrente en la 25:** queda en "S". La 29 lo borra en ese estado, y eso es válido porque no tiene movimientos.

## 5. Pendientes

**Dependen de `auth-jwt` (Jhostin):**
1. Ruta, cuerpo y campo del token del login (sección 0).

**Se verifican al ejecutar la carpeta:**
2. `archivedAccountId`: se espera el id `4`, siguiente a las tres cuentas de la semilla. Hay que confirmarlo con una consulta o con la respuesta de la petición que lo use.
3. Si `GET /rest/accounts/{id}/balance` existe (plan §10), agregar comprobaciones del saldo después de las peticiones 1, 5, 9 y 27.
4. Crear la carpeta en el workspace compartido y exportar la colección a `src/test/postman/`.
