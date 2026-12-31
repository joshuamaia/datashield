// A minimal browser for the scripts: cookies, the real login form of Keycloak and the CSRF token.
import assert from 'node:assert/strict';

export const BASE = process.argv[2]?.startsWith('http') ? process.argv[2] : 'http://localhost:4200';
const DEV_PASSWORD = { 'admin.dev': 'dev-only-admin', 'analyst.dev': 'dev-only-analyst', 'auditor.dev': 'dev-only-auditor', 'viewer.dev': 'dev-only-viewer' };

export class Browser {
  jar = new Map();
  async fetch(url, init = {}) {
    const host = new URL(url).host;
    const cookies = [...(this.jar.get(host) ?? new Map())].map(([k, v]) => `${k}=${v}`).join('; ');
    const response = await fetch(url, { redirect: 'manual', ...init, headers: { ...init.headers, ...(cookies && { Cookie: cookies }) } });
    for (const line of response.headers.getSetCookie()) {
      const [pair] = line.split(';');
      const at = pair.indexOf('=');
      if (!this.jar.has(host)) this.jar.set(host, new Map());
      this.jar.get(host).set(pair.slice(0, at), pair.slice(at + 1));
    }
    return response;
  }
  async login(username) {
    let response = await this.fetch(`${BASE}/auth/login?returnTo=/dashboard&lang=en`);
    assert.equal(response.status, 302, 'login redirects to the provider');
    response = await this.fetch(response.headers.get('location'));
    const action = (await response.text()).match(/action="([^"]+)"/)?.[1].replaceAll('&amp;', '&');
    assert.ok(action, 'the provider shows its form');
    response = await this.fetch(action, { method: 'POST', body: new URLSearchParams({ username, password: DEV_PASSWORD[username] }) });
    assert.equal(response.status, 302, `credentials of ${username} are accepted`);
    const callback = new URL(response.headers.get('location'));
    response = await this.fetch(BASE + callback.pathname + callback.search);
    assert.ok(response.headers.get('location').endsWith('/dashboard'), `callback returned ${response.headers.get('location')}`);
    this.me = await (await this.fetch(`${BASE}/auth/me`)).json();
    return this;
  }
  api(method, path, body, headers = {}) {
    const json = body !== undefined && !(body instanceof FormData);
    return this.fetch(`${BASE}/api/v1${path}`, {
      method, body: json ? JSON.stringify(body) : body,
      headers: { ...(json && { 'Content-Type': 'application/json' }), 'X-CSRF-Token': this.me.csrfToken, ...headers },
    });
  }
  async json(method, path, body, status) {
    const response = await this.api(method, path, body);
    const text = await response.text();
    assert.equal(response.status, status ?? (method === 'POST' ? response.status : 200), `${method} ${path}: ${text.slice(0, 300)}`);
    assert.ok(response.ok || status >= 400, `${method} ${path}: ${response.status} ${text.slice(0, 300)}`);
    return text ? JSON.parse(text) : undefined;
  }
}
