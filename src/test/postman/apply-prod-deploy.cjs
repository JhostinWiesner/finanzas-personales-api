// Aplica a la colección los cambios del feature prod-deploy. Es idempotente: ejecutarlo dos veces
// deja el mismo JSON. Uso: node src/test/postman/apply-prod-deploy.cjs
const fs = require('fs');
const path = require('path');

const FILE = path.join(__dirname, 'finanzas-personales.postman_collection.json');
const collection = JSON.parse(fs.readFileSync(FILE, 'utf8'));

// Con los catálogos en las migraciones, las categorías propias de la semilla pasan a los ids 6 y 7.
const values = { seedGymCategoryId: '6', categoryIdOtroUsuario: '7' };
for (const [key, value] of Object.entries(values)) {
  const variable = collection.variable.find((candidate) => candidate.key === key);
  if (!variable) throw new Error(`No existe la variable ${key}`);
  variable.value = value;
}

const HEALTH = 'Verificar: salud';
const login = collection.item.find((item) => item.name.startsWith('0 - '));
login.item = login.item.filter((request) => request.name !== HEALTH);
login.item.unshift({
  name: HEALTH,
  event: [{
    listen: 'test',
    script: {
      type: 'text/javascript',
      exec: [
        "pm.test('HTTP 200', () => pm.response.to.have.status(200));",
        "pm.test('solo informa el estado UP', () => pm.expect(pm.response.json()).to.eql({ status: 'UP' }));",
      ],
    },
  }],
  request: {
    method: 'GET',
    header: [],
    url: { raw: '{{baseUrl}}/actuator/health', host: ['{{baseUrl}}'], path: ['actuator', 'health'] },
  },
  response: [],
});

fs.writeFileSync(FILE, `${JSON.stringify(collection, null, 2)}\n`.replace(/\n/g, '\r\n'));
