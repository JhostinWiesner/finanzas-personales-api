// Aplica a la colección los cambios del feature personal-edition. Es idempotente: ejecutarlo dos veces
// deja el mismo JSON. Uso: node src/test/postman/apply-personal-edition.cjs
const fs = require('fs');
const path = require('path');

const FILE = path.join(__dirname, 'finanzas-personales.postman_collection.json');
const collection = JSON.parse(fs.readFileSync(FILE, 'utf8'));

// ---------- utilidades ----------

const folder = (prefix) => collection.item.find((item) => item.name.startsWith(`${prefix} - `));
const section = (parent, name) => parent.item.find((item) => item.name === name);

function numbered(parent, number) {
  for (const sub of parent.item) {
    const found = sub.item.find((request) => request.name.startsWith(`${number} - `));
    if (found) return found;
  }
  throw new Error(`No existe el request ${number} en ${parent.name}`);
}

function remove(parent, predicate) {
  for (const sub of parent.item) sub.item = sub.item.filter((request) => !predicate(request.name));
}

function script(item, listen, lines) {
  item.event = (item.event || []).filter((event) => event.listen !== listen);
  item.event.push({ listen, script: { type: 'text/javascript', exec: lines } });
  item.event.sort((a, b) => a.listen.localeCompare(b.listen));
}

const tests = (item, lines) => script(item, 'test', lines);
const prerequest = (item, lines) => script(item, 'prerequest', lines);
const status = (code) => `pm.test('HTTP ${code}', () => pm.response.to.have.status(${code}));`;

function url(resource) {
  const [pathname, query] = resource.split('?');
  const result = {
    raw: `{{baseUrl}}${resource}`,
    host: ['{{baseUrl}}'],
    path: pathname.split('/').filter(Boolean),
  };
  if (query) {
    result.query = query.split('&').map((pair) => {
      const [key, value] = pair.split('=');
      return { key, value };
    });
  }
  return result;
}

function body(item, raw) {
  item.request.body = { mode: 'raw', raw, options: { raw: { language: 'json' } } };
}

const json = (value) => JSON.stringify(value, null, 2);

function request(name, method, resource, token, raw, lines) {
  const header = [];
  if (raw !== null) header.push({ key: 'Content-Type', value: 'application/json' });
  if (token) header.push({ key: 'Authorization', value: `Bearer {{${token}}}` });
  const item = { name, request: { method, header, url: url(resource) } };
  if (raw !== null) body(item, raw);
  tests(item, lines);
  return item;
}

/** Inserta el request después de otro, o lo reemplaza si ya existe. */
function upsertAfter(list, anchorName, item) {
  const existing = list.findIndex((request_) => request_.name === item.name);
  if (existing >= 0) {
    list[existing] = item;
    return;
  }
  const anchor = list.findIndex((request_) => request_.name === anchorName || request_.name.startsWith(`${anchorName} - `));
  if (anchor < 0) throw new Error(`No existe el ancla ${anchorName}`);
  list.splice(anchor + 1, 0, item);
}

// ---------- variables ----------

const values = {
  adminEmail: 'admin@example.com',
  userEmail: 'laura.perez@example.com',
  inactiveEmail: 'camilo.inactivo@example.com',
  noPermissionsEmail: 'sin.permisos@example.com',
  mateoEmail: 'mateo.rios@example.com',
};
const obsolete = (key) => key.startsWith('cat') && key !== 'categoryId' && key !== 'categoryIdOtroUsuario'
  || ['seedProgramId', 'seedProgramName', 'profProgramId'].includes(key);
collection.variable = collection.variable.filter((variable) => !obsolete(variable.key));
for (const variable of collection.variable) {
  if (values[variable.key]) variable.value = values[variable.key];
}
for (const key of ['bgtPrevMonth', 'bgtPrevYear', 'bgtCurMonth', 'bgtCurYear', 'bgtNextMonth', 'bgtNextYear',
  'bgtLaterMonth', 'bgtLaterYear', 'planUsdEmail']) {
  if (!collection.variable.some((variable) => variable.key === key)) collection.variable.push({ key, value: '' });
}

// ---------- 0 - Login ----------

