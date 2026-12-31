import { Component, effect, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { InputText } from 'primeng/inputtext';
import { Paginator, PaginatorState } from 'primeng/paginator';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { AuditEvent, AuditFilter, Page as PageOf, Verification } from '../core/models';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { Empty, Loading, Note, Page, Tag } from '../shared/ui';

const OPERATIONS = ['SESSION_LOGIN', 'SESSION_LOGOUT', 'ACCESS_DENIED', 'TEXT_SCANNED', 'TEXT_PROTECTED', 'FILE_PROTECTED', 'PROTECTED_FILE_DOWNLOADED', 'JOB_DELETED', 'ANALYSIS_DELETED', 'FINDING_RECLASSIFIED',
  'CLASSIFICATION_RULE_UPDATED', 'DETECTION_RULE_CREATED', 'DETECTION_RULE_UPDATED', 'DETECTION_RULE_DELETED', 'POLICY_CREATED', 'POLICY_UPDATED', 'POLICY_ACTIVE', 'POLICY_INACTIVE', 'POLICY_DUPLICATED', 'POLICY_IMPORTED', 'POLICIES_EXPORTED',
  'DATA_MASKED', 'DATA_ANONYMIZED', 'DATA_PSEUDONYMIZED', 'DATASET_ANONYMIZED', 'CRYPTO_KEY_GENERATED', 'CRYPTO_KEY_DISCARDED', 'TEXT_ENCRYPTED', 'TEXT_DECRYPTED', 'HASH_GENERATED', 'FILE_INTEGRITY_CHECKED',
  'RISK_ASSESSED', 'COMPLIANCE_CONTROL_UPDATED', 'COMPLIANCE_ASSESSED', 'REPORT_CREATED', 'REPORT_DOWNLOADED', 'AUDIT_EXPORTED', 'SCENARIO_EVALUATED'];

@Component({
  selector: 'app-audit',
  imports: [Page, ReactiveFormsModule, EnumSelect, ButtonDirective, InputText, Paginator, Note, Empty, Loading, Tag],
  template: `
    <app-page [heading]="t('audit.title')" [subtitle]="t('audit.subtitle')">
      <section class="card stack-sm">
        <div class="row between"><h2>{{ t('audit.integrity') }}</h2><button pButton type="button" [outlined]="true" [loading]="verification.loading()" (click)="verify()"><i class="pi pi-link" aria-hidden="true"></i>{{ t('audit.verify') }}</button></div>
        @if (verification.value(); as v) { <p role="status"><span class="tag" [class]="v.valid ? 'ok' : 'bad'"><i class="pi" [class]="v.valid ? 'pi-check' : 'pi-times'" aria-hidden="true"></i>{{ v.valid ? t('audit.valid', { count: i18n.number(v.eventsChecked) }) : t('audit.broken', { at: v.brokenAt, problem: t('ChainProblem.' + v.problem) }) }}</span></p> }
        <app-note>{{ t('audit.integrityText') }}</app-note>
      </section>
      <section class="card stack">
        <form class="form" [formGroup]="form" (ngSubmit)="search()">
          <div class="field"><label for="term">{{ t('common.search') }}</label><input pInputText id="term" type="search" formControlName="text" maxlength="100"></div>
          <app-enum kind="Operation" [values]="operations" [label]="t('audit.operation')" [clearable]="true" formControlName="operation" />
          <app-enum kind="Outcome" [values]="['SUCCESS', 'FAILURE', 'DENIED', 'CANCELLED']" [label]="t('audit.outcome')" [clearable]="true" formControlName="outcome" />
          <div class="field"><label for="from">{{ t('audit.from') }}</label><input pInputText id="from" type="datetime-local" formControlName="from"></div>
          <div class="field"><label for="to">{{ t('audit.to') }}</label><input pInputText id="to" type="datetime-local" formControlName="to"></div>
          <div class="row wide"><button pButton type="submit"><i class="pi pi-search" aria-hidden="true"></i>{{ t('common.search') }}</button><button pButton type="button" [text]="true" (click)="form.reset(); search()">{{ t('common.clear') }}</button><span class="grow"></span>
            <span class="small muted">{{ t('audit.export') }}</span>@for (format of ['CSV', 'PDF', 'JSON']; track format) { <button pButton type="button" size="small" [outlined]="true" (click)="export(format)">{{ format }}</button> }</div>
        </form>
        @if (events.value(); as e) {
          @if (e.items.length) {
            <div class="table-wrap" tabindex="0" role="region" [attr.aria-label]="t('audit.title')"><table class="plain">
              <thead><tr><th scope="col" class="num">#</th><th scope="col">{{ t('common.when') }}</th><th scope="col">{{ t('audit.user') }}</th><th scope="col">{{ t('audit.operation') }}</th><th scope="col">{{ t('audit.outcome') }}</th><th scope="col">{{ t('audit.details') }}</th><th scope="col">{{ t('audit.hash') }}</th></tr></thead>
              <tbody>
                @for (event of e.items; track event.id) {
                  <tr><td class="num">{{ event.sequence }}</td><td>{{ i18n.date(event.occurredAt) }}</td><td>{{ event.username }}</td><td>{{ operation(event.operation) }}</td><td><app-tag kind="Outcome" [value]="event.outcome" /></td>
                    <td>@if (event.occurrences !== null) { <div>{{ t('dashboard.occurrences') }}: {{ i18n.number(event.occurrences) }}</div> }@if (event.policyVersion) { <div>{{ t('policies.title') }}: {{ event.policyVersion }}</div> }@for (m of entries(event.metadata); track m[0]) { <div class="muted">{{ m[0] }}: {{ m[1] }}</div> }@if (event.correlationId) { <div class="muted mono">{{ event.correlationId }}</div> }</td>
                    <td><code [title]="event.hash">{{ event.hash.slice(0, 12) }}…</code></td></tr>
                }
              </tbody>
            </table></div>
            <p-paginator [first]="page().page * page().size" [rows]="page().size" [totalRecords]="e.total" [rowsPerPageOptions]="[20, 50, 100]" (onPageChange)="turn($event)" />
          } @else { <app-empty [text]="t('common.noMatches')" /> }
        } @else { <app-loading [rows]="8" /> }
      </section>
    </app-page>`,
})
export class AuditPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  private readonly api = inject(Api);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly operations = OPERATIONS;
  protected readonly form = this.fb.group({ text: '', operation: this.fb.control<string | null>(null), outcome: this.fb.control<string | null>(null), from: '', to: '' });
  private readonly filter = signal<AuditFilter>({});
  protected readonly page = signal({ page: 0, size: 20 });
  protected readonly events = task<PageOf<AuditEvent>>();
  protected readonly verification = task<Verification>();

  constructor() { effect(() => this.events.run(this.api.audit(this.filter(), this.page()))); }

  protected entries(metadata: Record<string, string>) { return Object.entries(metadata ?? {}); }
  protected operation(name: string): string { return this.i18n.has(`Operation.${name}`) ? this.t(`Operation.${name}`) : name; }

  protected search(): void {
    const { text, operation, outcome, from, to } = this.form.getRawValue();
    this.filter.set({
      ...(text.trim() ? { text: text.trim() } : {}), ...(operation ? { operation } : {}), ...(outcome ? { outcome } : {}),
      ...(from ? { from: new Date(from).toISOString() } : {}), ...(to ? { to: new Date(to).toISOString() } : {}),
    });
    this.page.update((p) => ({ ...p, page: 0 }));
  }

  protected verify(): void { this.verification.run(this.api.verifyAudit()); }
  protected export(format: string): void { this.api.exportAudit(this.filter(), format, this.i18n.lang() === 'en').subscribe(); }
  protected turn(event: PaginatorState): void { this.page.set({ page: event.page ?? 0, size: event.rows ?? 20 }); }
}
