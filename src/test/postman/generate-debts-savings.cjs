// Authorized by Juan José on 2026-11-09: generate folders 4/5 and validate with Newman.
// Run: node src/test/postman/generate-debts-savings.cjs
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const file = path.join(__dirname, 'finanzas-personales.postman_collection.json');
const collection = JSON.parse(fs.readFileSync(file, 'utf8'));
const folderNames = ['4 - Deudas', '5 - Planes de ahorro'];
const otherFolders = collection.item.filter(f => !folderNames.includes(f.name) && f.name !== '0 - Login');
const preserved = JSON.stringify(otherFolders);
const variables = new Map((collection.variable || []).map(v => [v.key, v]));
const value = (key, initial = '') => {
  if (!variables.has(key)) variables.set(key, {key, value: initial, type: 'string'});
  return `{{${key}}}`;
};
const numeric = key => '@@' + value(key);
const script = (listen, lines) => ({listen, script: {type: 'text/javascript', exec: lines}});
const check = (title, expression) => `pm.test(${JSON.stringify(title)}, () => { ${expression} });`;
const eq = (expression, expected) => check(expression, `pm.expect(${expression}).to.eql(${expected});`);
const set = (key, expression = 'b.id') => {
  value(key);
  return `pm.collectionVariables.set(${JSON.stringify(key)}, ${expression});`;
};
function request(name, method, route, code, body = null, tests = [], token = 'tokenUser') {
  const url = '{{baseUrl}}/rest' + route;
  const headers = [{key: 'Content-Type', value: 'application/json'}];
  if (token) headers.push({key: 'Authorization', value: `Bearer {{${token}}}`});
  const assertions = [check(`HTTP ${code}`, `pm.response.to.have.status(${code});`)];
  if (code === 204 || code === 401) assertions.push(eq('pm.response.text()', '""'));
  else {
    assertions.push('const b = pm.response.json();');
    assertions.push(check('Respuesta JSON', 'pm.expect(b).to.not.eql(null);'));
    if (code >= 400) assertions.push(eq('b.status', String(code)), check('Detalle del error', 'pm.expect(b.detail).to.be.a("string");'));
  }
  if (code === 201) assertions.push(check('Location del recurso', 'pm.expect(pm.response.headers.get("Location")).to.be.a("string").and.not.empty;'));
  const req = {method, header: headers, url: {raw: url, host: ['{{baseUrl}}'], path: ['rest', ...route.split('?')[0].split('/').filter(Boolean)]}};
  if (route.includes('?')) req.url.query = [...new URLSearchParams(route.split('?')[1])].map(([key,value]) => ({key,value}));
  if (body !== null) req.body = {mode: 'raw', raw: JSON.stringify(body, null, 2).replace(/"@@([^"\n]+)"/g, '$1'), options: {raw: {language: 'json'}}};
  return {name, event: [script('test', [...assertions, ...tests])], request: req};
}
function folder(name, happy, errors, pre) {
  return {name, event: [script('prerequest', pre)], item: [{name: 'Casos felices', item: happy}, {name: 'Casos de error', item: errors}]};
}
const dateSetup = prefix => [
  `if (!pm.collectionVariables.get('${prefix}RunTag')) pm.collectionVariables.set('${prefix}RunTag', pm.variables.replaceIn('{{$guid}}'));`,
  '  const now = new Date(Date.now() - 5 * 60 * 60 * 1000);',
  '  const today = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));',
  '  const iso = d => d.toISOString().slice(0,10);',
  `  const put = (key, date) => pm.collectionVariables.set('${prefix}' + key, iso(date));`,
  '  const offset = n => new Date(today.getTime() + n * 86400000);',
  "  put('Today',today); put('Yesterday',offset(-1)); put('Origin',offset(-5)); put('BeforeOrigin',offset(-6));",
  "  put('Tomorrow',offset(1)); put('Day30',offset(30)); put('Day31',offset(31));",
  '  const target = new Date(Date.UTC(today.getUTCFullYear(),today.getUTCMonth()+3,1));',
  "  put('Target',target);",
  '  const months = (target.getUTCFullYear()-today.getUTCFullYear())*12+target.getUTCMonth()-today.getUTCMonth()-(target.getUTCDate()<today.getUTCDate()?1:0);',
  `  pm.collectionVariables.set('${prefix}Months',Math.max(1,months));`
];
for (const prefix of ['debt','plan']) for (const suffix of ['RunTag','Today','Yesterday','Origin','BeforeOrigin','Tomorrow','Day30','Day31','Target','Months']) value(prefix+suffix);
value('debtMissingId','9007199254740991');
value('mateoEmail','mateo.rios@icesi.edu.co'); value('mateoPassword','password123'); value('tokenMateo');
const loginName = 'Login participante de planes (Mateo)';
const logins = collection.item.find(f => f.name === '0 - Login');
assert(logins, 'Missing shared login folder');
const originalLogins = JSON.stringify(logins.item.filter(r => r.name !== loginName));
logins.item = logins.item.filter(r => r.name !== loginName);
logins.item.splice(3,0,request(loginName,'POST','/public/auth/login',200,
  {email:'{{mateoEmail}}',password:'{{mateoPassword}}'},[check('Token presente','pm.expect(b.accessToken).to.be.a("string").and.not.empty;'),set('tokenMateo','b.accessToken')],null));

