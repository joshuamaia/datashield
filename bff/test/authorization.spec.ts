import { FakeOidc, ID, signIn, type SignedIn, type Stack, startStack } from './harness';

const ROLES = ['ADMIN', 'SECURITY_ANALYST', 'AUDITOR', 'VIEWER'];
const ALL = 'ADMIN SECURITY_ANALYST AUDITOR VIEWER';
const ANALYSTS = 'ADMIN SECURITY_ANALYST';
const POLICY = { name: 'P', priority: 1, definition: { logic: 'ALL', conditions: [{ attribute: 'DATA_TYPE', operator: 'EQUALS', values: ['CPF'] }], action: { technique: 'SUPPRESS', generalizationLevel: 1 } } };

const MATRIX: [string, string, string, object?][] = [
  ['get', '/api/v1/dashboard', ALL],
  ['get', '/api/v1/scans', ANALYSTS],
  ['post', '/api/v1/scans', ANALYSTS, { text: 'x' }],
  ['delete', `/api/v1/scans/${ID}`, ANALYSTS],
  ['get', '/api/v1/detection-rules', ANALYSTS],
  ['get', '/api/v1/jobs', ANALYSTS],
  ['get', `/api/v1/jobs/${ID}/download`, ANALYSTS],
  ['post', '/api/v1/protection/masking', ALL, { items: [{ value: 'a', type: 'EMAIL' }] }],
  ['post', '/api/v1/protection/text', ANALYSTS, { text: 'x' }],
  ['post', '/api/v1/crypto/keys', ALL, { algorithm: 'AES_256_GCM' }],
  ['get', '/api/v1/classifications/matrix', ALL],
  ['put', '/api/v1/classifications/matrix/CPF', ANALYSTS, { level: 'RESTRICTED', justification: 'because' }],
  ['get', '/api/v1/policies', ALL],
  ['post', '/api/v1/policies', ANALYSTS, POLICY],
  ['post', `/api/v1/policies/${ID}/activate`, ANALYSTS],
  ['get', '/api/v1/risks', ALL],
  ['post', '/api/v1/risks/assess', ANALYSTS, { data: [{ type: 'CPF', level: 'RESTRICTED', occurrences: 1 }], records: 1, exposure: 'PUBLIC' }],
  ['get', '/api/v1/compliance/controls', ALL],
  ['post', '/api/v1/compliance/assessments', ANALYSTS],
  ['get', '/api/v1/audit', 'ADMIN AUDITOR'],
  ['get', '/api/v1/audit/verification', 'ADMIN AUDITOR'],
  ['get', '/api/v1/audit/export?as=CSV', 'ADMIN AUDITOR'],
  ['get', '/api/v1/reports', 'ADMIN SECURITY_ANALYST AUDITOR'],
  ['get', '/api/v1/scenarios', ALL],
];

describe('authorization', () => {
  let stack: Stack;
  const users: Record<string, SignedIn> = {};
  beforeAll(async () => {
    stack = await startStack();
    for (const role of ROLES) users[role] = await signIn(stack, role);
  });
  afterAll(() => stack.stop());

  const call = (method: string, path: string, user?: SignedIn, body?: object) => {
    const http = (stack.http as unknown as Record<string, typeof stack.http.get>)[method](path);
    if (user) void http.set('Cookie', user.cookie).set('X-CSRF-Token', user.csrf);
    return http.send(body);
  };

  it.each(MATRIX.map(([method, path, allowed, body]) => [method, path, allowed, body] as const))('%s %s is limited to %s', async (method, path, allowed, body) => {
    expect((await call(method, path, undefined, body)).status).toBe(401);
    for (const role of ROLES) {
      const before = stack.backend.received.length;
      const response = await call(method, path, users[role], body);
      if (allowed.split(' ').includes(role)) {
        expect(response.status).toBeLessThan(300);
      } else {
        expect(response.status).toBe(403);
        expect(response.body.code).toBe('ACCESS_DENIED');
        expect(stack.backend.received).toHaveLength(before);
      }
    }
  });

  it('refuses a user without any known profile', async () => {
    FakeOidc.roles = [];
    const login = await stack.http.get('/auth/login');
    const callback = await stack.http.get('/auth/callback?code=a&state=state-1').set('Cookie', login.headers['set-cookie'][0]);
    await stack.http.get('/api/v1/dashboard').set('Cookie', callback.headers['set-cookie'][0]).expect(403);
  });

  describe('request forgery', () => {
    const attempt = (headers: Record<string, string>) => stack.http.post('/api/v1/scans').set({ Cookie: users.ADMIN.cookie, ...headers }).send({ text: 'x' });

    it('requires the token of the session', async () => {
      expect((await attempt({})).body.code).toBe('CSRF_REJECTED');
      await attempt({ 'X-CSRF-Token': users.VIEWER.csrf }).expect(403);
      await attempt({ 'X-CSRF-Token': users.ADMIN.csrf }).expect(201);
    });

    it('refuses another origin even with a valid token', async () => {
      await attempt({ 'X-CSRF-Token': users.ADMIN.csrf, Origin: 'https://evil.test' }).expect(403);
      await attempt({ 'X-CSRF-Token': users.ADMIN.csrf, Origin: 'http://localhost:4200' }).expect(201);
    });
  });

  it('does not reach backend addresses it did not declare', async () => {
    for (const path of ['/api/v1/unknown', '/actuator/env', '/api/v1/samples/..%2f..%2factuator', '/api/v1/scans/not-a-uuid']) {
      const before = stack.backend.received.length;
      expect((await call('get', path, users.ADMIN)).status).toBeGreaterThanOrEqual(400);
      expect(stack.backend.received).toHaveLength(before);
    }
  });
});
