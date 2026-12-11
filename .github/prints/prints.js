// Capturas de tela do relatório técnico, com o sistema no ar pelo Docker Compose.
const { chromium } = require('playwright');
const fs = require('fs');

const OUT = 'out';
const SLOT = process.argv[2];
const PASSWORD = 'senha123';
fs.mkdirSync(OUT, { recursive: true });

const basic = user => 'Basic ' + Buffer.from(`${user}:${PASSWORD}`).toString('base64');
async function me(user) {
  const r = await fetch('http://localhost:8080/api/me', { headers: { Authorization: basic(user) } });
  return r.json();
}

async function step(name, fn) {
  try { await fn(); console.log('ok', name); }
  catch (e) { console.log('FALHOU', name, e.message); }
}

async function graphiql(browser, name, user, query) {
  const ctx = await browser.newContext({
    httpCredentials: { username: user, password: PASSWORD },
    viewport: { width: 1440, height: 820 }, deviceScaleFactor: 1.5,
    permissions: ['clipboard-read', 'clipboard-write'],
  });
  const page = await ctx.newPage();
  try {
    await page.goto('http://localhost:8080/graphiql?path=/graphql');
    await page.waitForSelector('.graphiql-query-editor', { timeout: 60000 });
    await page.waitForTimeout(1500);
    const how = await page.evaluate(q => {
      const cm = document.querySelector('.graphiql-query-editor .CodeMirror');
      if (cm && cm.CodeMirror) { cm.CodeMirror.setValue(q); return 'cm5'; }
      if (window.monaco) {
        const models = window.monaco.editor.getModels();
        if (models.length) { models[0].setValue(q); return 'monaco'; }
      }
      return null;
    }, query);
    if (!how) {
      await page.click('.graphiql-query-editor');
      await page.keyboard.press('Control+A');
      await page.evaluate(q => navigator.clipboard.writeText(q), query);
      await page.keyboard.press('Control+V');
    }
    const button = await page.$('.graphiql-execute-button');
    if (button) await button.click(); else await page.keyboard.press('Control+Enter');
    await page.waitForFunction(() => {
      const r = document.querySelector('.graphiql-response');
      return r && /"(data|errors)"/.test(r.innerText);
    }, null, { timeout: 30000 });
    await page.waitForTimeout(800);
    await page.screenshot({ path: `${OUT}/${name}.png` });
  } catch (e) {
    await page.screenshot({ path: `${OUT}/debug-${name}.png` }).catch(() => {});
    fs.writeFileSync(`${OUT}/debug-${name}.html`, await page.content().catch(() => ''));
    throw e;
  } finally {
    await ctx.close();
  }
}

(async () => {
  const browser = await chromium.launch();
  const lucas = await me('lucas.hoffmann');
  const mariana = await me('mariana.klein');
  const helena = await me('helena.becker');
  const rafaelId = await fetch('http://localhost:8080/graphql', {
    method: 'POST',
    headers: { Authorization: basic('carla.muller'), 'Content-Type': 'application/json' },
    body: JSON.stringify({ query: '{ doctors { id crm } }' }),
  }).then(r => r.json()).then(b => b.data.doctors.find(d => d.crm === '234567/RS').id);

  const future = new Date(Date.now() + 14 * 86400000);
  const p = n => String(n).padStart(2, '0');
  const newSlot = `${future.getUTCFullYear()}-${p(future.getUTCMonth() + 1)}-${p(future.getUTCDate())}T10:00`;

  await step('03-forbidden', () => graphiql(browser, '03-forbidden', 'mariana.klein',
`# Logada como mariana.klein (paciente), pedindo o histórico do Lucas
query {
  patientAppointments(patientId: ${lucas.patientId}, filter: ALL) {
    id
    scheduledAt
    status
  }
}`));

  await step('04-historico', () => graphiql(browser, '04-historico', 'mariana.klein',
`# Logada como mariana.klein (paciente): as próprias consultas futuras
query {
  patientAppointments(filter: UPCOMING) {
    id
    scheduledAt
    reason
    status
    doctor { name specialty crm }
  }
}`));

  await step('05-agendar', () => graphiql(browser, '05-agendar', 'carla.muller',
`# Logada como carla.muller (enfermeira)
mutation {
  scheduleAppointment(input: {
    patientId: ${mariana.patientId}
    doctorId: ${helena.doctorId}
    scheduledAt: "${newSlot}"
    reason: "Retorno com exames"
  }) {
    id
    status
    scheduledAt
    patient { name }
    doctor { name crm }
  }
}`));

  await step('06-conflict', () => graphiql(browser, '06-conflict', 'carla.muller',
`# O Dr. Rafael já tem consulta agendada em ${SLOT}
mutation {
  scheduleAppointment(input: {
    patientId: ${mariana.patientId}
    doctorId: ${rafaelId}
    scheduledAt: "${SLOT}"
  }) {
    id
    status
  }
}`));

  await step('07-rabbitmq', async () => {
    const page = await browser.newPage({ viewport: { width: 1440, height: 760 }, deviceScaleFactor: 1.5 });
    await page.goto('http://localhost:15672/');
    await page.fill('input[name="username"]', 'hospital');
    await page.fill('input[name="password"]', 'hospital');
    await page.click('input[type="submit"]');
    await page.waitForTimeout(2000);
    await page.goto('http://localhost:15672/#/queues');
    await page.waitForSelector('text=notification.appointments.dlq', { timeout: 30000 });
    await page.waitForTimeout(1500);
    await page.screenshot({ path: `${OUT}/07-rabbitmq-filas.png` });
    await page.goto('http://localhost:15672/#/exchanges/%2F/hospital.appointments');
    await page.waitForSelector('text=appointment.#', { timeout: 30000 });
    await page.waitForTimeout(1500);
    await page.screenshot({ path: `${OUT}/07b-rabbitmq-exchange.png`, fullPage: true });
    await page.close();
  });

  await step('08-mailpit', async () => {
    const page = await browser.newPage({ viewport: { width: 1440, height: 760 }, deviceScaleFactor: 1.5 });
    await page.goto('http://localhost:8025/');
    await page.waitForTimeout(3000);
    await page.screenshot({ path: `${OUT}/08-mailpit-caixa.png` });
    const list = await fetch('http://localhost:8025/api/v1/messages').then(r => r.json());
    const reminder = list.messages.find(m => m.Subject.startsWith('Lembrete'))
      || list.messages.find(m => m.Subject.startsWith('Consulta agendada'));
    await page.goto(`http://localhost:8025/view/${reminder.ID}`);
    await page.waitForTimeout(3000);
    await page.screenshot({ path: `${OUT}/09-mailpit-lembrete.png` });
    await page.close();
  });

  await step('12-newman-html', async () => {
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1.5 });
    await page.goto('file://' + require('path').resolve('../../newman-report.html'));
    await page.waitForTimeout(2000);
    await page.screenshot({ path: `${OUT}/12-newman-relatorio.png` });
    await page.close();
  });

  await step('15-actions', async () => {
    const page = await browser.newPage({ viewport: { width: 1440, height: 860 }, deviceScaleFactor: 1.5 });
    await page.goto('https://github.com/mikaelapg/hospital-scheduling/actions/runs/48700646848');
    await page.waitForTimeout(5000);
    await page.screenshot({ path: `${OUT}/15-actions.png` });
    await page.close();
  });

  await browser.close();
})();
