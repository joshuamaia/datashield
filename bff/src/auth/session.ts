import session from 'express-session';
import type { Request, RequestHandler } from 'express';
import type { AppConfig } from '../config.js';
import type { Identity, LoginAttempt, TokenSet } from './oidc.port.js';

declare module 'express-session' {
  interface SessionData {
    login?: LoginAttempt & { returnTo: string };
    user?: Identity;
    tokens?: TokenSet;
    csrf?: string;
    startedAt?: number;
  }
}

/**
 * Sessions live in the memory of this process: nothing sensitive reaches the disk, and a restart signs everybody out.
 * Expired entries are dropped as new ones arrive and the total is capped, the oldest leaving first.
 */
export class MemorySessionStore extends session.Store {
  private readonly entries = new Map<string, { data: string; expiresAt: number }>();

  constructor(private readonly ttlMs: number, private readonly capacity: number, private readonly now: () => number = Date.now) { super(); }

  get size(): number { return this.entries.size; }

  override get(sid: string, callback: (error: unknown, session?: session.SessionData | null) => void): void {
    const entry = this.entries.get(sid);
    if (entry && entry.expiresAt <= this.now()) this.entries.delete(sid);
    callback(null, entry && entry.expiresAt > this.now() ? (JSON.parse(entry.data) as session.SessionData) : null);
  }

  override set(sid: string, data: session.SessionData, callback?: (error?: unknown) => void): void {
    this.entries.delete(sid); // reinserted at the end, which keeps the map ordered by last use
    for (const [id, entry] of this.entries) {
      if (entry.expiresAt > this.now() && this.entries.size < this.capacity) break;
      this.entries.delete(id);
    }
    this.entries.set(sid, { data: JSON.stringify(data), expiresAt: this.now() + this.ttlMs });
    callback?.();
  }

  /** A request that finishes after the logout must not bring the session back. */
  override touch(sid: string, data: session.SessionData, callback?: () => void): void {
    if (this.entries.has(sid)) this.set(sid, data);
    callback?.();
  }

  override destroy(sid: string, callback?: (error?: unknown) => void): void {
    this.entries.delete(sid);
    callback?.();
  }
}

export function sessionMiddleware(config: AppConfig): RequestHandler {
  const secure = config.publicUrl.startsWith('https:');
  return session({
    name: secure ? '__Host-datashield' : 'datashield.sid',
    secret: config.sessionSecret,
    resave: false,
    saveUninitialized: false,
    rolling: true,
    store: new MemorySessionStore(config.sessionIdleMs, config.maxSessions),
    cookie: { httpOnly: true, sameSite: 'lax', secure, path: '/', maxAge: config.sessionIdleMs },
  });
}

export const regenerate = (req: Request) =>
  new Promise<void>((resolve, reject) => req.session.regenerate((error?: Error) => (error ? reject(error) : resolve())));
export const destroy = (req: Request) =>
  new Promise<void>((resolve, reject) => req.session.destroy((error?: Error) => (error ? reject(error) : resolve())));
