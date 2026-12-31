import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { Paginator, PaginatorState } from 'primeng/paginator';
import { Select } from 'primeng/select';
import { Api } from '../core/api';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { Analysis, ComplianceAssessment, Page as PageOf, Report } from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { Empty, Loading, Note, Page } from '../shared/ui';

@Component({
  selector: 'app-reports',
  imports: [Page, ReactiveFormsModule, EnumSelect, ButtonDirective, Select, Paginator, Note, Empty, Loading],
  template: `
    <app-page [heading]="t('reports.title')" [subtitle]="t('reports.subtitle')">
      <form class="card stack" [formGroup]="form" (ngSubmit)="create()">
        <div class="form">
          <app-enum kind="ReportType" [values]="types()" [label]="t('reports.type')" formControlName="type" [hint]="t('ReportTypeText.' + type())" />
          <app-enum kind="ReportFormat" [values]="['PDF', 'CSV', 'JSON']" [label]="t('scanner.format')" formControlName="format" />
          @if (type() === 'ANALYSIS' || type() === 'COMPARISON') { <div class="field"><label id="analysis-label" for="analysis">{{ t('reports.analysis') }}</label><p-select inputId="analysis" ariaLabelledBy="analysis-label" [options]="analyses()" optionLabel="label" optionValue="value" formControlName="analysisId" appendTo="body" [emptyMessage]="t('scanner.noHistory')" [fluid]="true" /></div> }
          @if (type() === 'COMPARISON') { <div class="field"><label id="other-label" for="other">{{ t('reports.other') }}</label><p-select inputId="other" ariaLabelledBy="other-label" [options]="analyses()" optionLabel="label" optionValue="value" formControlName="otherAnalysisId" appendTo="body" [emptyMessage]="t('scanner.noHistory')" [fluid]="true" /></div> }
          @if (type() === 'COMPLIANCE') { <div class="field"><label id="assessment-label" for="assessment">{{ t('reports.assessment') }}</label><p-select inputId="assessment" ariaLabelledBy="assessment-label" [options]="assessments()" optionLabel="label" optionValue="value" formControlName="assessmentId" appendTo="body" [emptyMessage]="t('compliance.noHistory')" [fluid]="true" /></div> }
        </div>
        <div class="row"><button pButton type="submit" [disabled]="!ready()" [loading]="creating.loading()"><i class="pi pi-file" aria-hidden="true"></i>{{ t('reports.create') }}</button></div>
        <app-note>{{ t('reports.notice') }}</app-note>
      </form>
      <section class="card stack-sm">
        <h2>{{ t('reports.list') }}</h2>
        @if (list.value(); as l) {
          @if (l.items.length) {
            <div class="table-wrap"><table class="plain"><thead><tr><th scope="col">{{ t('common.when') }}</th><th scope="col">{{ t('reports.name') }}</th><th scope="col">{{ t('reports.type') }}</th><th scope="col">{{ t('scanner.format') }}</th><th scope="col"><span class="sr-only">{{ t('common.actions') }}</span></th></tr></thead>
              <tbody>@for (r of l.items; track r.id) { <tr><td>{{ i18n.date(r.createdAt) }}</td><td>{{ r.title }}</td><td>{{ t('ReportType.' + r.type) }}</td><td>{{ r.format }}</td><td><button pButton type="button" size="small" [text]="true" (click)="download(r)"><i class="pi pi-download" aria-hidden="true"></i>{{ t('common.download') }}</button></td></tr> }</tbody></table></div>
            <p-paginator [first]="page().page * page().size" [rows]="page().size" [totalRecords]="l.total" (onPageChange)="turn($event)" />
          } @else { <app-empty icon="pi-file" [text]="t('reports.empty')" /> }
        } @else { <app-loading /> }
      </section>
    </app-page>`,
})
export class ReportsPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  private readonly auth = inject(Auth);
  private readonly api = inject(Api);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly types = computed(() => (this.auth.analyst() ? ['CONSOLIDATED', 'ANALYSIS', 'COMPARISON', 'COMPLIANCE'] : ['CONSOLIDATED', 'COMPLIANCE']));
  private readonly choice = this.fb.control<string | null>(null);
  protected readonly form = this.fb.group({ type: 'CONSOLIDATED', format: 'PDF', analysisId: this.choice, otherAnalysisId: this.fb.control<string | null>(null), assessmentId: this.fb.control<string | null>(null) });
  private readonly value = toSignal(this.form.valueChanges, { initialValue: this.form.value });
  protected readonly type = computed(() => this.value().type ?? 'CONSOLIDATED');
  protected readonly ready = computed(() => {
    const { analysisId, otherAnalysisId, assessmentId } = this.value();
    switch (this.type()) {
      case 'ANALYSIS': return !!analysisId;
      case 'COMPARISON': return !!analysisId && !!otherAnalysisId && analysisId !== otherAnalysisId;
      case 'COMPLIANCE': return !!assessmentId;
      default: return true;
    }
  });
  private readonly scans = task<PageOf<Analysis>>();
  private readonly compliance = task<PageOf<ComplianceAssessment>>();
  protected readonly analyses = computed(() => (this.scans.value()?.items ?? []).map((a) => ({ value: a.id, label: `${this.i18n.date(a.createdAt)} · ${a.label || this.t('Source.' + a.source)}` })));
  protected readonly assessments = computed(() => (this.compliance.value()?.items ?? []).map((a) => ({ value: a.id, label: `${this.i18n.date(a.createdAt)} · ${a.score}%` })));
  protected readonly creating = task<Report>();
  protected readonly page = signal({ page: 0, size: 10 });
  protected readonly list = task<PageOf<Report>>();

  constructor() {
    if (this.auth.analyst()) this.scans.run(this.api.scans({ page: 0, size: 100 }));
    this.compliance.run(this.api.assessments({ page: 0, size: 100 }));
    effect(() => { this.page(); untracked(() => this.load()); });
  }

  private load(): void { this.list.run(this.api.reports(this.page())); }

  protected create(): void {
    const { type, format, analysisId, otherAnalysisId, assessmentId } = this.form.getRawValue();
    const parameters = type === 'ANALYSIS' ? { analysisId } : type === 'COMPARISON' ? { analysisId, otherAnalysisId } : type === 'COMPLIANCE' ? { assessmentId } : {};
    this.creating.run(this.api.createReport({ type, format, english: this.i18n.lang() === 'en', ...(parameters as Record<string, string>) }), (report) => {
      this.notifier.success('reports.created');
      this.load();
      this.download(report);
    });
  }

  protected download(report: Report): void { this.api.downloadReport(report.id).subscribe(); }
  protected turn(event: PaginatorState): void { this.page.set({ page: event.page ?? 0, size: event.rows ?? 10 }); }
}
