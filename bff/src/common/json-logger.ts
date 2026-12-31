import type { LoggerService } from '@nestjs/common';
import { correlationId } from './correlation.js';

/** One JSON object per line. Callers log fields, never request bodies, headers or tokens. */
export class JsonLogger implements LoggerService {
  log = (message: unknown, context?: string) => this.write('info', message, context);
  warn = (message: unknown, context?: string) => this.write('warn', message, context);
  error = (message: unknown, _stack?: string, context?: string) => this.write('error', message, context);

  private write(level: string, message: unknown, context?: string): void {
    const fields = typeof message === 'object' && message !== null ? message : { message: String(message) };
    process.stdout.write(JSON.stringify({ '@timestamp': new Date().toISOString(), level, logger: context, correlationId: correlationId(), ...fields }) + '\n');
  }
}
