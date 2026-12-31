import { createServer } from 'node:http';
import { get } from 'node:http';
import type { AddressInfo } from 'node:net';
import { FakeBackend, ID, signIn, type SignedIn, type Stack, startStack } from './harness';

describe('gateway', () => {
  let stack: Stack;
  let user: SignedIn;
  beforeAll(async () => { stack = await startStack({ maxUploadBytes: 1024 * 1024, backendTimeoutMs: 400 }); user = await signIn(stack, 'ADMIN'); });
  afterAll(() => stack.stop());
  beforeEach(() => { stack.backend.reply = FakeBackend.ok({ ok: true }); });

  const read = (path: string) => stack.http.get(path).set('Cookie', user.cookie);
  const send = (path: string) => stack.http.post(path).set('Cookie', user.cookie).set('X-CSRF-Token', user.csrf);

  it('forwards method, path, query, body and bearer token', async () => {
    await read('/api/v1/scans?page=2&size=10').expect(200, { ok: true });
    expect(stack.backend.last).toMatchObject({ method: 'GET', path: '/api/v1/scans', query: { page: '2', size: '10' } });
    expect(stack.backend.last.headers).toMatchObject({ authorization: 'Bearer access-1' });
    expect(stack.backend.last.headers.cookie).toBeUndefined();
    await send('/api/v1/scans').send({ text: 'Olá, ação' }).expect(201);
    expect(JSON.parse(Buffer.from(stack.backend.last.body, 'latin1').toString('utf8'))).toEqual({ text: 'Olá, ação' });
  });

  it('propagates a valid correlation identifier and replaces a malformed one', async () => {
    const kept = await read('/api/v1/scans').set('X-Correlation-ID', 'browser-12345678');
    expect(kept.headers['x-correlation-id']).toBe('browser-12345678');
    expect(stack.backend.last.headers['x-correlation-id']).toBe('browser-12345678');
    const replaced = await read('/api/v1/scans').set('X-Correlation-ID', 'bad id"}');
    expect(replaced.headers['x-correlation-id']).toMatch(/^[0-9a-f-]{36}$/);
  });

  it('validates before calling the backend and never echoes the value', async () => {
    const before = stack.backend.received.length;
    const response = await send('/api/v1/scans').send({ text: 'secret-value', exposure: 'EVERYWHERE', extra: 'secret-value' }).expect(400);
    expect(response.headers['content-type']).toContain('application/problem+json');
    expect(response.body.code).toBe('VALIDATION_ERROR');
    expect((response.body.errors as { field: string }[]).map((e) => e.field).sort()).toEqual(['exposure', 'extra']);
    expect(response.text).not.toContain('secret-value');
    expect(stack.backend.received).toHaveLength(before);
  });

  it('names nested fields and refuses malformed JSON', async () => {
    const nested = await send('/api/v1/protection/masking').send({ items: [{ value: 'a', type: 'NOPE' }] }).expect(400);
    expect(nested.body.errors[0].field).toBe('items.0.type');
    await send('/api/v1/scans').set('Content-Type', 'application/json').send('{"text":').expect(400);
  });

  it('relays the problem of the backend without unknown fields', async () => {
    stack.backend.reply = FakeBackend.problem(422, { code: 'INVALID_CPF', detail: 'Use a synthetic CPF', stackTrace: 'at Internal.java' });
    const response = await send('/api/v1/crypto/low-entropy').send({ cpf: '11111111111' }).expect(422);
    expect(response.body).toMatchObject({ status: 422, code: 'INVALID_CPF', detail: 'Use a synthetic CPF' });
    expect(response.text).not.toContain('Internal.java');
    expect(response.body.correlationId).toBe(response.headers['x-correlation-id']);
  });

  it('answers with a neutral error when the backend fails in an unexpected format', async () => {
    stack.backend.reply = (_, res) => res.writeHead(500).end('java.lang.NullPointerException');
    const response = await read('/api/v1/scans').expect(500);
    expect(response.body.code).toBe('BACKEND_ERROR');
    expect(response.text).not.toContain('NullPointer');
  });

  it('distinguishes slow from unavailable', async () => {
    stack.backend.reply = () => undefined;
    expect((await read('/api/v1/scans').expect(504)).body.code).toBe('BACKEND_TIMEOUT');
    const port = await freePort();
    const isolated = await startStack({ backendUrl: `http://127.0.0.1:${port}` });
    try {
      const other = await signIn(isolated);
      expect((await isolated.http.get('/api/v1/scans').set('Cookie', other.cookie).expect(502)).body.code).toBe('BACKEND_UNAVAILABLE');
    } finally { await isolated.stop(); }
  });

  it('streams uploads and refuses the ones above the limit', async () => {
    stack.backend.reply = FakeBackend.ok({ id: ID, status: 'RECEIVED' }, 202);
    await send('/api/v1/files?purpose=ANALYTICS&exposure=PARTNER').attach('file', Buffer.from('nome,cpf\n'), 'a.csv').expect(202);
    expect(stack.backend.last.query).toEqual({ purpose: 'ANALYTICS', exposure: 'PARTNER' });
    expect(stack.backend.last.headers['content-type']).toContain('multipart/form-data; boundary=');
    expect(stack.backend.last.body).toContain('nome,cpf');
    const before = stack.backend.received.length;
    await send('/api/v1/files').set('Content-Type', 'multipart/form-data; boundary=x').set('Content-Length', String(5 * 1024 * 1024)).send('x').then(
      (response) => expect(response.status).toBe(413), () => undefined);
    await send('/api/v1/files').send({ file: 'not multipart' }).expect(415);
    expect(stack.backend.received).toHaveLength(before);
  });

  it('relays downloads with their name', async () => {
    stack.backend.reply = (_, res) => res.writeHead(200, { 'Content-Type': 'text/csv', 'Content-Disposition': 'attachment; filename="p.csv"', 'X-Internal': '1' }).end('a,b');
    const response = await read(`/api/v1/jobs/${ID}/download`).expect(200);
    expect(response.headers).toMatchObject({ 'content-type': 'text/csv', 'content-disposition': 'attachment; filename="p.csv"' });
    expect(response.headers['x-internal']).toBeUndefined();
  });

  it('delivers each event as it happens and stops the backend when the browser leaves', async () => {
    let closed!: () => void;
    const backendClosed = new Promise<void>((resolve) => { closed = resolve; });
    let push!: (event: string) => void;
    stack.backend.reply = (_, res) => {
      res.writeHead(200, { 'Content-Type': 'text/event-stream' });
      res.write('event:progress\ndata:{"progress":10}\n\n');
      push = (event) => res.write(event);
      res.on('close', closed);
    };
    const { port } = stack.app.getHttpServer().address() as AddressInfo;
    const chunks: string[] = [];
    await new Promise<void>((resolve, reject) => {
      const client = get({ port, host: '127.0.0.1', path: `/api/v1/jobs/${ID}/events`, headers: { Cookie: user.cookie } }, (res) => {
        expect(res.headers['content-type']).toContain('text/event-stream');
        expect(res.headers['x-accel-buffering']).toBe('no');
        res.on('data', (chunk: Buffer) => {
          chunks.push(chunk.toString());
          // The second event is only produced after the first one arrived: proof that nothing is buffered.
          if (chunks.length === 1) push('event:progress\ndata:{"progress":60}\n\n');
          else { client.destroy(); resolve(); }
        });
      });
      client.on('error', (error) => { if (!client.destroyed) reject(error); });
    });
    expect(chunks.join('')).toContain('"progress":60');
    await backendClosed;
  });

  it('reports a refused event stream as a problem', async () => {
    stack.backend.reply = FakeBackend.problem(404, { code: 'RESOURCE_NOT_FOUND', detail: 'Job not found' });
    expect((await read(`/api/v1/jobs/${ID}/events`).expect(404)).body.code).toBe('RESOURCE_NOT_FOUND');
  });

  it('treats a token refused by the backend as an expired session', async () => {
    stack.backend.reply = FakeBackend.problem(401, {});
    expect((await read('/api/v1/scans').expect(401)).body.code).toBe('SESSION_EXPIRED');
  });

  it('sends security headers and no CORS permission', async () => {
    const response = await stack.http.get('/health').set('Origin', 'https://evil.test').expect(200);
    expect(response.headers['content-security-policy']).toContain("default-src 'self'");
    expect(response.headers['x-content-type-options']).toBe('nosniff');
    expect(response.headers['access-control-allow-origin']).toBeUndefined();
    expect(response.headers['x-powered-by']).toBeUndefined();
  });

  it('keeps tokens, bodies and identifiers out of the log', async () => {
    await send('/api/v1/scans').send({ text: 'ana.sintetica@example.com' });
    await read(`/api/v1/scans/${ID}`);
    const log = stack.logs.join('\n');
    expect(log).toContain('/api/v1/scans/:id');
    expect(log).not.toMatch(/access-1|refresh-1|ana\.sintetica|0b4c8d1e/);
  });

  it('limits the rate of each user', async () => {
    const limited = await startStack({ requestsPerMinute: 4 });
    try {
      const one = await signIn(limited, 'ADMIN');
      const statuses: number[] = [];
      for (let i = 0; i < 6; i++) statuses.push((await limited.http.get('/api/v1/scans').set('Cookie', one.cookie)).status);
      expect(statuses.filter((s) => s === 429).length).toBeGreaterThan(0);
      expect(statuses[0]).toBe(200);
      const other = await signIn(limited, 'VIEWER');
      await limited.http.get('/api/v1/dashboard').set('Cookie', other.cookie).expect(200);
    } finally { await limited.stop(); }
  });
});

async function freePort(): Promise<number> {
  const server = createServer().listen(0, '127.0.0.1');
  await new Promise((resolve) => server.once('listening', resolve));
  const { port } = server.address() as AddressInfo;
  await new Promise((resolve) => server.close(resolve));
  return port;
}
