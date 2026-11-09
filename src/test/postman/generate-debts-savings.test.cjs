const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const collection = JSON.parse(fs.readFileSync(path.join(__dirname,'finanzas-personales.postman_collection.json'),'utf8'));
const generator = fs.readFileSync(path.join(__dirname,'generate-debts-savings.cjs'),'utf8');

function generate(input) {
  let output;
  const fakeFs = {readFileSync:()=>JSON.stringify(input),writeFileSync:(_,text)=>{output=text;}};
  vm.runInNewContext(generator, {require:name=>name==='node:fs'?fakeFs:require(name),
    __dirname, console:{log(){}}, URLSearchParams});
  return JSON.parse(output);
}

for (const prefix of ['debt','plan']) {
  test(`Fechas ${prefix}: recalcular con variables persistidas al cambiar de día`, () => {
    const variables = new Map();
    const folder = collection.item.find(f=>f.name.startsWith(prefix==='debt'?'4 -':'5 -'));
    const code = folder.event.find(e=>e.listen==='prerequest').script.exec.join('\n');
    const run = instant => {
      class FixedDate extends Date { static now() { return Date.parse(instant); } }
      vm.runInNewContext(code,{Date:FixedDate,pm:{
        collectionVariables:{get:key=>variables.get(key),set:(key,value)=>variables.set(key,value)},
        variables:{replaceIn:()=> 'stable-tag'}
      }});
    };
    run('2026-11-09T18:00:00Z');
    assert.equal(variables.get(prefix+'Today'),'2026-11-09');
    run('2026-11-10T18:00:00Z');
    assert.equal(variables.get(prefix+'Today'),'2026-11-10');
    assert.equal(variables.get(prefix+'Tomorrow'),'2026-11-11');
    assert.equal(variables.get(prefix+'RunTag'),'stable-tag');
  });
}

test('Aporte retirado: probar PUT con membresía accepted y plan activo, antes de nuevo aporte/cierre', () => {
  const requests = collection.item.find(f=>f.name.startsWith('5 -')).item.flatMap(f=>f.item);
  const index = text=>requests.findIndex(r=>r.name.toLowerCase().includes(text.toLowerCase()));
  const edit = index('editar aporte retirado');
  assert.ok(edit > index('Aceptar reinvitación'));
  assert.ok(edit < index('Aportar nuevamente'));
  assert.ok(edit < index('Cerrar manualmente'));
});

test('Regeneración idempotente desde colección inicial y preservación de carpetas/logins/variables ajenos', () => {
  const input = JSON.parse(JSON.stringify(collection));
  input.item = input.item.filter(f=>!/^([45]) - /.test(f.name));
  const login = input.item.find(f=>f.name==='0 - Login');
  login.item = login.item.filter(r=>r.name!=='Login participante de planes (Mateo)');
  const output = generate(input);
  assert.deepEqual(generate(output),output);
  for (const folder of input.item) {
    const actual = output.item.find(f=>f.name===folder.name);
    if (folder.name==='0 - Login') {
      assert.deepEqual(actual.item.filter(r=>r.name!=='Login participante de planes (Mateo)'),folder.item);
    } else assert.deepEqual(actual,folder);
  }
  for (const variable of input.variable) assert.deepEqual(output.variable.find(v=>v.key===variable.key),variable);
});
