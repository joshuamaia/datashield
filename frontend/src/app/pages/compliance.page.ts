import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ButtonDirective } from 'primeng/button';
import { Dialog } from 'primeng/dialog';
import { Textarea } from 'primeng/textarea';
import { ToggleSwitch } from 'primeng/toggleswitch';
import { Api } from '../core/api';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { ComplianceAssessment, Control, CONTROL_STATUS, ControlStatus, Page as PageOf, Report } from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { NAVIGATION } from '../layout/navigation';
import { EnumSelect } from '../shared/enum-select';
import { Empty, Loading, Note, Page, Tag } from '../shared/ui';

const PRINCIPLES = ['PURPOSE', 'NECESSITY', 'MINIMIZATION', 'SECURITY', 'PREVENTION', 'RETENTION', 'TRANSPARENCY', 'ACCOUNTABILITY', 'DATA_SUBJECT_RIGHTS', 'PRIVACY_BY_DESIGN'];
/** Screen that gives evidence for each control. */
const FEATURES: Record<string, string> = { files: 'files', scanner: 'scanner', policies: 'policies', classification: 'classification', crypto: 'cryptography', audit: 'audit', masking: 'masking', anonymization: 'anonymization', risk: 'risk', reports: 'reports', compliance: 'compliance', dashboard: 'dashboard', playground: 'playground', hashing: 'hashing' };

