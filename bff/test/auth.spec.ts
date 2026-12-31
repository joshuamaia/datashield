import { cookieOf, FakeOidc, PUBLIC_URL, signIn, type Stack, startStack } from './harness';

describe('authentication and session', () => {
  let stack: Stack;
  beforeAll(async () => { stack = await startStack(); });
  afterAll(() => stack.stop());
  beforeEach(() => FakeOidc.reset());

  it('signs in with a protected cookie and without exposing tokens', async () => {
    const login = await stack.http.get('/auth/login?returnTo=/policies&lang=pt-BR').expect(302);
    expect(login.headers.location).toContain(encodeURIComponent(`${PUBLIC_URL}/auth/callback`));
    const callback = await stack.http.get('/auth/callback?code=abc&state=state-1').set('Cookie', cookieOf(login)).expect(302);
    expect(callback.headers.location).toBe(`${PUBLIC_URL}/policies`);
    expect(callback.headers['set-cookie'][0]).toMatch(/HttpOnly.*SameSite=Lax/);
    const me = await stack.http.get('/auth/me').set('Cookie', cookieOf(callback)).expect(200);
    expect(Object.keys(me.body).sort()).toEqual(['csrfToken', 'name', 'roles', 'username']);
    expect(JSON.stringify(me.body)).not.toMatch(/access-1|refresh-1/);
    expect(stack.backend.sessions).toContain('LOGIN');
  });

  it('changes the session identifier at the login', async () => {
    const login = await stack.http.get('/auth/login').expect(302);
    const callback = await stack.http.get('/auth/callback?code=abc&state=state-1').set('Cookie', cookieOf(login));
    expect(cookieOf(callback)).not.toBe(cookieOf(login));
    await stack.http.get('/auth/me').set('Cookie', cookieOf(login)).expect(401);
  });

  it('refuses a callback with another state or without a started login', async () => {
    const login = await stack.http.get('/auth/login').expect(302);
    const forged = await stack.http.get('/auth/callback?code=abc&state=other').set('Cookie', cookieOf(login)).expect(302);
    expect(forged.headers.location).toBe(`${PUBLIC_URL}/welcome?error=login_failed`);
    const orphan = await stack.http.get('/auth/callback?code=abc&state=state-1').expect(302);
    expect(orphan.headers.location).toBe(`${PUBLIC_URL}/welcome?error=login_expired`);
  });

  it.each(['//evil.test', 'https://evil.test', '/\\evil.test', '/a?b=c'])('refuses to return to %s', async (target) => {
    await stack.http.get('/auth/login').query({ returnTo: target }).expect(400);
  });

  it('ends the session here and at the provider', async () => {
    const { cookie, csrf } = await signIn(stack);
    await stack.http.post('/auth/logout').set('Cookie', cookie).set('X-CSRF-Token', csrf).expect(204);
    await stack.http.get('/auth/me').set('Cookie', cookie).expect(401);
    expect(FakeOidc.ended).toEqual(['refresh-1']);
    expect(stack.backend.sessions.at(-1)).toBe('LOGOUT');
  });

  it('renews an expiring token once for parallel requests', async () => {
    FakeOidc.tokenLifetimeMs = 1_000;
    // The login itself calls the backend, so the token is already due for renewal there.
    const { cookie } = await signIn(stack);
    FakeOidc.refreshes = 0;
    await Promise.all([1, 2, 3].map(() => stack.http.get('/api/v1/dashboard').set('Cookie', cookie).expect(200)));
    expect(FakeOidc.refreshes).toBeLessThanOrEqual(1);
    expect(stack.backend.last.headers.authorization).toBe('Bearer access-2');
  });

  it('expires the session when the provider refuses the renewal', async () => {
    const real = Date.now();
    const { cookie } = await signIn(stack);
    FakeOidc.failRefresh = true;
    const clock = jest.spyOn(Date, 'now').mockReturnValue(real + 299_000);
    const response = await stack.http.get('/api/v1/dashboard').set('Cookie', cookie).expect(401);
    clock.mockRestore();
    expect(response.body.code).toBe('SESSION_EXPIRED');
    await stack.http.get('/auth/me').set('Cookie', cookie).expect(401);
  });

  it('ends the session at the absolute limit even when in use', async () => {
    const limited = await startStack({ sessionMaxMs: 1 });
    try {
      const login = await limited.http.get('/auth/login');
      const callback = await limited.http.get('/auth/callback?code=abc&state=state-1').set('Cookie', cookieOf(login));
      await new Promise((resolve) => setTimeout(resolve, 10));
      const response = await limited.http.get('/auth/me').set('Cookie', cookieOf(callback)).expect(401);
      expect(response.body.code).toBe('SESSION_EXPIRED');
    } finally { await limited.stop(); }
  });

  it('uses a Secure, host-bound cookie over HTTPS', async () => {
    const secure = await startStack({ publicUrl: 'https://datashield.test' });
    try {
      const login = await secure.http.get('/auth/login').set('X-Forwarded-Proto', 'https');
      expect(login.headers['set-cookie'][0]).toMatch(/^__Host-datashield=.*Secure/);
      expect(login.headers['strict-transport-security']).toBeDefined();
    } finally { await secure.stop(); }
  });
});
