import { Logger } from '@nestjs/common';
import type { NestExpressApplication } from '@nestjs/platform-express';
import { Test } from '@nestjs/testing';
import { createServer, type IncomingHttpHeaders, type Server, type ServerResponse } from 'node:http';
import type { AddressInfo } from 'node:net';
import request from 'supertest';
import { AppModule } from '../src/app.module';
import { configure } from '../src/app.setup';
import { type Identity, OidcPort } from '../src/auth/oidc.port';
import { type AppConfig, loadConfig } from '../src/config';

export interface Received { method: string; path: string; query: Record<string, string>; headers: IncomingHttpHeaders; body: string }

/** A real HTTP server in the place of the Spring Boot API, so the BFF is exercised over the network. */
export class FakeBackend {
  readonly received: Received[] = [];
  reply: (request: Received, res: ServerResponse) => void = (_, res) => { res.end('{}'); };
  private server!: Server;

  static ok = (body: unknown, status = 200) => (_: Received, res: ServerResponse) => {
    res.writeHead(status, { 'Content-Type': 'application/json' }).end(JSON.stringify(body));
  };

  static problem = (status: number, body: object) => (_: Received, res: ServerResponse) => {
    res.writeHead(status, { 'Content-Type': 'application/problem+json' }).end(JSON.stringify(body));
  };

  async start(): Promise<string> {
    this.server = createServer((req, res) => {
      const chunks: Buffer[] = [];
      req.on('data', (chunk: Buffer) => chunks.push(chunk));
      req.on('end', () => {
        const url = new URL(req.url!, 'http://backend');
        const entry = { method: req.method!, path: url.pathname, query: Object.fromEntries(url.searchParams), headers: req.headers, body: Buffer.concat(chunks).toString('latin1') };
        if (url.pathname === '/api/v1/audit/sessions') {
          this.sessions.push(JSON.parse(entry.body).event);
          res.writeHead(204).end();
          return;
        }
        this.received.push(entry);
        this.reply(entry, res);
      });
    });
    await new Promise<void>((resolve) => this.server.listen(0, '127.0.0.1', resolve));
    return `http://127.0.0.1:${(this.server.address() as AddressInfo).port}`;
  }

  readonly sessions: string[] = [];
  get last(): Received { return this.received.at(-1)!; }

  async stop(): Promise<void> {
    this.server.closeAllConnections();
    await new Promise((resolve) => this.server.close(resolve));
  }
}

export class FakeOidc extends OidcPort {
  static roles = ['SECURITY_ANALYST'];
  static tokenLifetimeMs = 300_000;
  static refreshes = 0;
  static failRefresh = false;
  static ended: string[] = [];

  static reset(): void { Object.assign(FakeOidc, { roles: ['SECURITY_ANALYST'], tokenLifetimeMs: 300_000, refreshes: 0, failRefresh: false, ended: [] }); }

  begin(redirectUri: string, language?: string) {
    const url = `http://idp.test/auth?redirect_uri=${encodeURIComponent(redirectUri)}&lang=${language ?? ''}`;
    return Promise.resolve({ url, attempt: { state: 'state-1', nonce: 'nonce-1', codeVerifier: 'verifier-1' } });
  }

  complete(callback: URL, attempt: { state: string }) {
    if (callback.searchParams.get('state') !== attempt.state) return Promise.reject(new Error('state mismatch'));
    return Promise.resolve({ tokens: this.tokens('access-1'), identity: this.identity() });
  }

  async refresh(refreshToken: string) {
    FakeOidc.refreshes++;
    await new Promise((resolve) => setTimeout(resolve, 20));
    if (FakeOidc.failRefresh || refreshToken !== 'refresh-1') throw new Error('invalid_grant');
    FakeOidc.tokenLifetimeMs = 300_000;
    return { tokens: this.tokens('access-2'), identity: this.identity() };
  }

  endSession(refreshToken: string) {
    FakeOidc.ended.push(refreshToken);
    return Promise.resolve();
  }

  private tokens = (accessToken: string) => ({ accessToken, refreshToken: 'refresh-1', expiresAt: Date.now() + FakeOidc.tokenLifetimeMs });
  private identity = (): Identity => ({ id: `user-${FakeOidc.roles.join('-')}`, username: 'analyst', name: 'Ana Lista', roles: FakeOidc.roles });
}

export const PUBLIC_URL = 'http://localhost:4200';
export const ID = '0b4c8d1e-1111-4222-8333-444455556666';

export interface Stack { app: NestExpressApplication; backend: FakeBackend; http: ReturnType<typeof request>; logs: string[]; stop: () => Promise<void> }

export async function startStack(overrides: Partial<AppConfig> = {}): Promise<Stack> {
  FakeOidc.reset();
  const backend = new FakeBackend();
  const backendUrl = await backend.start();
  const config: AppConfig = {
    ...loadConfig({ SESSION_SECRET: 's'.repeat(40), OIDC_CLIENT_SECRET: 'secret', PUBLIC_URL, SWAGGER_ENABLED: 'true' }), backendUrl, ...overrides,
  };
  const logs: string[] = [];
  const module = await Test.createTestingModule({ imports: [AppModule.register(config, FakeOidc)] }).compile();
  const app = module.createNestApplication<NestExpressApplication>({ bodyParser: false });
  const keep = (message: unknown) => { logs.push(JSON.stringify(message)); };
  app.useLogger({ log: keep, warn: keep, error: keep });
  Logger.overrideLogger({ log: keep, warn: keep, error: keep });
  configure(app, config);
  await app.listen(0, '127.0.0.1');
  return { app, backend, logs, http: request(app.getHttpServer()), stop: async () => { await app.close(); await backend.stop(); } };
}

export interface SignedIn { cookie: string; csrf: string }

export async function signIn(stack: Stack, ...roles: string[]): Promise<SignedIn> {
  if (roles.length) FakeOidc.roles = roles;
  const started = await stack.http.get('/auth/login?returnTo=/scanner').expect(302);
  const anonymous = cookieOf(started);
  const callback = await stack.http.get('/auth/callback?code=abc&state=state-1').set('Cookie', anonymous).expect(302);
  const cookie = cookieOf(callback);
  const me = await stack.http.get('/auth/me').set('Cookie', cookie).expect(200);
  return { cookie, csrf: me.body.csrfToken };
}

export const cookieOf = (response: { headers: Record<string, unknown> }) => (response.headers['set-cookie'] as string[])[0].split(';')[0];