const login = folder('0');
const userLogin = login.item.find((item) => item.name === 'Login usuario');
const userLoginTests = userLogin.event.find((event) => event.listen === 'test').script.exec
  .filter((line) => !line.includes('currency'));
tests(userLogin, [
  ...userLoginTests,
  "const currencyClaim = JSON.parse(atob(body.accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).currency;",
  "pm.test('el token trae la moneda base en el claim currency', () => pm.expect(currencyClaim).to.eql('COP'));",
]);
const unknownEmail = login.item.find((item) => item.name === 'Error - Correo inexistente');
body(unknownEmail, json({ email: 'nadie@example.com', password: 'password123' }));

// ---------- 3 - Presupuestos: periodos relativos a hoy ----------

const budgets = folder('3');
const first = numbered(budgets, 1);
first.name = '1 - Crear presupuesto de transporte (mes anterior)';
prerequest(first, [
  '// Periodos relativos a hoy en la zona de negocio (America/Bogota, UTC-5 sin horario de verano).',
  'const today = new Date(Date.now() - 5 * 60 * 60 * 1000);',
  'const period = (offset) => new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth() + offset, 1));',
  "for (const [name, offset] of [['Prev', -1], ['Cur', 0], ['Next', 1], ['Later', 2]]) {",
  "  pm.collectionVariables.set(`bgt${name}Month`, period(offset).getUTCMonth() + 1);",
  "  pm.collectionVariables.set(`bgt${name}Year`, period(offset).getUTCFullYear());",
  '}',
]);
const budgetBody = (category, periodName, cap) =>
  `{\n  "categoryId": {{${category}}},\n  "month": {{bgt${periodName}Month}},\n  "year": {{bgt${periodName}Year}},\n  "capAmount": ${cap}\n}`;
const periodQuery = (name) => `month={{bgt${name}Month}}&year={{bgt${name}Year}}`;
const month = (name) => `Number(pm.collectionVariables.get('bgt${name}Month'))`;

body(first, budgetBody('seedTransportCategoryId', 'Prev', '5000.00'));

const list = numbered(budgets, 2);
list.name = '2 - Listar presupuestos del mes en curso';
list.request.url = url(`/rest/budgets?${periodQuery('Cur')}`);
tests(list, [status(200), 'const lista = pm.response.json();',
  "pm.test('3 presupuestos propios', () => pm.expect(lista.length).to.eql(3));",
  `pm.test('todos del mes en curso', () => lista.forEach(b => pm.expect(b.month).to.eql(${month('Cur')})));`]);

tests(numbered(budgets, 4), [status(200), 'const b = pm.response.json();',
  "pm.test('tope 8000', () => pm.expect(b.capAmount).to.eql(8000));",
  `pm.test('el mes no cambia', () => pm.expect(b.month).to.eql(${month('Prev')}));`]);

// El mes anterior de la semilla gasta 88.000 en transporte.
tests(numbered(budgets, 5), [status(200), 'const e = pm.response.json();',
  "pm.test('consumido 88000', () => pm.expect(e.consumedAmount).to.eql(88000));",
  "pm.test('disponible -80000', () => pm.expect(e.availableAmount).to.eql(-80000));",
  "pm.test('porcentaje 1100', () => pm.expect(e.percentage).to.eql(1100));",
  "pm.test('alerta EXCEEDED', () => pm.expect(e.alertLevel).to.eql('EXCEEDED'));",
  "pm.test('exceso 80000', () => pm.expect(e.exceededAmount).to.eql(80000));"]);

const execution = numbered(budgets, 6);
execution.name = '6 - Ejecución del mes en curso';
execution.request.url = url(`/rest/budgets/execution?${periodQuery('Cur')}`);
tests(execution, [status(200), 'const lista = pm.response.json();',
  "pm.test('3 entradas', () => pm.expect(lista.length).to.eql(3));",
  "const gym = lista.find(e => e.categoryName === 'Gimnasio y Deporte');",
  "pm.test('Gimnasio consumido 99000', () => pm.expect(gym.consumedAmount).to.eql(99000));",
  "pm.test('Gimnasio superado en 19000', () => { pm.expect(gym.alertLevel).to.eql('EXCEEDED'); pm.expect(gym.exceededAmount).to.eql(19000); });",
  "pm.test('hay un presupuesto en OK y otro en NEAR', () => pm.expect(lista.map(e => e.alertLevel)).to.include.members(['OK', 'NEAR']));"]);

