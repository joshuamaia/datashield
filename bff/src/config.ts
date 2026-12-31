export interface AppConfig {
  port: number;
  /** Address the browser uses. Defines the redirect URI, the accepted Origin and whether cookies are Secure. */
  publicUrl: string;
  backendUrl: string;
  backendTimeoutMs: number;
  oidc: { issuer: string; discoveryUrl: string; clientId: string; clientSecret: string };
  sessionSecret: string;
  sessionIdleMs: number;
  sessionMaxMs: number;
  maxSessions: number;
  maxUploadBytes: number;
  requestsPerMinute: number;
  swagger: boolean;
}

const MINUTE = 60_000;

export function loadConfig(env: NodeJS.ProcessEnv = process.env): AppConfig {
  const required = (name: string): string => {
    const value = env[name]?.trim();
    if (!value) throw new Error(`Missing environment variable ${name}`);
    return value;
  };
  const number = (name: string, fallback: number): number => {
    const value = Number(env[name] || fallback);
    if (!Number.isFinite(value) || value <= 0) throw new Error(`${name} must be a positive number`);
    return value;
  };
  const sessionSecret = required('SESSION_SECRET');
  if (sessionSecret.length < 32) throw new Error('SESSION_SECRET needs at least 32 characters');
  const issuer = env.OIDC_ISSUER || 'http://localhost:8180/realms/datashield';
  return {
    port: number('PORT', 3000),
    publicUrl: (env.PUBLIC_URL || 'http://localhost:4200').replace(/\/$/, ''),
    backendUrl: (env.BACKEND_URL || 'http://localhost:8080').replace(/\/$/, ''),
    backendTimeoutMs: number('BACKEND_TIMEOUT_MS', 60_000),
    oidc: {
      issuer,
      discoveryUrl: env.OIDC_DISCOVERY_URL || `${issuer}/.well-known/openid-configuration`,
      clientId: env.OIDC_CLIENT_ID || 'datashield-bff',
      clientSecret: required('OIDC_CLIENT_SECRET'),
    },
    sessionSecret,
    sessionIdleMs: number('SESSION_IDLE_MINUTES', 30) * MINUTE,
    sessionMaxMs: number('SESSION_MAX_MINUTES', 480) * MINUTE,
    maxSessions: number('MAX_SESSIONS', 5_000),
    maxUploadBytes: number('MAX_UPLOAD_MB', 10) * 1024 * 1024,
    requestsPerMinute: number('RATE_LIMIT_PER_MINUTE', 300),
    swagger: env.SWAGGER_ENABLED === 'true',
  };
}

export const CONFIG = Symbol('CONFIG');
