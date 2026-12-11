// Temporário: faz as chamadas GraphQL das figuras do relatório e imprime pedido e resposta.
const SLOT = process.argv[2];
const URL = 'http://localhost:8080';
const basic = u => 'Basic ' + Buffer.from(`${u}:senha123`).toString('base64');

async function me(user) {
  return fetch(`${URL}/api/me`, { headers: { Authorization: basic(user) } }).then(r => r.json());
}

async function gql(fig, user, query) {
  const res = await fetch(`${URL}/graphql`, {
    method: 'POST',
    headers: { Authorization: basic(user), 'Content-Type': 'application/json' },
    body: JSON.stringify({ query }),
  });
  const body = await res.json();
  console.log(`===FIG ${fig}===`);
  console.log(`$ curl -u ${user}:senha123 -X POST ${URL}/graphql`);
  console.log(query);
  console.log('');
  console.log(`HTTP ${res.status}`);
  console.log(JSON.stringify(body, null, 2));
  console.log(`===FIM ${fig}===`);
}

(async () => {
  const lucas = await me('lucas.hoffmann');
  const mariana = await me('mariana.klein');
  const helena = await me('helena.becker');
  const rafaelId = await fetch(`${URL}/graphql`, {
    method: 'POST',
    headers: { Authorization: basic('carla.muller'), 'Content-Type': 'application/json' },
    body: JSON.stringify({ query: '{ doctors { id crm } }' }),
  }).then(r => r.json()).then(b => b.data.doctors.find(d => d.crm === '234567/RS').id);

  const future = new Date(Date.now() + 14 * 86400000);
  const p = n => String(n).padStart(2, '0');
  const newSlot = `${future.getUTCFullYear()}-${p(future.getUTCMonth() + 1)}-${p(future.getUTCDate())}T10:00`;

  await gql('03-forbidden', 'mariana.klein',
`query {
  patientAppointments(patientId: ${lucas.patientId}, filter: ALL) {
    id scheduledAt status
  }
}`);

  await gql('04-historico', 'mariana.klein',
`query {
  patientAppointments(filter: UPCOMING) {
    id scheduledAt reason status
    doctor { name specialty crm }
  }
}`);

  await gql('05-agendar', 'carla.muller',
`mutation {
  scheduleAppointment(input: {
    patientId: ${mariana.patientId}
    doctorId: ${helena.doctorId}
    scheduledAt: "${newSlot}"
    reason: "Retorno com exames"
  }) {
    id status scheduledAt
    patient { name }
    doctor { name crm }
  }
}`);

  await gql('06-conflict', 'carla.muller',
`mutation {
  scheduleAppointment(input: {
    patientId: ${mariana.patientId}
    doctorId: ${rafaelId}
    scheduledAt: "${SLOT}"
  }) { id status }
}`);
})().catch(e => { console.error(e); process.exit(1); });
