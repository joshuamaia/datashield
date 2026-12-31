import type { SessionData } from 'express-session';
import { MemorySessionStore } from '../src/auth/session';
import { knownRoles } from '../src/auth/roles';
import { JsonLogger } from '../src/common/json-logger';
import { loadConfig } from '../src/config';

const env = { SESSION_SECRET: 'x'.repeat(32), OIDC_CLIENT_SECRET: 'y' };

describe('configuration', () => {
  it('needs the secrets', () => {
    expect(() => loadConfig({})).toThrow('SESSION_SECRET');
    expect(() => loadConfig({ SESSION_SECRET: 'x'.repeat(32) })).toThrow('OIDC_CLIENT_SECRET');
    expect(() => loadConfig({ ...env, SESSION_SECRET: 'short' })).toThrow('32');
    expect(() => loadConfig({ ...env, PORT: 'abc' })).toThrow('PORT');
  });

  it('has defaults for local use and keeps the documentation off', () => {
    expect(loadConfig(env)).toMatchObject({ port: 3000, swagger: false, sessionIdleMs: 1_800_000, oidc: { clientId: 'datashield-bff' } });
  });
});

describe('session store', () => {
  const data = (n: number) => ({ startedAt: n }) as SessionData;
  const read = (store: MemorySessionStore, id: string) => {
    let found: SessionData | null | undefined;
    store.get(id, (_, session) => { found = session; });
    return found;
  };

  it('forgets idle sessions', () => {
    let now = 0;
    const store = new MemorySessionStore(100, 10, () => now);
    store.set('a', data(1));
    now = 99;
    expect(read(store, 'a')).toEqual({ startedAt: 1 });
    now = 100;
    expect(read(store, 'a')).toBeNull();
    expect(store.size).toBe(0);
  });

  it('never exceeds its capacity and discards the least recently used', () => {
    const store = new MemorySessionStore(100, 2, () => 0);
    store.set('a', data(1));
    store.set('b', data(2));
    store.touch('a', data(1));
    store.set('c', data(3));
    expect(store.size).toBe(2);
    expect(read(store, 'b')).toBeNull();
    expect(read(store, 'a')).not.toBeNull();
  });

  it('does not revive a destroyed session', () => {
    const store = new MemorySessionStore(100, 2);
    store.set('a', data(1));
    store.destroy('a');
    store.touch('a', data(1));
    expect(read(store, 'a')).toBeNull();
  });
});

it('keeps only known profiles', () => {
  expect(knownRoles(['offline_access', 'VIEWER', 'ROOT'])).toEqual(['VIEWER']);
  expect(knownRoles('ADMIN')).toEqual([]);
});

it('writes one JSON object per line', () => {
  const lines: string[] = [];
  const write = jest.spyOn(process.stdout, 'write').mockImplementation((line) => { lines.push(String(line)); return true; });
  const logger = new JsonLogger();
  logger.log({ event: 'x' }, 'ctx');
  logger.warn('careful');
  logger.error('failed', 'stack', 'ctx');
  write.mockRestore();
  expect(lines.map((line) => (JSON.parse(line) as { level: string }).level)).toEqual(['info', 'warn', 'error']);
  expect(JSON.parse(lines[0])).toMatchObject({ event: 'x', logger: 'ctx' });
});
