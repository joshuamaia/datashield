import { Injectable } from '@nestjs/common';
import type { Request } from 'express';
import { ProblemException } from '../common/problem.js';
import { OidcPort } from './oidc.port.js';
import { destroy } from './session.js';

const RENEW_BEFORE_MS = 20_000;

export const sessionExpired = () => new ProblemException(401, 'SESSION_EXPIRED', 'Your session has expired');

/** Hands out a valid access token, renewing it when it is about to expire. */
@Injectable()
export class TokenService {
  private readonly renewals = new Map<string, ReturnType<OidcPort['refresh']>>();

  constructor(private readonly oidc: OidcPort) {}

  async accessToken(req: Request): Promise<string> {
    const tokens = req.session.tokens;
    if (!tokens) throw sessionExpired();
    if (tokens.expiresAt - RENEW_BEFORE_MS > Date.now()) return tokens.accessToken;
    if (!tokens.refreshToken) return this.expire(req);
    try {
      const renewed = await this.renew(req.sessionID, tokens.refreshToken);
      req.session.tokens = renewed.tokens;
      if (renewed.identity) req.session.user = renewed.identity;
      return renewed.tokens.accessToken;
    } catch {
      return this.expire(req);
    }
  }

  /** Parallel requests of one session share a renewal, since the provider may rotate the refresh token. */
  private renew(sid: string, refreshToken: string): ReturnType<OidcPort['refresh']> {
    let renewal = this.renewals.get(sid);
    if (!renewal) {
      renewal = this.oidc.refresh(refreshToken).finally(() => this.renewals.delete(sid));
      this.renewals.set(sid, renewal);
    }
    return renewal;
  }

  private async expire(req: Request): Promise<never> {
    await destroy(req);
    throw sessionExpired();
  }
}
