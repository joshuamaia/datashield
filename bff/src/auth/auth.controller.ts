import { Controller, Get, HttpCode, Inject, Logger, Post, Query, Req, Res } from '@nestjs/common';
import { ApiExcludeEndpoint, ApiOperation, ApiTags } from '@nestjs/swagger';
import { Throttle } from '@nestjs/throttler';
import type { Request, Response } from 'express';
import { randomBytes } from 'node:crypto';
import { BackendClient } from '../backend/backend.client.js';
import { CONFIG, type AppConfig } from '../config.js';
import { LoginQuery, MeResponse } from './auth.dto.js';
import { OidcPort } from './oidc.port.js';
import { Public } from './roles.js';
import { destroy, regenerate } from './session.js';

@ApiTags('Authentication')
@Controller('auth')
export class AuthController {
  private readonly logger = new Logger('auth');

  constructor(private readonly oidc: OidcPort, private readonly backend: BackendClient, @Inject(CONFIG) private readonly config: AppConfig) {}

  /** Starts the Authorization Code flow with PKCE. */
  @Public() @Throttle({ default: { limit: 30, ttl: 60_000 } }) @Get('login')
  async login(@Query() query: LoginQuery, @Req() req: Request, @Res() res: Response): Promise<void> {
    try {
      const { url, attempt } = await this.oidc.begin(this.redirectUri, query.lang);
      req.session.login = { ...attempt, returnTo: query.returnTo ?? '/' };
      res.redirect(url);
    } catch (error) {
      this.fail(res, error, 'provider_unavailable');
    }
  }

  @Public() @ApiExcludeEndpoint() @Get('callback')
  async callback(@Req() req: Request, @Res() res: Response): Promise<void> {
    const login = req.session.login;
    if (!login) return this.fail(res, undefined, 'login_expired');
    try {
      const { tokens, identity } = await this.oidc.complete(new URL(req.originalUrl, this.config.publicUrl), login);
      await regenerate(req); // a session identifier known before the login is worth nothing after it
      Object.assign(req.session, { user: identity, tokens, csrf: randomBytes(32).toString('base64url'), startedAt: Date.now() });
      await this.recordSession(req, 'LOGIN');
      res.redirect(this.config.publicUrl + login.returnTo);
    } catch (error) {
      delete req.session.login;
      this.fail(res, error, 'login_failed');
    }
  }

  @ApiOperation({ summary: 'Signed-in user and the CSRF token to send on every change' })
  @Get('me')
  me(@Req() req: Request): MeResponse {
    const { username, name, roles } = req.session.user!;
    return { username, name, roles, csrfToken: req.session.csrf! };
  }

  /** Ends the local session and the one at the identity provider. */
  @Post('logout') @HttpCode(204)
  async logout(@Req() req: Request): Promise<void> {
    await this.recordSession(req, 'LOGOUT');
    const refreshToken = req.session.tokens?.refreshToken;
    if (req.session.user) await destroy(req);
    if (refreshToken) await this.oidc.endSession(refreshToken).catch(() => this.logger.warn({ event: 'provider_logout_failed' }));
  }

  private get redirectUri(): string { return `${this.config.publicUrl}/auth/callback`; }

  /** The trail belongs to the backend. Its absence must not lock anybody in or out, but it is reported. */
  private async recordSession(req: Request, event: 'LOGIN' | 'LOGOUT'): Promise<void> {
    await this.backend.json(req, 'POST', '/api/v1/audit/sessions', { event }).catch(() => this.logger.warn({ event: 'session_audit_failed' }));
  }

  private fail(res: Response, error: unknown, reason: string): void {
    this.logger.warn({ event: 'login_failure', reason, kind: error instanceof Error ? error.name : undefined });
    res.redirect(`${this.config.publicUrl}/welcome?error=${reason}`);
  }
}
