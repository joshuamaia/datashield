import { CanActivate, ExecutionContext, Inject, Injectable } from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { ThrottlerGuard } from '@nestjs/throttler';
import type { Request } from 'express';
import { timingSafeEqual } from 'node:crypto';
import { ProblemException } from '../common/problem.js';
import { CONFIG, type AppConfig } from '../config.js';
import { PUBLIC_KEY, ROLES_KEY, type Role } from './roles.js';
import { destroy } from './session.js';
import { sessionExpired } from './token.service.js';

export const CSRF_HEADER = 'X-CSRF-Token';
const SAFE = new Set(['GET', 'HEAD', 'OPTIONS']);

const same = (a: string, b: string) => a.length === b.length && timingSafeEqual(Buffer.from(a), Buffer.from(b));

/** Counts requests per signed-in user, or per address before the login. */
@Injectable()
export class RateLimitGuard extends ThrottlerGuard {
  protected override getTracker(req: Request): Promise<string> {
    return Promise.resolve(req.session?.user ? `user:${req.session.user.id}` : `ip:${req.ip}`);
  }
}

@Injectable()
export class SessionGuard implements CanActivate {
  constructor(private readonly reflector: Reflector, @Inject(CONFIG) private readonly config: AppConfig) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const targets = [context.getHandler(), context.getClass()];
    if (this.reflector.getAllAndOverride<boolean>(PUBLIC_KEY, targets)) return true;
    const req = context.switchToHttp().getRequest<Request>();
    if (!req.session.user) throw new ProblemException(401, 'UNAUTHENTICATED', 'Authentication is required');
    if (Date.now() - (req.session.startedAt ?? 0) > this.config.sessionMaxMs) {
      await destroy(req);
      throw sessionExpired();
    }
    if (!SAFE.has(req.method)) this.checkForgery(req);
    const roles = this.reflector.getAllAndOverride<Role[] | undefined>(ROLES_KEY, targets);
    const held = req.session.user.roles;
    if (roles ? !roles.some((role) => held.includes(role)) : held.length === 0) {
      throw new ProblemException(403, 'ACCESS_DENIED', 'Your profile does not allow this operation');
    }
    return true;
  }

  /** SameSite cookies are the first barrier; the token tied to the session and the Origin are the other two. */
  private checkForgery(req: Request): void {
    const origin = req.header('Origin');
    const token = req.header(CSRF_HEADER) ?? '';
    if ((origin && origin !== this.config.publicUrl) || !req.session.csrf || !same(token, req.session.csrf)) {
      throw new ProblemException(403, 'CSRF_REJECTED', 'The request could not be verified');
    }
  }
}
