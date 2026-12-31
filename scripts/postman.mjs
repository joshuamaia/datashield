// node scripts/postman.mjs          writes docs/postman/datashield.postman_collection.json
// node scripts/postman.mjs --run    also sends every request to the running stack and checks the answers
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';

const CSV = 'nome,cpf,email\nPessoa Exemplo,529.982.247-25,pessoa@example.com';
const RULE = { name: 'Matrícula {{unique}}', description: 'Synthetic example', pattern: 'MAT-\\d{6}', confidence: 90, classification: 'INTERNAL', enabled: true };
const POLICY = { name: 'Example {{unique}}', description: 'Hides CPF from partners', priority: 10, definition: { logic: 'ALL', conditions: [{ attribute: 'DATA_TYPE', operator: 'EQUALS', values: ['CPF'] }, { attribute: 'PURPOSE', operator: 'EQUALS', values: ['PARTNER_SHARING'] }], action: { technique: 'MASK_FULL', generalizationLevel: 2 } } };

/** [name, method, path, body, variable = field of the answer] */
const FOLDERS = {
  'Session': [['Who am I (stores the CSRF token)', 'GET', '/auth/me', , { csrf: 'csrfToken' }]],
  'Scanner': [
    ['Analyse a text', 'POST', '/scans', { label: 'Example', text: CSV, format: 'CSV', exposure: 'PARTNER' }, { analysisId: 'analysis.id' }],
    ['Analyses', 'GET', '/scans?page=0&size=10'],
    ['Findings of an analysis', 'GET', '/scans/{{analysisId}}/findings?page=0&size=50', , { findingId: 'items.0.id' }],
    ['Override a classification', 'PATCH', '/scans/{{analysisId}}/findings/{{findingId}}/classification', { level: 'INTERNAL', reason: 'Synthetic document used in tests' }],
    ['Apply the policies to a text', 'POST', '/protection/text', { text: CSV, format: 'CSV', exposure: 'PARTNER', purpose: 'PARTNER_SHARING', protectUnmatched: true }],
  ],
  'Detection rules': [
    ['Try a rule', 'POST', '/detection-rules/test', { rule: RULE, sample: 'Aluno MAT-123456' }],
    ['Create a rule', 'POST', '/detection-rules', RULE, { ruleId: 'id' }],
    ['Rules', 'GET', '/detection-rules'],
    ['Delete a rule', 'DELETE', '/detection-rules/{{ruleId}}'],
  ],
  'Classification': [['Matrix', 'GET', '/classifications/matrix'], ['Classify a set of data types', 'POST', '/classifications', { dataTypes: ['EMAIL', 'CPF'] }]],
  'Files': [
    ['Protect a file (choose customers.csv)', 'POST', '/files?purpose=ANALYTICS&exposure=INTERNAL&protectUnmatched=true', { file: 'samples/customers.csv' }, { jobId: 'id' }],
    ['Progress (server-sent events)', 'GET', '/jobs/{{jobId}}/events'],
    ['Jobs', 'GET', '/jobs?page=0&size=10'],
    ['Before and after', 'GET', '/jobs/{{jobId}}/preview'],
    ['Download the protected file', 'GET', '/jobs/{{jobId}}/download'],
    ['Delete the job and its files', 'DELETE', '/jobs/{{jobId}}'],
  ],
  'Policies': [
    ['Policies', 'GET', '/policies?page=0&size=20'],
    ['Create a draft', 'POST', '/policies', POLICY, { policyId: 'id' }],
    ['Simulate it', 'POST', '/policies/{{policyId}}/simulate', { dataType: 'CPF', classification: 'RESTRICTED', fieldName: 'cpf', purpose: 'PARTNER_SHARING', confidence: 99 }],
    ['Activate it', 'POST', '/policies/{{policyId}}/activate'],
    ['Conflicts', 'GET', '/policies/conflicts'],
    ['Deactivate it', 'POST', '/policies/{{policyId}}/deactivate'],
    ['Versions', 'GET', '/policies/{{policyId}}/versions'],
    ['Export', 'GET', '/policies/export'],
  ],
  'Laboratories': [
    ['Mask', 'POST', '/protection/masking', { items: [{ value: 'pessoa@example.com', type: 'EMAIL' }] }],
    ['Pseudonymise', 'POST', '/protection/pseudonymization', { items: [{ value: 'pessoa@example.com', type: 'EMAIL' }], technique: 'PSEUDONYMIZE_HMAC', scope: 'research-a', level: 1 }],
    ['Generate a temporary AES key', 'POST', '/crypto/keys', { algorithm: 'AES_256_GCM' }, { keyId: 'id' }],
    ['Encrypt', 'POST', '/crypto/encrypt', { algorithm: 'AES_256_GCM', keyId: '{{keyId}}', content: 'synthetic message' }, { payload: 'output' }],
    ['Decrypt', 'POST', '/crypto/decrypt', { algorithm: 'AES_256_GCM', keyId: '{{keyId}}', content: '{{payload}}' }],
    ['Discard the key', 'DELETE', '/crypto/keys/{{keyId}}'],
    ['Hash', 'POST', '/crypto/hash', { algorithm: 'SHA_256', content: 'DataShield' }],
    ['Reverse the hash of a CPF', 'POST', '/crypto/low-entropy', { cpf: '529.982.247-25' }],
  ],
  'Risk': [
    ['Model', 'GET', '/risks/model'],
    ['Assess', 'POST', '/risks/assess', { records: 1000, exposure: 'PARTNER', data: [{ type: 'CPF', level: 'RESTRICTED', occurrences: 1000, technique: 'NONE' }] }],
  ],
  'Governance': [
    ['Dashboard', 'GET', '/dashboard?days=30'], ['Controls', 'GET', '/compliance/controls'], ['Run an assessment', 'POST', '/compliance/assessments', , { assessmentId: 'id' }],
    ['Generate a report', 'POST', '/reports', { type: 'COMPLIANCE', format: 'PDF', english: true, assessmentId: '{{assessmentId}}' }, { reportId: 'id' }], ['Download it', 'GET', '/reports/{{reportId}}/download'],
    ['Audit events', 'GET', '/audit?page=0&size=20'], ['Verify the audit chain', 'GET', '/audit/verification'], ['Export the audit trail', 'GET', '/audit/export?as=CSV'],
  ],
  'Playground': [['Scenarios', 'GET', '/scenarios'], ['Open a scenario', 'GET', '/scenarios/customer-exposure']],
  'Clean up': [['Delete the analysis', 'DELETE', '/scans/{{analysisId}}']],
};

