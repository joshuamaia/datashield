import { AsyncLocalStorage } from 'node:async_hooks';
import { randomUUID } from 'node:crypto';
import { Logger } from '@nestjs/common';
import type { NextFunction, Request, Response } from 'express';

export const CORRELATION_HEADER = 'X-Correlation-ID';
const VALID = /^[A-Za-z0-9-]{8,64}$/;
const storage = new AsyncLocalStorage<string>();

export const correlationId = (): string | undefined => storage.getStore();

/** Accepts the identifier of the browser when well formed, echoes it and writes one access line per request. */
export function correlation(req: Request, res: Response, next: NextFunction): void {
  const received = req.header(CORRELATION_HEADER);
  const id = received && VALID.test(received) ? received : randomUUID();
  res.setHeader(CORRELATION_HEADER, id);
  const start = performance.now();
  storage.run(id, () => {
    res.once('close', () => {
      const route = (req.route as { path?: string } | undefined)?.path ?? 'unmatched';
      // The route pattern is logged, never the address: identifiers and search terms stay out.
      if (route !== '/health') {
        storage.run(id, () => new Logger('http').log({ method: req.method, route, status: res.statusCode, durationMs: Math.round(performance.now() - start) }));
      }
    });
    next();
  });
}