const suggestions = numbered(budgets, 7);
suggestions.name = '7 - Sugerencia para el mes siguiente';
suggestions.request.url = url(`/rest/budgets/suggestions?${periodQuery('Next')}`);
tests(suggestions, [status(200),
  "pm.test('3 propuestas del mes en curso', () => pm.expect(pm.response.json().length).to.eql(3));"]);

const confirm = numbered(budgets, 8);
confirm.name = '8 - Confirmar sugerencia del mes siguiente con topes editados';
const confirmBody = (periodName, items) =>
  `{\n  "month": {{bgt${periodName}Month}},\n  "year": {{bgt${periodName}Year}},\n  "items": [${items}]\n}`;
body(confirm, confirmBody('Next',
  '{"categoryId": {{seedGlobalCategoryId}}, "capAmount": 420000.00}, {"categoryId": {{seedGymCategoryId}}, "capAmount": 130000.00}'));
tests(confirm, [status(201), 'const lista = pm.response.json();',
  `pm.test('2 presupuestos del mes siguiente', () => { pm.expect(lista.length).to.eql(2); lista.forEach(b => pm.expect(b.month).to.eql(${month('Next')})); });`,
  "pm.collectionVariables.set('budgetNovId1', lista[0].id);",
  "pm.collectionVariables.set('budgetNovId2', lista[1].id);"]);

const again = numbered(budgets, 9);
again.name = '9 - Sugerencia de un mes ya presupuestado';
again.request.url = url(`/rest/budgets/suggestions?${periodQuery('Next')}`);

body(numbered(budgets, 10), budgetBody('seedIncomeCategoryId', 'Cur', '1000.00'));
body(numbered(budgets, 11), '{\n  "categoryId": {{seedGlobalCategoryId}},\n  "month": 13,\n  "year": {{bgtCurYear}},\n  "capAmount": 0\n}');
body(numbered(budgets, 12), budgetBody('seedGlobalCategoryId', 'Cur', '100.00'));
body(numbered(budgets, 13), budgetBody('categoryIdOtroUsuario', 'Cur', '100.00'));
body(numbered(budgets, 17), confirmBody('Next', '{"categoryId": {{seedGlobalCategoryId}}, "capAmount": 100.00}'));
body(numbered(budgets, 18), confirmBody('Next', ''));
body(numbered(budgets, 21), budgetBody('seedGlobalCategoryId', 'Later', '100.00'));
numbered(budgets, 22).name = '22 - Limpieza: eliminar el primer presupuesto del mes siguiente';
numbered(budgets, 23).name = '23 - Limpieza: eliminar el segundo presupuesto del mes siguiente';
numbered(budgets, 24).name = '24 - Limpieza: eliminar el presupuesto del mes anterior';

// ---------- 5 - Planes de ahorro: moneda distinta ----------

const planErrors = section(folder('5'), 'Casos de error').item;
const usdAccount = request('Preparar: registrar una persona con otra moneda', 'POST', '/rest/public/auth/register', null,
  '{\n  "email": "{{planUsdEmail}}",\n  "fullName": "Persona en dólares",\n  "password": "Clave12345",\n  "confirmPassword": "Clave12345",\n  "currencyCode": "USD"\n}',
  [status(201), "pm.test('moneda USD', () => pm.expect(pm.response.json().currencyCode).to.eql('USD'));"]);
prerequest(usdAccount, ["pm.collectionVariables.set('planUsdEmail', `plan.usd.${Date.now()}@example.com`);"]);
upsertAfter(planErrors, 'Invitación duplicada', usdAccount);
upsertAfter(planErrors, usdAccount.name, request('Invitar a una persona con otra moneda', 'POST',
  '/rest/savings-plans/{{planErrorId}}/participants', 'tokenUser', '{\n  "inviteeEmail": "{{planUsdEmail}}"\n}',
  [status(409), "pm.test('explica la moneda distinta', () => pm.expect(pm.response.json().detail).to.include('misma moneda base'));"]));

