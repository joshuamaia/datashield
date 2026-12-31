import { Inject, Injectable, Logger } from '@nestjs/common';
import type { Request, Response } from 'express';
import { Readable } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import { sessionExpired, TokenService } from '../auth/token.service.js';
import { CORRELATION_HEADER, correlationId } from '../common/correlation.js';
import { BackendProblem, ProblemException } from '../common/problem.js';
import { CONFIG, type AppConfig } from '../config.js';

const MULTIPART_OVERHEAD = 64 * 1024;
const STREAM_HEADERS = ['content-type', 'content-disposition', 'content-length', 'cache-control'];

type RequestBody = NonNullable<RequestInit['body']>;
interface CallOptions { query?: object; body?: RequestBody; headers?: Record<string, string>; signal?: AbortSignal; duplex?: 'half' }

/** REST client of the Spring Boot API. The access token never leaves the server side. */
@Injectable()
export class BackendClient {
  private readonly logger = new Logger('backend');

  constructor(@Inject(CONFIG) private readonly config: AppConfig, private readonly tokens: TokenService) {}

  /** Same method and path of a route this BFF declared, with the validated query and body. */
  forward(req: Request, options: { query?: object; body?: unknown } = {}): Promise<unknown> {
    return this.json(req, req.method, req.path, options.body, options.query);
  }

  async json(req: Request, method: string, path: string, body?: unknown, query?: object): Promise<unknown> {
    const response = await this.call(req, method, path, {
      query, signal: AbortSignal.timeout(this.config.backendTimeoutMs),
      ...(body === undefined ? {} : { body: JSON.stringify(body), headers: { 'Content-Type': 'application/json' } }),
    });
    const text = await response.text();
    return text ? (JSON.parse(text) as unknown) : undefined;
  }

  /** Relays a multipart upload as it arrives, without keeping it in memory or on disk. */
  async upload(req: Request, query: object): Promise<unknown> {
    const type = req.header('Content-Type') ?? '';
    if (!type.startsWith('multipart/form-data')) throw new ProblemException(415, 'UNSUPPORTED_CONTENT', 'Send the file as multipart/form-data');
    const length = Number(req.header('Content-Length'));
    if (!Number.isInteger(length) || length <= 0) throw new ProblemException(411, 'LENGTH_REQUIRED', 'Content-Length is required');
    if (length > this.config.maxUploadBytes + MULTIPART_OVERHEAD) throw new ProblemException(413, 'FILE_TOO_LARGE', 'The file exceeds the size limit');
    const response = await this.call(req, 'POST', req.path, {
      query, body: Readable.toWeb(req), duplex: 'half',
      headers: { 'Content-Type': type, 'Content-Length': String(length) }, signal: AbortSignal.timeout(this.config.backendTimeoutMs),
    });
    return response.json();
  }

  /** Relays a download or an event stream. When the browser leaves, the call to the backend ends too. */
  async stream(req: Request, res: Response, options: { query?: object; events?: boolean } = {}): Promise<void> {
    const abort = new AbortController();
    res.once('close', () => abort.abort());
    const response = await this.call(req, 'GET', req.path, {
      query: options.query, signal: abort.signal, headers: { Accept: options.events ? 'text/event-stream' : '*/*' },
    });
    res.status(response.status);
    for (const name of STREAM_HEADERS) {
      const value = response.headers.get(name);
      if (value) res.setHeader(name, value);
    }
    if (options.events) {
      res.setHeader('Cache-Control', 'no-cache, no-transform');
      res.setHeader('X-Accel-Buffering', 'no');
      res.flushHeaders();
    }
    if (!response.body) return void res.end();
    try {
      await pipeline(Readable.fromWeb(response.body), res);
    } catch {
      res.destroy(); // one of the sides left; the status line is already gone
    }
  }

  private async call(req: Request, method: string, path: string, options: CallOptions): Promise<globalThis.Response> {
    const url = new URL(this.config.backendUrl + path);
    if (url.pathname !== path) throw new ProblemException(404, 'NOT_FOUND', 'Not Found');
    for (const [name, value] of Object.entries(options.query ?? {})) if (value !== undefined) url.searchParams.set(name, String(value));
    const token = await this.tokens.accessToken(req);
    let response: globalThis.Response;
    try {
      response = await fetch(url, {
        method, body: options.body, signal: options.signal, redirect: 'error', ...(options.duplex ? { duplex: options.duplex } : {}),
        headers: { ...options.headers, Authorization: `Bearer ${token}`, [CORRELATION_HEADER]: correlationId() ?? '' },
      });
    } catch (error) {
      const timeout = (error as Error).name === 'TimeoutError';
      this.logger.error({ event: 'backend_unreachable', timeout });
      throw timeout ? new ProblemException(504, 'BACKEND_TIMEOUT', 'The service took too long to answer')
        : new ProblemException(502, 'BACKEND_UNAVAILABLE', 'The service is unavailable, try again in a moment');
    }
    if (!response.ok) throw await problem(response);
    return response;
  }
}

/** Keeps only the fields of the documented error contract. */
async function problem(response: globalThis.Response): Promise<ProblemException> {
  if (response.status === 401) return sessionExpired();
  const body = (await response.json().catch(() => ({}))) as { code?: unknown; detail?: unknown; errors?: unknown };
  return new BackendProblem(response.status, typeof body.code === 'string' ? body.code : 'BACKEND_ERROR',
    typeof body.detail === 'string' ? body.detail : 'The service refused the request', body.errors ? { errors: body.errors } : {});
}
