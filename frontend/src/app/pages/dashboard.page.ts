import { Component, computed, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ButtonDirective } from 'primeng/button';
import { ToggleSwitch } from 'primeng/toggleswitch';
import { Api } from '../core/api';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { Count, Dashboard, LEVELS } from '../core/models';
import { task } from '../core/task';
import { Chart, Series } from '../shared/chart';
import { EnumSelect } from '../shared/enum-select';
import { Empty, LevelTag, Loading, Page, RiskScore, Tag } from '../shared/ui';

@Component({
  selector: 'app-dashboard',
  imports: [Page, Empty, Loading, Chart, EnumSelect, RiskScore, LevelTag, Tag, FormsModule, ToggleSwitch, ButtonDirective, RouterLink],
  templateUrl: './dashboard.page.html',
  styles: `
    .tile dt { font-size: 0.875rem; color: var(--ds-muted); }
    .tile dd { font-size: 1.75rem; font-weight: 650; line-height: 1.3; }
    .period { min-width: 11rem; }`,
})
export class DashboardPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly auth = inject(Auth);
  private readonly api = inject(Api);
  protected readonly days = signal('30');
  protected readonly everyone = signal(false);
  protected readonly data = task<Dashboard>();

  protected readonly tiles = computed(() => {
    const totals = this.data.value()?.totals;
    return totals ? [
      { key: 'analyses', value: totals.analyses }, { key: 'findings', value: totals.findings }, { key: 'confirmed', value: totals.confirmed },
      { key: 'protected', value: totals.protectedCount }, { key: 'records', value: totals.records },
    ] : [];
  });
  protected readonly types = computed(() => this.bars(this.data.value()?.byType ?? [], 'DataType'));
  protected readonly techniques = computed(() => this.bars(this.data.value()?.techniques ?? [], 'Technique'));
  protected readonly levels = computed(() => {
    const counts = new Map((this.data.value()?.byLevel ?? []).map((c) => [c.key, c.count]));
    return this.bars(LEVELS.map((key) => ({ key, count: counts.get(key) ?? 0 })), 'Level');
  });
  protected readonly dayLabels = computed(() => (this.data.value()?.timeline ?? []).map((day) => this.i18n.day(day.date)));
  protected readonly risk = computed<Series[]>(() => {
    const timeline = this.data.value()?.timeline ?? [];
    return [{ name: this.t('risk.initial'), color: 2, values: timeline.map((d) => d.initialRisk) }, { name: this.t('risk.residual'), color: 1, values: timeline.map((d) => d.residualRisk) }];
  });
  protected readonly volume = computed<Series[]>(() => [{ name: this.t('dashboard.findings'), color: 1, values: (this.data.value()?.timeline ?? []).map((d) => d.findings) }]);

  constructor() { effect(() => this.data.run(this.api.dashboard(Number(this.days()), this.everyone()))); }

  protected readonly round = Math.round;

  private bars(counts: Count[], kind: string): { labels: string[]; series: Series[] } {
    return { labels: counts.map((c) => this.t(`${kind}.${c.key}`)), series: [{ name: this.t('dashboard.occurrences'), color: 1, values: counts.map((c) => c.count) }] };
  }
}
