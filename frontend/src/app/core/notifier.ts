import { inject, Injectable } from '@angular/core';
import { MessageService } from 'primeng/api';
import { I18n } from './i18n';
import { Problem } from './models';

@Injectable({ providedIn: 'root' })
export class Notifier {
  private readonly messages = inject(MessageService);
  private readonly i18n = inject(I18n);

  success(key: string, params?: Record<string, unknown>): void { this.messages.add({ severity: 'success', summary: this.i18n.t(key, params), life: 4_000 }); }
  warn(key: string, params?: Record<string, unknown>): void { this.messages.add({ severity: 'warn', summary: this.i18n.t(key, params), life: 7_000 }); }

  problem(problem: Problem): void {
    const fields = problem.errors?.map((error) => error.field).join(', ');
    const detail = [fields && this.i18n.t('errors.fields', { fields }), problem.correlationId && this.i18n.t('errors.reference', { id: problem.correlationId })].filter(Boolean).join(' ');
    this.messages.add({ severity: 'error', summary: this.describe(problem.code), detail, life: 9_000 });
  }

  describe(code: string): string { return this.i18n.t(this.i18n.has(`errors.${code}`) ? `errors.${code}` : 'errors.UNKNOWN'); }
}
