import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ButtonDirective } from 'primeng/button';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { DataType, Evaluation, OpenedScenario, Technique } from '../core/models';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { KComparison, RiskPanel } from '../shared/results';
import { LevelTag, Loading, Note, Page, RiskScore, Tag } from '../shared/ui';

@Component({
  selector: 'app-scenario',
  imports: [Page, FormsModule, RouterLink, ButtonDirective, EnumSelect, KComparison, RiskPanel, LevelTag, Loading, Note, RiskScore, Tag],
  template: `
    @if (opened.value(); as o) {
      <app-page [heading]="i18n.text(o.scenario.title)" [subtitle]="i18n.text(o.scenario.context)">
        <div actions class="row"><button pButton type="button" [text]="true" (click)="restart()"><i class="pi pi-refresh" aria-hidden="true"></i>{{ t('playground.restart') }}</button><a pButton [text]="true" routerLink="/playground">{{ t('playground.all') }}</a></div>
        <section class="card stack-sm"><h2>{{ t('playground.objective') }}</h2><p>{{ i18n.text(o.scenario.objective) }}</p>
          <dl class="facts"><div><dt>{{ t('risk.initial') }}</dt><dd><app-risk [score]="o.risk.initialScore" /></dd></div><div><dt>{{ t('playground.goal') }}</dt><dd>{{ t('playground.upTo', { target: o.scenario.targetRisk }) }}</dd></div><div><dt>{{ t('files.purpose') }}</dt><dd>{{ t('Purpose.' + o.scenario.purpose) }}</dd></div><div><dt>{{ t('scanner.exposure') }}</dt><dd>{{ t('Exposure.' + o.scenario.exposure) }}</dd></div><div><dt>{{ t('playground.records') }}</dt><dd>{{ i18n.number(o.scenario.simulatedRecords) }}</dd></div></dl>
        </section>
        <section class="card stack-sm"><h2>{{ t('playground.data') }}</h2><p class="small muted">{{ t('playground.synthetic') }}</p><pre class="output" tabindex="0">{{ o.content }}</pre></section>
        <section class="card stack-sm">
          <h2>{{ t('playground.step1') }}</h2><p class="small muted">{{ t('playground.step1Text') }}</p>
          <div class="fields">@for (field of o.fields; track field) { <label class="check"><input type="checkbox" #box [checked]="fields().includes(field)" (change)="mark(field, box.checked)"> <code>{{ field }}</code>@if (result.value(); as r) { @if (r.identification.missed.includes(field)) { <span class="tag warn">{{ t('playground.missed') }}</span> } @else if (r.identification.unexpected.includes(field)) { <span class="tag">{{ t('playground.unexpected') }}</span> } @else if (r.identification.correct.includes(field)) { <span class="tag ok"><i class="pi pi-check" aria-hidden="true"></i>{{ t('playground.correct') }}</span> } }</label> }</div>
        </section>
        <section class="card stack-sm">
          <h2>{{ t('playground.step2') }}</h2><p class="small muted">{{ t('playground.step2Text') }}</p>
          <div class="table-wrap" tabindex="0" role="region" [attr.aria-label]="t('playground.step2')"><table class="plain">
            <thead><tr><th scope="col">{{ t('changes.type') }}</th><th scope="col">{{ t('scanner.level') }}</th><th scope="col" class="num">{{ t('dashboard.occurrences') }}</th><th scope="col">{{ t('playground.action') }}</th><th scope="col">{{ t('playground.feedback') }}</th></tr></thead>
            <tbody>@for (d of o.data; track d.type) { <tr><td><strong>{{ t('DataType.' + d.type) }}</strong>@if (o.scenario.mustKeep.includes(d.type)) { <div class="muted small">{{ t('playground.keep') }}</div> }</td><td><app-level [value]="d.level" /></td><td class="num">{{ i18n.number(d.occurrences) }}</td>
              <td style="min-width: 14rem"><app-enum kind="Technique" [values]="techniques()" [label]="t('DataType.' + d.type) + ': ' + t('playground.action')" [hideLabel]="true" [ngModel]="choices()[d.type] ?? 'NONE'" (ngModelChange)="choose(d.type, $event)" /></td>
              <td>@if (rating(d.type); as r) { <app-tag kind="Rating" [value]="r" /><div class="small muted">{{ t('RatingText.' + r) }}</div> } @else { – }</td></tr> }</tbody>
          </table></div>
          <div class="row"><button pButton type="button" [loading]="result.loading()" (click)="evaluate()"><i class="pi pi-play" aria-hidden="true"></i>{{ t('playground.evaluate') }}</button></div>
        </section>
        @if (result.value(); as r) {
          <section class="card stack" aria-live="polite">
            <h2>{{ t('playground.result') }}</h2>
            <p class="tag verdict" [class]="r.solved ? 'ok' : 'warn'" role="status"><i class="pi" [class]="r.solved ? 'pi-check-circle' : 'pi-info-circle'" aria-hidden="true"></i>{{ t(r.solved ? 'playground.solved' : 'playground.notSolved') }}</p>
            <ul class="small"><li>{{ t('playground.identified', { score: r.identification.score }) }}</li><li>{{ t(r.riskReached ? 'playground.riskReached' : 'playground.riskMissed', { score: r.risk.residualScore, target: o.scenario.targetRisk }) }}</li></ul>
            <app-risk-panel [risk]="r.risk" />
            @if (r.kBefore && r.kAfter) { <h3>{{ t('k.title') }}</h3><app-k [before]="r.kBefore" [after]="r.kAfter" /> }
            <h3>{{ t('playground.protectedData') }}</h3><pre class="output" tabindex="0">{{ r.output }}</pre>
            <app-note><strong>{{ t('playground.explanation') }}</strong> {{ i18n.text(o.scenario.explanation) }}</app-note>
          </section>
        }
      </app-page>
    } @else if (opened.loading()) { <div class="card"><app-loading [rows]="8" /></div> }`,
  styles: `.fields { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 16rem), 1fr)); gap: 0.6rem; } .verdict { font-size: 1rem; padding: 0.4rem 0.9rem; width: fit-content; white-space: normal; } ul { padding-left: 1.2rem; }`,
})
export class ScenarioPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  private readonly api = inject(Api);
  readonly id = input.required<string>();
  protected readonly opened = task<OpenedScenario>();
  protected readonly result = task<Evaluation>();
  protected readonly fields = signal<string[]>([]);
  protected readonly choices = signal<Partial<Record<DataType, Technique>>>({});
  protected readonly techniques = computed<Technique[]>(() => ['NONE', ...(this.opened.value()?.scenario.techniques ?? [])]);

  constructor() { effect(() => this.opened.run(this.api.openScenario(this.id()))); }

  protected mark(field: string, marked: boolean): void { this.fields.update((all) => (marked ? [...all, field] : all.filter((f) => f !== field))); }
  protected choose(type: DataType, technique: Technique): void { this.choices.update((all) => ({ ...all, [type]: technique })); }
  protected rating(type: DataType) { return this.result.value()?.feedback.find((f) => f.type === type)?.rating; }
  protected evaluate(): void { this.result.run(this.api.evaluate(this.id(), this.fields(), this.choices())); }

  protected restart(): void {
    this.fields.set([]);
    this.choices.set({});
    this.result.clear();
  }
}