const dh = [], de = [];
const D = (name, method, route, code, body, tests, token) => dh.push(request(name,method,route,code,body,tests,token));
const E = (name, method, route, code, body, tests, token) => de.push(request(name,method,route,code,body,tests,token));
const debtBody = (overrides = {}) => ({counterparty:'Deuda {{debtRunTag}}',type:'D',totalAmount:100,originDate:'{{debtOrigin}}',dueDate:'{{debtToday}}',description:'Postman M5',...overrides});
const payment = (amount, date='{{debtToday}}') => ({amount,date});
const dp = '/debts/{{debtId}}';
const balance = (paid, pending, status) => [eq('b.paidAmount',String(paid)),eq('b.pendingAmount',String(pending)),eq('b.status',JSON.stringify(status))];
D('Preparar: resumen base','GET','/debts/summary',200,null,[set('debtOwedBefore','b.totalOwed'),set('debtReceivableBefore','b.totalReceivable')]);
D('Crear deuda por pagar','POST','/debts',201,debtBody(),[set('debtId'),eq('b.status','"P"')]);
D('Crear deuda por cobrar fuera de ventana','POST','/debts',201,debtBody({type:'A',totalAmount:90,dueDate:'{{debtDay31}}'}),[set('debtReceivableId')]);
D('Listar deudas propias','GET','/debts',200,null,[check('Incluye deuda creada','pm.expect(b.some(d=>d.id===Number(pm.collectionVariables.get("debtId")))).to.be.true;')]);
D('Consultar deuda','GET',dp,200,null,[eq('b.totalAmount','100'),check('Sin propietario sensible','pm.expect(b).to.not.have.property("accessAccount");')]);
D('Editar deuda y vencerla','PUT',dp,200,debtBody({totalAmount:120,dueDate:'{{debtYesterday}}'}),[eq('b.totalAmount','120')]);
D('Verificar: resumen distingue vencidas y totales netos','GET','/debts/summary',200,null,[eq('b.totalOwed','Number(pm.collectionVariables.get("debtOwedBefore"))+120'),eq('b.totalReceivable','Number(pm.collectionVariables.get("debtReceivableBefore"))+90'),check('Vencida propia','pm.expect(b.overdueDebts.some(d=>d.debtId===Number(pm.collectionVariables.get("debtId")))).to.be.true;'),check('Fuera de ventana','pm.expect(b.upcomingDebts.some(d=>d.debtId===Number(pm.collectionVariables.get("debtReceivableId")))).to.be.false;')]);
D('Abonar parcialmente','POST',dp+'/payments',201,payment(40),[set('debtPaymentId')]);
D('Consultar saldo parcial','GET',dp+'/balance',200,null,balance(40,80,'P'));
D('Abonar saldo exacto','POST',dp+'/payments',201,payment(80),[set('debtSecondPaymentId')]);
D('Verificar: cierre automático','GET',dp+'/balance',200,null,balance(120,0,'C'));
D('Corregir abono y reabrir','PUT',dp+'/payments/{{debtSecondPaymentId}}',200,payment(60),[eq('b.amount','60')]);
D('Verificar: deuda reabierta','GET',dp+'/balance',200,null,balance(100,20,'P'));
D('Listar abonos','GET',dp+'/payments',200,null,[eq('b.length','2')]);
D('Consultar abono individual','GET',dp+'/payments/{{debtPaymentId}}',200,null,[eq('b.debtId','Number(pm.collectionVariables.get("debtId"))')]);
D('Verificar: resumen descuenta varios abonos una vez','GET','/debts/summary',200,null,[eq('b.totalOwed','Number(pm.collectionVariables.get("debtOwedBefore"))+20')]);
D('Preparar: cerrar de nuevo antes de eliminar abono','PUT',dp+'/payments/{{debtSecondPaymentId}}',200,payment(80),[eq('b.amount','80')]);
D('Verificar: cerrada antes de eliminar','GET',dp+'/balance',200,null,balance(120,0,'C'));
D('Limpieza: quitar primer abono','DELETE',dp+'/payments/{{debtPaymentId}}',204);
D('Verificar: eliminar abono reabre deuda','GET',dp+'/balance',200,null,balance(80,40,'P'));
D('Limpieza: quitar segundo abono','DELETE',dp+'/payments/{{debtSecondPaymentId}}',204);
D('Limpieza: eliminar deuda por pagar','DELETE',dp,204);
D('Limpieza: eliminar deuda por cobrar','DELETE','/debts/{{debtReceivableId}}',204);
D('Verificar: resumen vuelve a la base','GET','/debts/summary',200,null,[eq('b.totalOwed','Number(pm.collectionVariables.get("debtOwedBefore"))'),eq('b.totalReceivable','Number(pm.collectionVariables.get("debtReceivableBefore"))')]);
E('Preparar: deuda para errores','POST','/debts',201,debtBody(),[set('debtId')]);
E('Preparar: abono para errores','POST',dp+'/payments',201,payment(40),[set('debtPaymentId')]);
E('Sobrepago','POST',dp+'/payments',400,payment(61));
E('Reducir total por debajo de abonado','PUT',dp,400,debtBody({totalAmount:39}));
E('Monto cero','POST',dp+'/payments',400,payment(0));
E('Precisión inválida','POST',dp+'/payments',400,payment(0.001));
E('Abono futuro','POST',dp+'/payments',400,payment(1,'{{debtTomorrow}}'));
E('Abono anterior al origen','POST',dp+'/payments',400,payment(1,'{{debtBeforeOrigin}}'));
E('Contraparte vacía','POST','/debts',400,debtBody({counterparty:''}));
E('Vencimiento anterior a origen','POST','/debts',400,debtBody({dueDate:'{{debtBeforeOrigin}}'}));
E('Sin token','GET','/debts/summary',401,null,[],null);
E('Sin permiso de lectura','GET','/debts/summary',403,null,[],'tokenNoPermissions');
E('Sin permiso de escritura','POST','/debts',403,debtBody(),[],'tokenNoPermissions');
E('Deuda ajena','GET',dp,404,null,[],'tokenMateo');
E('Abono ajeno','GET',dp+'/payments/{{debtPaymentId}}',404,null,[],'tokenMateo');
E('Id inexistente','GET','/debts/{{debtMissingId}}',404);
E('Preparar: otra deuda propia','POST','/debts',201,debtBody(),[set('debtOtherId')]);
E('Abono bajo padre incorrecto','GET','/debts/{{debtOtherId}}/payments/{{debtPaymentId}}',404);
E('Eliminar con dependientes','DELETE',dp,409);
E('Limpieza: eliminar abono','DELETE',dp+'/payments/{{debtPaymentId}}',204);
E('Limpieza: eliminar deudas de errores','DELETE',dp,204);
E('Limpieza: eliminar segunda deuda','DELETE','/debts/{{debtOtherId}}',204);