const full = (path) => (path.startsWith('/auth') ? path : `/api/v1${path}`);
const item = ([name, method, path, body, variables]) => ({
  name,
  ...(variables && { event: [{ listen: 'test', script: { type: 'text/javascript', exec: ['const answer = pm.response.json();', ...Object.entries(variables).map(([v, field]) => `pm.collectionVariables.set('${v}', answer.${field.replace(/\.(\d+)/g, '[$1]')});`)] } }] }),
  request: {
    method, header: [],
    url: `{{baseUrl}}${full(path)}`,
    ...(body?.file ? { body: { mode: 'formdata', formdata: [{ key: 'file', type: 'file', src: [] }] } } : body && { body: { mode: 'raw', raw: JSON.stringify(body, null, 2).replace('{{unique}}', '{{$timestamp}}'), options: { raw: { language: 'json' } } } }),
  },
});
const collection = {
  info: { name: 'DataShield', schema: 'https://schema.getpostman.com/json/collection/v2.1.0/collection.json', description: 'Sign in at {{baseUrl}} in the browser, copy the value of the cookie datashield.sid to the variable session and send "Who am I" first. Run the requests in order: each one stores the ids the next ones use. Synthetic data only.' },
  variable: [{ key: 'baseUrl', value: 'http://localhost:4200' }, { key: 'session', value: '' }, { key: 'csrf', value: '' }],
  event: [{ listen: 'prerequest', script: { type: 'text/javascript', exec: ["pm.request.headers.upsert({ key: 'Cookie', value: 'datashield.sid=' + pm.collectionVariables.get('session') });", "pm.request.headers.upsert({ key: 'X-CSRF-Token', value: pm.collectionVariables.get('csrf') });"] } }],
  item: Object.entries(FOLDERS).map(([name, requests]) => ({ name, item: requests.map(item) })),
};
mkdirSync('docs/postman', { recursive: true });
writeFileSync('docs/postman/datashield.postman_collection.json', JSON.stringify(collection, null, 2) + '\n');

if (process.argv.includes('--run')) {
  const { Browser } = await import('./browser.mjs');
  const user = await new Browser().login('admin.dev');
  const vars = { unique: String(Date.now()) };
  const fill = (text) => text.replace(/\{\{(\w+)\}\}/g, (_, name) => vars[name] ?? `missing-${name}`);
  let failures = 0;
  for (const [name, method, path, body, variables] of Object.values(FOLDERS).flat()) {
    if (path.startsWith('/auth')) continue; // done by the login
    let data = body && JSON.parse(fill(JSON.stringify(body)));
    if (body?.file) { data = new FormData(); data.append('file', new Blob([readFileSync(body.file)]), 'customers.csv'); }
    const response = await user.api(method, fill(path), data);
    const text = await response.text();
    if (!response.ok) { failures++; console.error(`FAIL  ${response.status} ${method} ${path}: ${text.slice(0, 300)}`); continue; }
    for (const [v, field] of Object.entries(variables ?? {})) vars[v] = field.split('.').reduce((value, key) => value?.[key], JSON.parse(text));
    console.log(`ok    ${response.status} ${name}`);
  }
  process.exitCode = failures ? 1 : 0;
}
