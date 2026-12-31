// Exercises the running stack through real logins: node scripts/smoke-test.mjs [base address]
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { randomUUID } from 'node:crypto';
import { BASE, Browser } from './browser.mjs';


let passed = 0;
async function check(name, action) {
  try { await action(); passed++; console.log(`ok    ${name}`); } catch (error) { console.error(`FAIL  ${name}\n      ${error.message}`); process.exitCode = 1; }
}

const users = {};
await check('all four profiles sign in with their own role', async () => {
  for (const [name, role] of [['admin', 'ADMIN'], ['analyst', 'SECURITY_ANALYST'], ['auditor', 'AUDITOR'], ['viewer', 'VIEWER']]) {
    users[name] = await new Browser().login(`${name}.dev`);
    assert.deepEqual(users[name].me.roles, [role]);
  }
});
if (process.exitCode) process.exit();
const { admin, analyst, auditor, viewer } = users;

await check('profiles are enforced', async () => {
  await viewer.json('GET', '/scans', undefined, 403);
  await analyst.json('GET', '/audit?size=1', undefined, 403);
  await auditor.json('POST', '/scans', { text: 'x' }, 403);
  await new Browser().fetch(`${BASE}/api/v1/dashboard`).then((r) => assert.equal(r.status, 401));
});

await check('the scanner finds, classifies and never returns the raw value', async () => {
  const response = await analyst.api('POST', '/scans', { label: 'smoke', text: 'Cliente: Ana Sintética\nCPF: 529.982.247-25\nana@example.com' });
  const text = await response.text();
  assert.equal(response.status, 201, text);
  const types = JSON.parse(text).findings.map((f) => f.type);
  assert.ok(types.includes('CPF') && types.includes('EMAIL'), types.join());
  assert.ok(!text.includes('529.982.247-25'));
});

let jobId;
await check('a file is protected in the background with real progress events', async () => {
  const form = new FormData();
  form.append('file', new Blob([readFileSync(new URL('../samples/customers.csv', import.meta.url))]), 'customers.csv');
  const job = await analyst.json('POST', '/files?purpose=ANALYTICS&exposure=PARTNER', form, 202);
  jobId = job.id;
  const events = await (await analyst.api('GET', `/jobs/${job.id}/events`)).text();
  const statuses = [...events.matchAll(/"status":"(\w+)"/g)].map((m) => m[1]);
  assert.equal(statuses.at(-1), 'COMPLETED', statuses.join());
});

await check('the protected file is downloaded without the original values', async () => {
  const response = await analyst.api('GET', `/jobs/${jobId}/download`);
  assert.match(response.headers.get('content-disposition'), /protected-.*\.csv/);
  const result = await response.text();
  const original = readFileSync(new URL('../samples/customers.csv', import.meta.url), 'utf8');
  const cpfs = original.match(/\d{3}\.\d{3}\.\d{3}-\d{2}/g);
  assert.ok(cpfs.length > 0 && cpfs.every((cpf) => !result.includes(cpf)));
});

await check('jobs belong to who created them', async () => {
  await admin.json('GET', `/jobs/${jobId}`, undefined, 404);
  await admin.json('GET', `/jobs/${jobId}/download`, undefined, 404);
});

await check('AES-GCM round trip with a temporary key', async () => {
  const key = await viewer.json('POST', '/crypto/keys', { algorithm: 'AES_256_GCM' }, 201);
  const encrypted = await viewer.json('POST', '/crypto/encrypt', { algorithm: 'AES_256_GCM', keyId: key.id, content: 'segredo' }, 200);
  const decrypted = await viewer.json('POST', '/crypto/decrypt', { algorithm: 'AES_256_GCM', keyId: key.id, content: encrypted.output }, 200);
  assert.equal(decrypted.output, 'segredo');
});

await check('the six scenarios open', async () => {
  const scenarios = await viewer.json('GET', '/scenarios');
  assert.equal(scenarios.length, 6);
  for (const s of scenarios) assert.ok((await viewer.json('GET', `/scenarios/${s.id}`)).risk.initialScore > s.targetRisk);
});

await check('reports are generated in the three formats', async () => {
  for (const format of ['PDF', 'CSV', 'JSON']) {
    const report = await auditor.json('POST', '/reports', { type: 'CONSOLIDATED', format, english: true }, 201);
    const bytes = Buffer.from(await (await auditor.api('GET', `/reports/${report.id}/download`)).arrayBuffer());
    assert.ok(bytes.length > 100);
    if (format === 'PDF') assert.equal(bytes.subarray(0, 5).toString(), '%PDF-');
  }
});

await check('the audit chain is intact and carries the correlation identifier of the browser', async () => {
  const id = `smoke-${randomUUID()}`;
  await analyst.api('POST', '/scans', { text: 'ana@example.com' }, { 'X-Correlation-ID': id });
  const events = await auditor.json('GET', `/audit?operation=TEXT_SCANNED&size=5`);
  assert.ok(events.items.some((event) => event.correlationId === id));
  assert.equal((await auditor.json('GET', '/audit/verification')).valid, true);
});

await check('the logout ends the session', async () => {
  const response = await viewer.fetch(`${BASE}/auth/logout`, { method: 'POST', headers: { 'X-CSRF-Token': viewer.me.csrfToken } });
  assert.equal(response.status, 204);
  assert.equal((await viewer.fetch(`${BASE}/auth/me`)).status, 401);
});

console.log(`\n${passed} checks passed`);