// ---------- 6 - Reportes: meses relativos a hoy ----------

const reports = folder('6');
const REPORT_MARK = '// Meses anteriores en la zona de negocio.';
const reportPre = reports.event.find((event) => event.listen === 'prerequest').script.exec;
const markAt = reportPre.indexOf(REPORT_MARK);
prerequest(reports, [
  ...(markAt < 0 ? reportPre : reportPre.slice(0, markAt)),
  REPORT_MARK,
  'const businessToday = new Date(Date.now() - 5 * 60 * 60 * 1000);',
  "for (const back of [1, 2]) {",
  '  const past = new Date(Date.UTC(businessToday.getUTCFullYear(), businessToday.getUTCMonth() - back, 1));',
  '  pm.collectionVariables.set(`repMes${back}`, past.getUTCMonth() + 1);',
  '  pm.collectionVariables.set(`repAnio${back}`, past.getUTCFullYear());',
  '}',
]);
for (const key of ['repMes1', 'repAnio1', 'repMes2', 'repAnio2']) {
  if (!collection.variable.some((variable) => variable.key === key)) collection.variable.push({ key, value: '' });
}

const repQuery = (back) => `month={{repMes${back}}}&year={{repAnio${back}}}`;
const repMonth = (back) => `Number(pm.collectionVariables.get('repMes${back}'))`;
const findMonth = (back) => `const pasado = b.months.find(m => m.month === ${repMonth(back)});`;

function report(number, name, resource, lines) {
  const item = numbered(reports, number);
  item.name = `${number} - ${name}`;
  item.request.url = url(resource);
  tests(item, [status(200), 'const b = pm.response.json();', ...lines]);
}

report(1, 'Distribución de gastos del mes anterior', `/rest/reports/expenses-by-category?${repQuery(1)}`, [
  `pm.test('mes consultado', () => pm.expect(b.month).to.eql(${repMonth(1)}));`,
  "pm.test('total 1454000', () => pm.expect(b.totalExpense).to.eql(1454000));",
  "pm.test('5 categorías', () => pm.expect(b.categories).to.have.lengthOf(5));",
  "pm.test('primero Vivienda con 900000 y 61.9', () => { pm.expect(b.categories[0].categoryName).to.eql('Vivienda'); pm.expect(b.categories[0].amount).to.eql(900000); pm.expect(b.categories[0].percentage).to.eql(61.9); });",
  "pm.test('luego Alimentación con 285000 y 19.6', () => { pm.expect(b.categories[1].categoryName).to.eql('Alimentación'); pm.expect(b.categories[1].amount).to.eql(285000); pm.expect(b.categories[1].percentage).to.eql(19.6); });",
]);
report(2, 'Distribución de hace dos meses (cuenta archivada)', `/rest/reports/expenses-by-category?${repQuery(2)}`, [
  "pm.test('total 1479000', () => pm.expect(b.totalExpense).to.eql(1479000));",
  "pm.test('Transporte suma 106000: la cuenta archivada cuenta', () => pm.expect(b.categories.find(c => c.categoryName === 'Transporte').amount).to.eql(106000));",
]);
report(3, 'Ingresos vs. gastos del año del mes anterior', '/rest/reports/income-vs-expenses?year={{repAnio1}}', [
  "pm.test('12 meses', () => pm.expect(b.months).to.have.lengthOf(12));",
  findMonth(1),
  "pm.test('mes anterior: ingresos 3200000, gastos 1454000 y balance 1746000', () => { pm.expect(pasado.totalIncome).to.eql(3200000); pm.expect(pasado.totalExpense).to.eql(1454000); pm.expect(pasado.balance).to.eql(1746000); });",
  "pm.test('balance = ingresos - gastos en todos los meses', () => b.months.forEach(m => pm.expect(m.balance).to.be.closeTo(m.totalIncome - m.totalExpense, 0.001)));",
]);
report(4, 'Evolución del ahorro del año del mes anterior', '/rest/reports/savings-evolution?year={{repAnio1}}', [
  "pm.test('12 meses', () => pm.expect(b.months).to.have.lengthOf(12));",
  findMonth(1),
  "pm.test('mes anterior: aportado 250000 y acumulado 2000000', () => { pm.expect(pasado.contributed).to.eql(250000); pm.expect(pasado.accumulated).to.eql(2000000); });",
  "pm.test('el acumulado suma lo aportado mes a mes', () => b.months.slice(1).forEach((m, i) => pm.expect(m.accumulated).to.be.closeTo(b.months[i].accumulated + m.contributed, 0.001)));",
]);
report(16, 'Distribución del mes anterior con otro usuario', `/rest/reports/expenses-by-category?${repQuery(1)}`, [
  "pm.test('solo los gastos de Mateo', () => { pm.expect(b.totalExpense).to.eql(228900); pm.expect(b.categories.map(c => c.categoryName)).to.have.members(['Alimentación', 'Suscripciones Streaming']); });",
]);
report(17, 'Comparación con otro usuario', '/rest/reports/income-vs-expenses?year={{repAnio1}}', [
  findMonth(1),
  "pm.test('el mes anterior trae solo los montos de Mateo', () => { pm.expect(pasado.totalIncome).to.eql(2500000); pm.expect(pasado.totalExpense).to.eql(228900); });",
]);