const ph=[],pe=[];
const P = (name, method, route, code, body, tests, token) => ph.push(request(name,method,route,code,body,tests,token));
const F = (name, method, route, code, body, tests, token) => pe.push(request(name,method,route,code,body,tests,token));
const sp='/savings-plans/{{planId}}', ep='/savings-plans/{{planErrorId}}';
const planBody = (overrides={}) => ({name:'Plan {{planRunTag}}',description:'Postman M6',targetAmount:100,targetDate:'{{planTarget}}',shared:'S',...overrides});
const contribution = (amount, key='planAccountId', date='{{planToday}}') => ({financialAccountId:numeric(key),amount,date});
const invitation = {inviteeEmail:'{{mateoEmail}}',individualGoal:40};
const accountBody = name => ({accountTypeId:numeric('planAccountTypeId'),name:name+' {{planRunTag}}',initialBalance:1000});
const archiveBody = name => ({accountTypeId:numeric('planAccountTypeId'),name:name+' {{planRunTag}}',status:'R'});
const progress = (amount, remaining) => [eq('b.accumulatedAmount',String(amount)),eq('b.percentage',String(amount)),eq('b.remainingAmount',String(remaining)),eq('b.monthlyRequired',`Math.ceil(${remaining}/Number(pm.collectionVariables.get('planMonths'))*100)/100`),check('Nombre por participante','b.participants.forEach(p=>{pm.expect(p.participantName).to.be.a("string").and.not.empty;pm.expect(p).to.not.have.property("email");});')];
P('Preparar: tipo de cuenta disponible','GET','/account-types',200,null,[check('Catálogo no vacío','pm.expect(b).to.be.an("array").and.not.empty;'),set('planAccountTypeId','b[0].id')]);
P('Preparar: cuenta de Laura','POST','/accounts',201,accountBody('Plan Laura'),[set('planAccountId')]);
P('Preparar: cuenta de Mateo','POST','/accounts',201,accountBody('Plan Mateo'),[set('planMateoAccountId')],'tokenMateo');
P('Crear plan compartido','POST','/savings-plans',201,planBody(),[set('planId'),eq('b.status','"A"')]);
P('Listar planes visibles','GET','/savings-plans',200,null,[check('Plan propio visible','pm.expect(b.some(p=>p.id===Number(pm.collectionVariables.get("planId")))).to.be.true;')]);
P('Consultar plan','GET',sp,200,null,[eq('b.shared','"S"')]);
P('Consultar avance vacío','GET',sp+'/progress',200,null,progress(0,100));
P('Listar propietario aceptado automático','GET',sp+'/participants',200,null,[eq('b.length','1'),eq('b[0].status','"accepted"')]);
P('Aportar como propietario','POST',sp+'/contributions',201,contribution(50),[set('planContributionId')]);
P('Invitar Mateo','POST',sp+'/participants',201,invitation,[set('planParticipantId'),eq('b.status','"invited"')]);
P('Consultar invitaciones propias','GET','/savings-plans/invitations',200,null,[check('Invitación mínima','const invite=b.find(i=>i.planId===Number(pm.collectionVariables.get("planId")));pm.expect(invite).to.exist;pm.expect(invite).to.not.have.property("targetAmount");')],'tokenMateo');
P('Verificar: invitado no ve plan','GET',sp,404,null,[],'tokenMateo');
P('Rechazar invitación','PATCH',sp+'/participants/me/reject',200,null,[eq('b.status','"rejected"')],'tokenMateo');
P('Reinvitar tras rechazo en misma fila','POST',sp+'/participants',200,invitation,[eq('b.id','Number(pm.collectionVariables.get("planParticipantId"))')]);
P('Aceptar invitación','PATCH',sp+'/participants/me/accept',200,null,[eq('b.status','"accepted"')],'tokenMateo');
P('Aportar como participante','POST',sp+'/contributions',201,contribution(60,'planMateoAccountId'),[set('planMateoContributionId')],'tokenMateo');
P('Verificar: porcentaje real sobre meta','GET',sp+'/progress',200,null,progress(110,0));
P('Verificar: no cierra automáticamente','GET',sp,200,null,[eq('b.status','"A"')]);
P('Listar aportes compartidos sin cuentas ajenas','GET',sp+'/contributions',200,null,[eq('b.length','2'),check('Privacidad','b.forEach(c=>{pm.expect(c).to.not.have.property("financialAccountId");pm.expect(c).to.not.have.property("email");});')],'tokenMateo');
P('Consultar aporte individual','GET',sp+'/contributions/{{planMateoContributionId}}',200,null,[eq('b.amount','60')],'tokenMateo');
P('Corregir aporte propio','PUT',sp+'/contributions/{{planMateoContributionId}}',200,contribution(20,'planMateoAccountId'),[eq('b.amount','20')],'tokenMateo');
P('Actualizar meta individual','PUT',sp+'/participants/{{planParticipantId}}',200,{individualGoal:45},[eq('b.individualGoal','45')]);
P('Consultar miembro','GET',sp+'/participants/{{planParticipantId}}',200,null,[eq('b.individualGoal','45')]);
P('Verificar: saldo descuenta aporte activo','GET','/accounts/{{planMateoAccountId}}/balance',200,null,[eq('b.currentBalance','980'),eq('b.activeContributions','20')],'tokenMateo');
P('Retiro voluntario RF30','PATCH',sp+'/participants/me/withdraw',200,null,[eq('b.status','"withdrawn"')],'tokenMateo');
P('Repetir retiro voluntario','PATCH',sp+'/participants/me/withdraw',200,null,[eq('b.status','"withdrawn"')],'tokenMateo');
P('Verificar: retirado no ve plan completo','GET',sp,404,null,[],'tokenMateo');
P('Consultar historial propio tras salida','GET',sp+'/contributions?mine=true',200,null,[eq('b.length','1'),eq('b[0].status','"A"')],'tokenMateo');
P('Verificar: membresía retirada conserva acumulado','GET',sp+'/progress',200,null,progress(70,30));
P('Retirar aporte propio tras salida','PATCH',sp+'/contributions/{{planMateoContributionId}}/withdraw',200,null,[eq('b.status','"R"')],'tokenMateo');
P('Repetir retiro de aporte','PATCH',sp+'/contributions/{{planMateoContributionId}}/withdraw',200,null,[eq('b.status','"R"')],'tokenMateo');
P('Verificar: cuenta recupera aporte retirado','GET','/accounts/{{planMateoAccountId}}/balance',200,null,[eq('b.currentBalance','1000'),eq('b.activeContributions','0')],'tokenMateo');
P('Reinvitar sin duplicar membresía','POST',sp+'/participants',200,invitation,[eq('b.id','Number(pm.collectionVariables.get("planParticipantId"))'),check('Sin Location de creación','pm.expect(pm.response.headers.has("Location")).to.be.false;')]);
P('Aceptar reinvitación','PATCH',sp+'/participants/me/accept',200,null,[eq('b.status','"accepted"')],'tokenMateo');
P('Verificar: editar aporte retirado es rechazado (plan A y accepted)','PUT',sp+'/contributions/{{planMateoContributionId}}',400,contribution(10,'planMateoAccountId'),[],'tokenMateo');
P('Aportar nuevamente','POST',sp+'/contributions',201,contribution(60,'planMateoAccountId'),[set('planMateoContributionId')],'tokenMateo');
P('Cerrar manualmente al alcanzar meta','PATCH',sp+'/close',200,null,[eq('b.status','"C"')]);
P('Retirar aporte aun cerrado','DELETE',sp+'/contributions/{{planMateoContributionId}}',204,null,[],'tokenMateo');
P('Archivar plan sin borrar historial','PATCH',sp+'/archive',200,null,[eq('b.status','"R"')]);
P('Retirar aporte aun archivado','PATCH',sp+'/contributions/{{planContributionId}}/withdraw',200,null,[eq('b.status','"R"')]);
P('Verificar: saldo propietario recuperado','GET','/accounts/{{planAccountId}}/balance',200,null,[eq('b.currentBalance','1000')]);
P('Crear plan individual vacío','POST','/savings-plans',201,planBody({shared:'N'}),[set('planEmptyId')]);
P('Editar plan vacío','PUT','/savings-plans/{{planEmptyId}}',200,planBody({name:'Editado {{planRunTag}}',shared:'N',targetAmount:150}),[eq('b.targetAmount','150')]);
P('Limpieza: eliminar plan vacío','DELETE','/savings-plans/{{planEmptyId}}',204);
F('Preparar: plan activo de errores','POST','/savings-plans',201,planBody(),[set('planErrorId')]);
F('Preparar: invitación pendiente','POST',ep+'/participants',201,invitation,[set('planErrorParticipantId')]);
F('Invitación duplicada','POST',ep+'/participants',409,invitation);
F('Sin token','GET',ep,401,null,[],null);
F('Sin permiso','GET',ep,403,null,[],'tokenNoPermissions');
F('Plan ajeno aun ADMIN','GET',ep,404,null,[],'tokenAdmin');
F('Invitado no puede retirarse como aceptado','PATCH',ep+'/participants/me/withdraw',400,null,[],'tokenMateo');
F('Propietario no puede retirarse','PATCH',ep+'/participants/me/withdraw',400);
F('Cuenta financiera ajena','POST',ep+'/contributions',404,contribution(10,'planMateoAccountId'));
F('Monto cero','POST',ep+'/contributions',400,contribution(0));
F('Aporte futuro','POST',ep+'/contributions',400,contribution(10,'planAccountId','{{planTomorrow}}'));
F('Meta pasada','POST','/savings-plans',400,planBody({targetDate:'{{planYesterday}}'}));
F('Cerrar antes de alcanzar meta','PATCH',ep+'/close',400);
F('Meta individual negativa','PUT',ep+'/participants/{{planErrorParticipantId}}',400,{individualGoal:-1});
F('Aporte bajo otro padre','GET',ep+'/contributions/{{planContributionId}}',404);
F('Aportar en archivado','POST',sp+'/contributions',400,contribution(10));
F('Eliminar historial','DELETE',sp,409);
F('Preparar: plan individual','POST','/savings-plans',201,planBody({shared:'N'}),[set('planEmptyId')]);
F('Invitar a plan individual','POST','/savings-plans/{{planEmptyId}}/participants',400,invitation);
F('Limpieza: borrar plan individual vacío','DELETE','/savings-plans/{{planEmptyId}}',204);
F('Preparar: aceptar invitación de errores','PATCH',ep+'/participants/me/accept',200,null,[eq('b.status','"accepted"')],'tokenMateo');
F('Miembro no cierra plan ajeno','PATCH',ep+'/close',403,null,[],'tokenMateo');
F('Miembro no edita plan ajeno','PUT',ep,403,planBody(),[],'tokenMateo');
F('Preparar: aporte de propietario','POST',ep+'/contributions',201,contribution(10),[set('planErrorContributionId')]);
F('Editar aporte ajeno','PUT',ep+'/contributions/{{planErrorContributionId}}',404,contribution(5,'planMateoAccountId'),[],'tokenMateo');
F('Retirar aporte ajeno','PATCH',ep+'/contributions/{{planErrorContributionId}}/withdraw',404,null,[],'tokenMateo');
F('Verificar: borrado con dependientes','DELETE',ep,409);
F('Limpieza: retirar participante por propietario','PATCH',ep+'/participants/{{planErrorParticipantId}}/withdraw',200,null,[eq('b.status','"withdrawn"')]);
F('Limpieza: quitar rol de participante por propietario','DELETE',ep+'/participants/{{planErrorParticipantId}}',204);
F('Retirado no aporta','POST',ep+'/contributions',404,contribution(5,'planMateoAccountId'),[],'tokenMateo');
F('Limpieza: retiro lógico de aporte de errores','DELETE',ep+'/contributions/{{planErrorContributionId}}',204);
F('Limpieza: archivar plan de errores','PATCH',ep+'/archive',200,null,[eq('b.status','"R"')]);
F('Limpieza: archivar cuenta con historial de Laura','PUT','/accounts/{{planAccountId}}',200,archiveBody('Plan Laura'),[eq('b.status','"R"')]);
F('Limpieza: archivar cuenta con historial de Mateo','PUT','/accounts/{{planMateoAccountId}}',200,archiveBody('Plan Mateo'),[eq('b.status','"R"')],'tokenMateo');

collection.item = collection.item.filter(f => !folderNames.includes(f.name));
const insertion = collection.item.findIndex(f => f.name.startsWith('6 - '));
assert(insertion >= 0, 'Missing report folder');
collection.item.splice(insertion,0,folder(folderNames[0],dh,de,dateSetup('debt')),folder(folderNames[1],ph,pe,dateSetup('plan')));
collection.variable = [...variables.values()];
assert.equal(JSON.stringify(collection.item.filter(f => !folderNames.includes(f.name) && f.name !== '0 - Login')),preserved,'Other folders changed');
assert.equal(JSON.stringify(logins.item.filter(r => r.name !== loginName)),originalLogins,'Existing logins changed');
fs.writeFileSync(file,JSON.stringify(collection,null,2)+'\n','utf8');
console.log(JSON.stringify({debtRequests:dh.length+de.length,savingsRequests:ph.length+pe.length,otherFoldersUnchanged:true,existingLoginsUnchanged:true}));
