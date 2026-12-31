import { ArgumentsHost, BadRequestException, Catch, ExceptionFilter, HttpException, Logger } from '@nestjs/common';
import { ThrottlerException } from '@nestjs/throttler';
import type { Response } from 'express';
import { STATUS_CODES } from 'node:http';
import { correlationId } from './correlation.js';

/** RFC 9457 error with the stable `code` the interface translates. */
export class ProblemException extends HttpException {
  constructor(status: number, readonly code: string, detail: string, readonly extra: Record<string, unknown> = {}) {
    super(detail, status);
  }
}

/** An error answered by the backend, already in the RFC 9457 format. */
export class BackendProblem extends ProblemException {}

const CODES: Record<number, string> = { 400: 'VALIDATION_ERROR', 401: 'UNAUTHENTICATED', 403: 'ACCESS_DENIED', 404: 'NOT_FOUND', 413: 'FILE_TOO_LARGE', 429: 'RATE_LIMITED' };

@Catch()
export class ProblemFilter implements ExceptionFilter {
  private readonly logger = new Logger('errors');

  catch(error: unknown, host: ArgumentsHost): void {
    const res = host.switchToHttp().getResponse<Response>();
    if (res.headersSent) {
      res.destroy();
      return;
    }
    const problem = this.describe(error);
    res.status(problem.status).type('application/problem+json').send(JSON.stringify({ type: 'about:blank', ...problem, correlationId: correlationId() }));
  }

  private describe(error: unknown): { status: number; title?: string; code: string; detail: string } {
    if (error instanceof ProblemException) {
      const status = error.getStatus();
      return { title: STATUS_CODES[status], ...error.extra, status, code: error.code, detail: error.message };
    }
    // Errors of the body parser carry a status but are not HttpExceptions.
    const status = error instanceof HttpException ? error.getStatus() : clientStatus(error);
    if (status === undefined || status >= 500) {
      // Only the kind of failure is logged; the message may carry user content.
      this.logger.error({ event: 'unexpected_error', kind: error instanceof Error ? error.name : typeof error, at: origin(error) });
      return { status: 500, title: STATUS_CODES[500], code: 'INTERNAL_ERROR', detail: 'Unexpected error' };
    }
    const base = { status, title: STATUS_CODES[status], code: CODES[status] ?? 'REQUEST_REJECTED' };
    if (error instanceof ThrottlerException) return { ...base, detail: 'Too many requests, try again in a moment' };
    if (error instanceof BadRequestException) return { ...base, detail: 'The request is invalid', ...validationErrors(error) };
    return { ...base, detail: STATUS_CODES[status] ?? 'Request rejected' };
  }
}

function clientStatus(error: unknown): number | undefined {
  const status = (error as { status?: unknown } | null)?.status;
  return typeof status === 'number' && status >= 400 && status < 500 ? status : undefined;
}

function origin(error: unknown): string | undefined {
  return error instanceof Error ? error.stack?.split('\n').find((line) => line.trimStart().startsWith('at '))?.trim() : undefined;
}

function validationErrors(error: BadRequestException): { errors?: unknown } {
  const response = error.getResponse() as { fields?: unknown };
  return response.fields ? { errors: response.fields } : {};
}
