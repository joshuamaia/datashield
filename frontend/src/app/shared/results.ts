import { Component, computed, inject, input } from '@angular/core';
import { I18n } from '../core/i18n';
import { Assessment, KReport, PreviewRow } from '../core/models';
import { Note, RiskScore, Tag } from './ui';

/** Explains a risk score: before and after, what each factor adds and what to do next. */
@Component({
  selector: 'app-risk-panel',
  imports: [RiskScore, Tag, Note],
  template: `
    @let r = risk();
    <div class="grid-2">
      <div class="score"><span class="muted small">{{ i18n.t('risk.initial') }}</span><app-risk [score]="r.initialScore" /></div>
      <div class="score"><span class="muted small">{{ i18n.t('risk.residual') }}</span><app-risk [score]="r.residualScore" /></div>
    </div>
    <div class="table-wrap" tabindex="0" role="region" [attr.aria-label]="i18n.t('risk.factors')">
      <table class="plain">
        <caption>{{ i18n.t('risk.factorsHint') }}</caption>
        <thead><tr><th scope="col">{{ i18n.t('risk.factor') }}</th><th scope="col" class="num">{{ i18n.t('risk.weight') }}</th><th scope="col">{{ i18n.t('risk.contribution') }}</th></tr></thead>
        <tbody>
          @for (f of r.factors; track f.factor) {
            <tr>
              <td>{{ i18n.t('RiskFactor.' + f.factor) }}</td><td class="num">{{ i18n.percent(f.weight, 0) }}</td>
              <td class="bars">
                <span class="bar" aria-hidden="true"><i class="before" [style.width.%]="share(f.initialPoints, f.weight)"></i><i class="after" [style.width.%]="share(f.residualPoints, f.weight)"></i></span>
                <span class="num">{{ i18n.number(f.initialPoints, 1) }} → {{ i18n.number(f.residualPoints, 1) }}</span>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>
    @if (r.recommendations.length) {
      <section class="stack-sm">
        <h3>{{ i18n.t('risk.recommendations') }}</h3>
        <ul class="plainlist">
          @for (x of r.recommendations; track $index) { <li><strong>{{ i18n.t('DataType.' + x.data.type) }}</strong>&ngsp;<app-tag kind="Level" [value]="x.data.level" />&ngsp;→ {{ i18n.t('Technique.' + x.technique) }}</li> }
        </ul>
      </section>
    }
    <app-note>{{ i18n.t('risk.notice') }}</app-note>`,
  host: { class: 'stack' },
  styles: `
    .score { display: flex; flex-direction: column; gap: 0.25rem; padding: 0.75rem 1rem; border: 1px solid var(--ds-border); border-radius: 8px; font-size: 1.4rem; }
    .bars { display: flex; align-items: center; gap: 0.75rem; }
    .bar { display: grid; gap: 2px; flex: 1; min-width: 5rem; }
    .bar i { display: block; height: 6px; border-radius: 0 4px 4px 0; min-width: 1px; }
    .before { background: var(--ds-series-2); } .after { background: var(--ds-series-1); }
    .plainlist { padding-left: 1.1rem; display: flex; flex-direction: column; gap: 0.35rem; font-size: 0.9rem; }`,
})
export class RiskPanel {
  protected readonly i18n = inject(I18n);
  readonly risk = input.required<Assessment>();
  protected share = (points: number, weight: number) => (weight ? points / weight : 0);
}

/** Values before and after the protection. Originals arrive already masked. */
@Component({
  selector: 'app-changes',
  imports: [],
  template: `
    <div class="table-wrap" tabindex="0" role="region" [attr.aria-label]="i18n.t('changes.title')">
      <table class="plain">
        <caption>{{ i18n.t('changes.caption') }}</caption>
        <thead><tr><th scope="col">{{ i18n.t('changes.location') }}</th><th scope="col">{{ i18n.t('changes.type') }}</th><th scope="col">{{ i18n.t('changes.original') }}</th><th scope="col">{{ i18n.t('changes.result') }}</th><th scope="col">{{ i18n.t('changes.technique') }}</th></tr></thead>
        <tbody>
          @for (row of rows(); track $index) {
            <tr>
              <td>{{ i18n.t('changes.at', { line: row.line, column: row.column }) }}@if (row.field) { <div class="muted">{{ row.field }}</div> }</td>
              <td>{{ i18n.t('DataType.' + row.type) }}</td><td><code>{{ row.original }}</code></td><td><code>{{ row.result || i18n.t('changes.removed') }}</code></td>
              <td>{{ i18n.t('Technique.' + row.technique) }}@if (row.policy) { <div class="muted">{{ row.policy }}</div> }</td>
            </tr>
          }
        </tbody>
      </table>
    </div>`,
})
export class Changes {
  protected readonly i18n = inject(I18n);
  readonly rows = input.required<PreviewRow[]>();
}

/** k-anonymity of a data set before and after its transformation. */
@Component({
  selector: 'app-k',
  imports: [Note],
  template: `
    <div class="table-wrap">
      <table class="plain">
        <thead><tr><th scope="col">{{ i18n.t('k.measure') }}</th><th scope="col" class="num">{{ i18n.t('k.before') }}</th><th scope="col" class="num">{{ i18n.t('k.after') }}</th></tr></thead>
        <tbody>@for (row of rows(); track row.key) { <tr><th scope="row">{{ i18n.t('k.' + row.key) }}</th><td class="num">{{ row.before }}</td><td class="num">{{ row.after }}</td></tr> }</tbody>
      </table>
    </div>
    <p [class]="after().satisfied ? 'tag ok' : 'tag warn'" role="status"><i class="pi" [class]="after().satisfied ? 'pi-check' : 'pi-exclamation-triangle'" aria-hidden="true"></i>{{ i18n.t(after().satisfied ? 'k.satisfied' : 'k.missed', { k: after().k, target: after().targetK }) }}</p>
    <app-note warn>{{ i18n.t('k.notice') }}</app-note>`,
  host: { class: 'stack-sm' },
})
export class KComparison {
  protected readonly i18n = inject(I18n);
  readonly before = input.required<KReport>();
  readonly after = input.required<KReport>();
  protected readonly rows = computed(() => {
    const line = (key: string, show: (r: KReport) => string) => ({ key, before: show(this.before()), after: show(this.after()) });
    return [line('k', (r) => String(r.k)), line('classes', (r) => this.i18n.number(r.classes)), line('unique', (r) => this.i18n.number(r.uniqueRecords)),
      line('atRisk', (r) => `${r.recordsAtRisk} / ${r.records}`), line('maxRisk', (r) => this.i18n.percent(r.maxRisk)), line('averageRisk', (r) => this.i18n.percent(r.averageRisk))];
  });
}