// ---------- 7 - Perfil ----------

const profile = folder('7');
remove(profile, (name) => /^(16[a-m]|31[a-z]+|2|11|12) - /.test(name));

const currencies = numbered(profile, 1);
currencies.name = '1 - Lista pública de monedas (sin token)';
const currencyTests = currencies.event.find((event) => event.listen === 'test').script.exec
  .filter((line) => !line.includes('DEM'));
tests(currencies, [...currencyTests,
  "pm.test('no ofrece monedas retiradas (DEM)', () => pm.expect(b.map(c => c.code)).to.not.include('DEM'));"]);
const profilePre = currencies.event.find((event) => event.listen === 'prerequest').script.exec;
prerequest(currencies, profilePre.map((line) => line.replace('@u.icesi.edu.co', '@example.com')));

const register = numbered(profile, 3);
const registerBody = (email, password, confirmPassword, currency) => {
  const value = { email, fullName: 'Persona de Error', password, confirmPassword };
  if (currency !== undefined) value.currencyCode = currency;
  return json(value);
};
body(register, json({
  email: '{{profEmail}}', fullName: 'Persona de Perfil', password: '{{profPassword}}',
  confirmPassword: '{{profPassword}}', currencyCode: '{{profCurrencyCode}}',
}));
tests(register, [status(201), 'const b = pm.response.json();',
  "pm.test('el perfil creado trae el correo enviado', () => pm.expect(b.email).to.eql(pm.collectionVariables.get('profEmail')));",
  "pm.test('rol USER únicamente', () => pm.expect(b.roles).to.eql(['USER']));",
  "pm.test('moneda enviada', () => pm.expect(b.currencyCode).to.eql(pm.collectionVariables.get('profCurrencyCode')));",
  "pm.test('el registro no devuelve token', () => pm.expect(b.accessToken).to.be.undefined);",
  "pm.test('no se expone contraseña ni hash', () => { const t = pm.response.text().toLowerCase(); pm.expect(t).to.not.include('password'); pm.expect(t).to.not.include('$2a$'); });",
  "pm.collectionVariables.set('profAccountId', b.id);"]);

const noSecrets = "pm.test('no se expone contraseña ni hash', () => { const t = pm.response.text().toLowerCase(); pm.expect(t).to.not.include('password'); pm.expect(t).to.not.include('$2a$'); });";
tests(numbered(profile, 5), [status(200), 'const b = pm.response.json();',
  "pm.test('es la cuenta del token', () => { pm.expect(b.id).to.eql(Number(pm.collectionVariables.get('profAccountId'))); pm.expect(b.email).to.eql(pm.collectionVariables.get('profEmail')); });",
  "pm.test('trae nombre, fecha, roles y moneda, sin programa', () => { pm.expect(b.fullName).to.eql('Persona de Perfil'); pm.expect(b.registrationDate).to.match(/^\\d{4}-\\d{2}-\\d{2}$/); pm.expect(b.roles).to.eql(['USER']); pm.expect(b.currencyCode).to.eql(pm.collectionVariables.get('profCurrencyCode')); pm.expect(b).to.not.have.property('academicProgramName'); });",
  noSecrets]);
