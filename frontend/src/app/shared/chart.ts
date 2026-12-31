import { Component, computed, DestroyRef, effect, ElementRef, inject, input, signal, viewChild } from '@angular/core';
import { BarController, BarElement, CategoryScale, Chart as ChartJs, ChartDataset, LinearScale, LineController, LineElement, PointElement, Tooltip } from 'chart.js';
import { ButtonDirective } from 'primeng/button';
import { I18n } from '../core/i18n';
import { PreferenceStore } from '../core/preferences';

ChartJs.register(BarController, BarElement, LineController, LineElement, PointElement, CategoryScale, LinearScale, Tooltip);

export interface Series { name: string; color: 1 | 2; values: (number | null)[] }

/** Bar or line chart with one axis, a legend for two series and the same data as a table. */
@Component({
  selector: 'app-chart',
  imports: [ButtonDirective],
  template: `
    <div class="row between">
      <h2>{{ heading() }}</h2>
      <button pButton type="button" size="small" [text]="true" [attr.aria-pressed]="table()" (click)="table.set(!table())">
        <i class="pi" [class]="table() ? 'pi-chart-bar' : 'pi-table'" aria-hidden="true"></i>{{ i18n.t(table() ? 'common.showChart' : 'common.showTable') }}
      </button>
    </div>
    @if (series().length > 1) {
      <ul class="legend small">@for (s of series(); track s.name) { <li><span class="key" [style.background]="'var(--ds-series-' + s.color + ')'"></span>{{ s.name }}</li> }</ul>
    }
    @if (table()) {
      <div class="table-wrap" tabindex="0" role="region" [attr.aria-label]="heading()">
        <table class="plain">
          <thead><tr><th scope="col">{{ axis() }}</th>@for (s of series(); track s.name) { <th scope="col" class="num">{{ s.name }}</th> }</tr></thead>
          <tbody>@for (label of labels(); track $index; let i = $index) { <tr><td>{{ label }}</td>@for (s of series(); track s.name) { <td class="num">{{ i18n.number(s.values[i], 1) }}</td> }</tr> }</tbody>
        </table>
      </div>
    } @else {
      <div class="plot" [style.height.px]="height()"><canvas #canvas role="img" [attr.aria-label]="description()"></canvas></div>
    }`,
  styles: `
    :host { display: flex; flex-direction: column; gap: 0.75rem; }
    .plot { position: relative; }
    .legend { display: flex; flex-wrap: wrap; gap: 0.25rem 1rem; padding: 0; list-style: none; }
    .legend li { display: flex; align-items: center; gap: 0.4rem; }
    .key { width: 0.8rem; height: 0.8rem; border-radius: 3px; }`,
})
export class Chart {
  protected readonly i18n = inject(I18n);
  private readonly preferences = inject(PreferenceStore);
  readonly kind = input<'line' | 'column' | 'bar'>('bar');
  readonly heading = input.required<string>();
  /** What the labels are, used as the first column of the table. */
  readonly axis = input.required<string>();
  readonly labels = input.required<string[]>();
  readonly series = input.required<Series[]>();
  readonly max = input<number>();
  protected readonly table = signal(false);
  protected readonly height = computed(() => (this.kind() === 'bar' ? Math.max(120, 34 * this.labels().length + 40) : 240));
  protected readonly description = computed(() => `${this.heading()}. ${this.i18n.t('common.chartHint')}`);
  private readonly canvas = viewChild<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?: ChartJs;

  constructor() {
    effect(() => {
      const canvas = this.canvas()?.nativeElement;
      this.preferences.dark(); // colours are read again when the theme changes
      this.chart?.destroy();
      this.chart = canvas ? this.draw(canvas) : undefined;
    });
    inject(DestroyRef).onDestroy(() => this.chart?.destroy());
  }

  private draw(canvas: HTMLCanvasElement): ChartJs {
    const css = getComputedStyle(document.documentElement);
    const color = (name: string) => css.getPropertyValue(`--ds-${name}`).trim();
    const line = this.kind() === 'line';
    const horizontal = this.kind() === 'bar';
    const datasets = this.series().map((s): ChartDataset => {
      const fill = color(`series-${s.color}`);
      const base = { label: s.name, data: s.values, backgroundColor: fill };
      return line
        ? { ...base, type: 'line', borderColor: fill, borderWidth: 2, borderJoinStyle: 'round', spanGaps: true, pointRadius: 4, pointHoverRadius: 6, pointBorderWidth: 2, pointBorderColor: color('surface') }
        : { ...base, type: 'bar', maxBarThickness: 22, borderRadius: 4, borderSkipped: 'start' };
    });
    const value = { beginAtZero: true, max: this.max(), grid: { color: color('grid') }, border: { display: false }, ticks: { color: color('muted'), precision: 0, maxTicksLimit: 6 } };
    const category = { grid: { display: false }, border: { color: color('border') }, ticks: { color: color('muted'), autoSkip: !horizontal, maxRotation: 0 } };
    return new ChartJs(canvas, {
      type: line ? 'line' : 'bar',
      data: { labels: this.labels(), datasets },
      options: {
        indexAxis: horizontal ? 'y' : 'x', responsive: true, maintainAspectRatio: false, animation: false,
        interaction: { mode: 'index', intersect: false, axis: horizontal ? 'y' : 'x' },
        plugins: { legend: { display: false } },
        scales: horizontal ? { x: value, y: category } : { x: category, y: value },
      },
    });
  }
}
