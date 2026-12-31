import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { FormArray, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { InputNumber } from 'primeng/inputnumber';
import { Paginator, PaginatorState } from 'primeng/paginator';
import { Api } from '../core/api';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { Assessment, DATA_TYPES, DataType, Exposure, EXPOSURES, Level, LEVELS, Page as PageOf, RiskModel, RiskRecord, Technique, TECHNIQUES } from '../core/models';
import { task } from '../core/task';
import { Chart, Series } from '../shared/chart';
import { EnumSelect } from '../shared/enum-select';
import { RiskPanel } from '../shared/results';
import { Empty, Loading, Page, RiskScore } from '../shared/ui';

@Component({
  selector: 'app-risk-page',
  imports: [Page, ReactiveFormsModule, EnumSelect, ButtonDirective, InputNumber, Paginator, Chart, RiskPanel, RiskScore, Empty, Loading],
  template: `
    <app-page [heading]="t('risk.title')" [subtitle]="t('risk.subtitle')">
      @if (auth.analyst()) {
        <form class="card stack" [formGroup]="form" (ngSubmit)="assess()">
          <h2>{{ t('risk.scenario') }}</h2>
          <div class="form">
            <div class="field"><label for="records">{{ t('risk.records') }}</label><p-inputnumber inputId="records" formControlName="records" [min]="0" [max]="1000000000" /></div>
            <app-enum kind="Exposure" [values]="exposures" [label]="t('scanner.exposure')" formControlName="exposure" />
          </div>
          <div class="table-wrap"><table class="plain">
            <thead><tr><th scope="col">{{ t('changes.type') }}</th><th scope="col">{{ t('scanner.level') }}</th><th scope="col">{{ t('dashboard.occurrences') }}</th><th scope="col">{{ t('risk.currentProtection') }}</th><th scope="col"><span class="sr-only">{{ t('common.actions') }}</span></th></tr></thead>
            <tbody formArrayName="data">
              @for (row of data.controls; track row; let i = $index) {
                <tr [formGroupName]="i">
                  <td style="min-width: 12rem"><app-enum kind="DataType" [values]="types" [label]="t('changes.type')" [hideLabel]="true" formControlName="type" /></td>
                  <td style="min-width: 11rem"><app-enum kind="Level" [values]="levels" [label]="t('scanner.level')" [hideLabel]="true" formControlName="level" /></td>
                  <td style="min-width: 9rem"><p-inputnumber formControlName="occurrences" [min]="1" [max]="100000000" [ariaLabel]="t('dashboard.occurrences')" [fluid]="true" /></td>
                  <td style="min-width: 13rem"><app-enum kind="Technique" [values]="techniques" [label]="t('risk.currentProtection')" [hideLabel]="true" formControlName="technique" /></td>
                  <td><button pButton type="button" size="small" [text]="true" severity="danger" [disabled]="data.length === 1" [attr.aria-label]="t('common.remove')" (click)="data.removeAt(i)"><i class="pi pi-trash" aria-hidden="true"></i></button></td>
                </tr>
              }
            </tbody>
          </table></div>
          <div class="row"><button pButton type="submit" [disabled]="form.invalid" [loading]="result.loading()"><i class="pi pi-gauge" aria-hidden="true"></i>{{ t('risk.assess') }}</button><button pButton type="button" [outlined]="true" (click)="add()">{{ t('common.addRow') }}</button></div>
        </form>
      }
      @if (shown(); as a) {
        <section class="card stack" aria-live="polite"><h2>{{ t('risk.result') }}</h2><app-risk-panel [risk]="a" />
          @if (a.impacts.length) { <app-chart [heading]="t('risk.impact')" [axis]="t('changes.technique')" [labels]="impacts().labels" [series]="impacts().series" [max]="100" /><p class="small muted">{{ t('risk.impactText', { score: a.residualScore }) }}</p> }
        </section>
      }
      <section class="card stack-sm">
        <h2>{{ t('risk.model') }}</h2><p class="muted">{{ t('risk.formula') }}</p>
        @if (model.value(); as m) {
          <div class="grid-2">
            @for (group of groups; track group.key) { <div class="table-wrap"><table class="plain"><caption>{{ t('risk.' + group.key) }}</caption><tbody>@for (e of entries(m[group.key]); track e[0]) { <tr><th scope="row">{{ t(group.kind + '.' + e[0]) }}</th><td class="num">{{ i18n.percent(e[1], 0) }}</td></tr> }</tbody></table></div> }
          </div>
          <p class="small muted">{{ t('risk.caps', { version: m.version, quantity: i18n.number(m.quantityCap), volume: i18n.number(m.volumeCap) }) }}</p>
        } @else { <app-loading /> }
      </section>
      <section class="card stack-sm">
        <h2>{{ t('risk.history') }}</h2>
        @if (history.value(); as h) {
          @if (h.items.length) {
            <div class="table-wrap"><table class="plain"><thead><tr><th scope="col">{{ t('common.when') }}</th><th scope="col">{{ t('scanner.exposure') }}</th><th scope="col">{{ t('risk.initial') }}</th><th scope="col">{{ t('risk.residual') }}</th><th scope="col"><span class="sr-only">{{ t('common.actions') }}</span></th></tr></thead>
              <tbody>@for (r of h.items; track r.id) { <tr><td>{{ i18n.date(r.createdAt) }}</td><td>{{ t('Exposure.' + r.exposure) }}</td><td><app-risk [score]="r.assessment.initialScore" /></td><td><app-risk [score]="r.assessment.residualScore" /></td><td><button pButton type="button" size="small" [text]="true" (click)="shown.set(r.assessment)">{{ t('common.open') }}</button></td></tr> }</tbody></table></div>
            <p-paginator [first]="page().page * page().size" [rows]="page().size" [totalRecords]="h.total" (onPageChange)="turn($event)" />
          } @else { <app-empty [text]="t('risk.noHistory')" /> }
        } @else { <app-loading /> }
      </section>
    </app-page>`,
})
export class RiskPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly auth = inject(Auth);
  private readonly api = inject(Api);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly types = DATA_TYPES;
  protected readonly levels = LEVELS;
  protected readonly techniques = TECHNIQUES;
  protected readonly exposures = EXPOSURES;
  protected readonly groups = [{ key: 'weights', kind: 'RiskFactor' }, { key: 'effectiveness', kind: 'Technique' }, { key: 'categories', kind: 'Category' }, { key: 'levels', kind: 'Level' }, { key: 'exposures', kind: 'Exposure' }] as const;
  protected readonly form = this.fb.group({
    records: [1000, [Validators.required, Validators.min(0)]], exposure: this.fb.control<Exposure>('PARTNER'),
    data: new FormArray([this.row('CPF', 'RESTRICTED', 'NONE'), this.row('EMAIL', 'CONFIDENTIAL', 'MASK_PARTIAL')]),
  });
  protected readonly result = task<RiskRecord>();
  protected readonly shown = signal<Assessment | undefined>(undefined);
  protected readonly impacts = computed<{ labels: string[]; series: Series[] }>(() => {
    const impacts = this.shown()?.impacts ?? [];
    return { labels: impacts.map((i) => this.t(`Technique.${i.technique}`)), series: [{ name: this.t('risk.residual'), color: 1, values: impacts.map((i) => i.score) }] };
  });
  protected readonly model = task<RiskModel>();
  protected readonly page = signal({ page: 0, size: 10 });
  protected readonly history = task<PageOf<RiskRecord>>();

  constructor() {
    this.model.run(this.api.riskModel());
    effect(() => { this.page(); untracked(() => this.load()); });
  }

  protected get data() { return this.form.controls.data; }
  protected entries(values: Record<string, number>) { return Object.entries(values).sort((a, b) => b[1] - a[1]); }
  private load(): void { this.history.run(this.api.risks(this.page())); }
  private row(type: DataType, level: Level, technique: Technique) { return this.fb.group({ type, level, occurrences: [1000, [Validators.required, Validators.min(1)]], technique }); }
  protected add(): void { this.data.push(this.row('PHONE', 'CONFIDENTIAL', 'NONE')); }
  protected assess(): void { this.result.run(this.api.assessRisk(this.form.getRawValue()), (saved) => { this.shown.set(saved.assessment); this.load(); }); }
  protected turn(event: PaginatorState): void { this.page.set({ page: event.page ?? 0, size: event.rows ?? 10 }); }
}