tests(numbered(profile, 6), [status(200), 'const b = pm.response.json();',
  "pm.test('es el usuario del token', () => { pm.expect(b.email).to.eql(pm.collectionVariables.get('userEmail')); pm.expect(b.roles).to.include('USER'); });",
  "pm.test('tiene moneda con nombre y símbolo', () => { pm.expect(b.currencyCode).to.eql('COP'); pm.expect(b.currencyName).to.be.a('string'); pm.expect(b.currencySymbol).to.be.a('string'); });",
  noSecrets]);
tests(numbered(profile, 7), [status(200), 'const b = pm.response.json();',
  "pm.test('es el admin del token con rol ADMIN', () => { pm.expect(b.email).to.eql(pm.collectionVariables.get('adminEmail')); pm.expect(b.roles).to.include('ADMIN'); });",
  "pm.test('sin moneda', () => pm.expect(b.currencyCode).to.be.null);"]);
body(numbered(profile, 10), json({ fullName: 'Persona Actualizada', photo: null, email: 'otro.correo@example.com' }));

const badEmail = numbered(profile, 17);
badEmail.name = '17 - Registro con un correo mal formado';
body(badEmail, registerBody('perfil.sin.arroba', 'Clave12345', 'Clave12345', 'COP'));
tests(badEmail, [status(400),
  "pm.test('error en email', () => pm.expect(pm.response.json().errors.email).to.eql('El correo no tiene un formato válido.'));"]);
body(numbered(profile, 18), registerBody('{{profEmail}}', 'Clave12345', 'Clave12345', 'COP'));
body(numbered(profile, 19), registerBody('perfil.confirmacion@example.com', 'Clave12345', 'Otra12345', 'COP'));
body(numbered(profile, 20), registerBody('perfil.debil@example.com', 'abc', 'abc', 'COP'));
tests(numbered(profile, 21), [status(400), 'const e = pm.response.json().errors;',
  "pm.test('un mensaje por campo obligatorio', () => pm.expect(Object.keys(e)).to.have.members(['email', 'fullName', 'password', 'confirmPassword', 'currencyCode']));"]);

const invalidCurrency = (message) => [status(400),
  `pm.test('error en currencyCode', () => pm.expect(pm.response.json().errors.currencyCode).to.eql('${message}'));`];
const retired = numbered(profile, 22);
retired.name = '22 - Registro con una moneda retirada';
body(retired, registerBody('perfil.moneda@example.com', 'Clave12345', 'Clave12345', 'DEM'));
tests(retired, invalidCurrency('La moneda no es válida.'));
const profileErrors = section(profile, 'Casos de error').item;
upsertAfter(profileErrors, '22', request('22b - Registro sin moneda', 'POST', '/rest/public/auth/register', null,
  registerBody('perfil.sin.moneda@example.com', 'Clave12345', 'Clave12345'), invalidCurrency('La moneda es obligatoria.')));

const settings = numbered(profile, 27);
settings.name = '27 - Preferencias con una moneda no vigente';
body(settings, json({ currencyCode: 'DEM' }));
tests(settings, invalidCurrency('La moneda no es válida.'));
upsertAfter(profileErrors, '27', request('27b - Cambiar la moneda ya definida', 'PUT', '/rest/me/settings', 'tokenProfile',
  json({ currencyCode: 'COP' }),
  [status(409), "pm.test('la moneda no se puede cambiar', () => pm.expect(pm.response.json().detail).to.include('no se puede cambiar'));"]));

const adminSettings = numbered(profile, 28);
body(adminSettings, json({ currencyCode: 'COP' }));
tests(adminSettings, [status(400),
  "pm.test('mensaje sobre las funciones financieras', () => pm.expect(pm.response.json().detail).to.include('funciones financieras'));"]);

fs.writeFileSync(FILE, `${JSON.stringify(collection, null, 2)}\n`.replace(/\n/g, '\r\n'));
console.log('Colección actualizada.');