@Component({
  selector: 'app-compliance',
  imports: [Page, ReactiveFormsModule, RouterLink, EnumSelect, ButtonDirective, Dialog, Textarea, ToggleSwitch, Note, Empty, Loading, Tag],
  template: `
    <app-page [heading]="t('compliance.title')" [subtitle]="t('compliance.subtitle')">
      <div actions>@if (auth.analyst()) { <button pButton type="button" [loading]="assessing.loading()" (click)="assess()"><i class="pi pi-check-square" aria-hidden="true"></i>{{ t('compliance.assess') }}</button> }</div>
      <app-note warn>{{ t('compliance.notice') }}</app-note>
      @if (assessing.value(); as a) {
        <section class="card stack-sm" aria-live="polite"><h2>{{ t('compliance.last', { score: a.score, gaps: a.gaps }) }}</h2><p class="muted small">{{ t('compliance.scoreText') }}</p>
          <ul>@for (r of gaps(); track r.code) { <li><strong>{{ r.code }}</strong> {{ i18n.text(r.title) }}: {{ i18n.text(r.recommendation) }}</li> } @empty { <li>{{ t('compliance.noGaps') }}</li> }</ul></section>
      }
      @if (controls.value()) {
        @for (group of groups(); track group.principle) {
          <section class="card stack-sm">
            <h2>{{ t('Principle.' + group.principle) }}</h2><p class="muted small">{{ t('PrincipleText.' + group.principle) }}</p>
            @for (c of group.controls; track c.code) {
              <article class="control" [class.off]="!c.enabled">
                <div class="grow stack-sm">
                  <div class="row"><h3>{{ c.code }} · {{ i18n.text(c.title) }}</h3><app-tag kind="ControlStatus" [value]="c.status" /><span class="tag">{{ t(c.automatic ? 'compliance.automatic' : 'compliance.declared') }}</span>@if (!c.enabled) { <span class="tag">{{ t('compliance.disabled') }}</span> }</div>
                  <p class="small">{{ i18n.text(c.description) }}</p>
                  @if (c.evidence) { <p class="small"><strong>{{ t('compliance.evidence') }}:</strong> {{ c.evidence }}</p> }
                  @if (c.status !== 'IMPLEMENTED' && c.status !== 'NOT_APPLICABLE') { <p class="small"><strong>{{ t('scanner.recommendation') }}:</strong> {{ i18n.text(c.recommendation) }}</p> }
                  <p class="small muted">{{ c.references }}@if (link(c.feature); as path) { · <a [routerLink]="'/' + path">{{ t('compliance.related', { name: t(linkKey(path)) }) }}</a> }</p>
                </div>
                @if (auth.analyst()) { <button pButton type="button" size="small" [outlined]="true" [attr.aria-label]="t('common.edit') + ' ' + c.code" (click)="edit(c)">{{ t('common.edit') }}</button> }
              </article>
            }
          </section>
        }
      } @else { <div class="card"><app-loading [rows]="8" /></div> }
      <section class="card stack-sm">
        <h2>{{ t('compliance.history') }}</h2>
        @if (history.value(); as h) {
          @if (h.items.length) {
            <div class="table-wrap"><table class="plain"><thead><tr><th scope="col">{{ t('common.when') }}</th><th scope="col" class="num">{{ t('compliance.score') }}</th><th scope="col" class="num">{{ t('compliance.gaps') }}</th><th scope="col"><span class="sr-only">{{ t('common.actions') }}</span></th></tr></thead>
              <tbody>@for (a of h.items; track a.id) { <tr><td>{{ i18n.date(a.createdAt) }}</td><td class="num">{{ a.score }}%</td><td class="num">{{ a.gaps }}</td><td>@if (auth.hasAny('ADMIN', 'SECURITY_ANALYST', 'AUDITOR')) { <button pButton type="button" size="small" [text]="true" (click)="report(a)"><i class="pi pi-download" aria-hidden="true"></i>{{ t('compliance.report') }}</button> }</td></tr> }</tbody></table></div>
          } @else { <app-empty [text]="t('compliance.noHistory')" /> }
        }
      </section>
      <p-dialog [visible]="!!editing()" (visibleChange)="editing.set(undefined)" [modal]="true" [draggable]="false" [header]="editing()?.code + ' · ' + i18n.text(editing()?.title)" [style]="{ width: 'min(34rem, 96vw)' }">
        <form class="stack" [formGroup]="form" (ngSubmit)="save()">
          <div class="check"><p-toggleswitch inputId="control-enabled" formControlName="enabled" /><label for="control-enabled">{{ t('compliance.enabled') }}</label></div>
          @if (editing()?.automatic) { <app-note>{{ t('compliance.automaticText') }}</app-note> } @else {
            <app-enum kind="ControlStatus" [values]="statuses" [label]="t('common.status')" formControlName="status" />
            <div class="field"><label for="evidence">{{ t('compliance.evidence') }}</label><textarea pTextarea id="evidence" rows="4" formControlName="evidence" maxlength="2000"></textarea><span class="hint">{{ t('compliance.evidenceText') }}</span></div>
          }
          <div class="row"><button pButton type="submit" [loading]="saving.loading()">{{ t('common.save') }}</button><button pButton type="button" [text]="true" (click)="editing.set(undefined)">{{ t('common.cancel') }}</button></div>
        </form>
      </p-dialog>
    </app-page>`,
  styles: `.control { display: flex; flex-wrap: wrap; gap: 0.75rem; padding: 0.9rem 0; border-top: 1px solid var(--ds-border); align-items: flex-start; } .off h3 { color: var(--ds-muted); } ul { padding-left: 1.2rem; }`,
})
export class CompliancePage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly auth = inject(Auth);
  private readonly api = inject(Api);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly statuses = CONTROL_STATUS;
  protected readonly controls = task<Control[]>();
  protected readonly groups = computed(() => PRINCIPLES.map((principle) => ({ principle, controls: (this.controls.value() ?? []).filter((c) => c.principle === principle) })).filter((g) => g.controls.length));
  protected readonly assessing = task<ComplianceAssessment>();
  protected readonly gaps = computed(() => this.assessing.value()?.results.filter((r) => r.gap) ?? []);
  protected readonly history = task<PageOf<ComplianceAssessment>>();
  protected readonly editing = signal<Control | undefined>(undefined);
  protected readonly saving = task<Control>();
  protected readonly form = this.fb.group({ enabled: true, status: this.fb.control<ControlStatus>('NOT_ASSESSED'), evidence: '' });

  constructor() { this.load(); }

  private load(): void {
    this.controls.run(this.api.controls());
    this.history.run(this.api.assessments({ page: 0, size: 20 }));
  }

  protected link(feature: string): string | undefined {
    const path = FEATURES[feature];
    const item = NAVIGATION.flatMap((g) => g.items).find((i) => i.path === path);
    return item && this.auth.hasAny(...(item.roles ?? [])) ? path : undefined;
  }
  protected linkKey(path: string): string { return NAVIGATION.flatMap((g) => g.items).find((i) => i.path === path)!.key; }

  protected assess(): void { this.assessing.run(this.api.assessCompliance(), () => this.load()); }

  protected edit(control: Control): void {
    this.editing.set(control);
    this.form.reset({ enabled: control.enabled, status: control.status, evidence: control.evidence ?? '' });
  }

  protected save(): void {
    const control = this.editing()!;
    const { enabled, status, evidence } = this.form.getRawValue();
    this.saving.run(this.api.saveControl(control.code, control.automatic ? { enabled } : { enabled, status, evidence: evidence || undefined }), () => {
      this.notifier.success('common.saved');
      this.editing.set(undefined);
      this.controls.run(this.api.controls());
    });
  }

  private readonly reporting = task<Report>();
  protected report(a: ComplianceAssessment): void {
    this.reporting.run(this.api.createReport({ type: 'COMPLIANCE', format: 'PDF', english: this.i18n.lang() === 'en', assessmentId: a.id }), (report) => this.api.downloadReport(report.id).subscribe());
  }
}
