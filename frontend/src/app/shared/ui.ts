import { booleanAttribute, Component, computed, inject, input } from '@angular/core';
import { ButtonDirective } from 'primeng/button';
import { I18n } from '../core/i18n';
import { Level, RiskLevel } from '../core/models';
import { Notifier } from '../core/notifier';

@Component({
  selector: 'app-page',
  template: `
    <header class="row between end">
      <div class="grow"><h1>{{ heading() }}</h1>@if (subtitle(); as text) { <p class="muted">{{ text }}</p> }</div>
      <div class="row"><ng-content select="[actions]" /></div>
    </header>
    <ng-content />`,
  host: { class: 'stack' },
})
export class Page {
  readonly heading = input.required<string>();
  readonly subtitle = input<string>();
}

type Tone = 'ok' | 'info' | 'warn' | 'serious' | 'bad' | '';

/** Every state has an icon and a word: colour never carries the meaning alone. */
const TONES: Record<string, [Tone, string]> = {
  LOW: ['ok', 'pi-check-circle'], MODERATE: ['warn', 'pi-info-circle'], HIGH: ['serious', 'pi-exclamation-triangle'], CRITICAL: ['bad', 'pi-times-circle'],
  PUBLIC: ['', 'pi-globe'], INTERNAL: ['info', 'pi-building'], CONFIDENTIAL: ['warn', 'pi-lock'], RESTRICTED: ['bad', 'pi-ban'],
  COMPLETED: ['ok', 'pi-check'], FAILED: ['bad', 'pi-times'], CANCELLED: ['', 'pi-stop'],
  ACTIVE: ['ok', 'pi-check'], INACTIVE: ['', 'pi-pause'], DRAFT: ['info', 'pi-pencil'],
  IMPLEMENTED: ['ok', 'pi-check'], PARTIAL: ['warn', 'pi-minus-circle'], NOT_IMPLEMENTED: ['bad', 'pi-times'], NOT_ASSESSED: ['', 'pi-question-circle'], NOT_APPLICABLE: ['', 'pi-minus'],
  SUCCESS: ['ok', 'pi-check'], FAILURE: ['bad', 'pi-times'], DENIED: ['serious', 'pi-ban'],
  GOOD: ['ok', 'pi-check-circle'], ACCEPTABLE: ['info', 'pi-check'], WEAK: ['warn', 'pi-exclamation-triangle'], EXCESSIVE: ['serious', 'pi-exclamation-circle'], UNPROTECTED: ['bad', 'pi-times-circle'],
};

/** State of an enumeration: `kind` is the translation group. */
@Component({
  selector: 'app-tag',
  template: `<span class="tag" [class]="tone()[0]"><i class="pi" [class]="tone()[1]" aria-hidden="true"></i>{{ i18n.t(kind() + '.' + value()) }}</span>`,
})
export class Tag {
  protected readonly i18n = inject(I18n);
  readonly kind = input.required<string>();
  readonly value = input.required<string>();
  protected readonly tone = computed(() => TONES[this.value()] ?? ['info', 'pi-spinner']);
}

@Component({ selector: 'app-level', imports: [Tag], template: `<app-tag kind="Level" [value]="value()" />` })
export class LevelTag { readonly value = input.required<Level>(); }

export const riskLevel = (score: number): RiskLevel => (score <= 25 ? 'LOW' : score <= 50 ? 'MODERATE' : score <= 75 ? 'HIGH' : 'CRITICAL');

@Component({
  selector: 'app-risk',
  imports: [Tag],
  template: `<span class="row" style="gap: 0.5rem; flex-wrap: nowrap"><strong class="num">{{ score() }}</strong><app-tag kind="RiskLevel" [value]="level()" /></span>`,
})
export class RiskScore {
  readonly score = input.required<number>();
  protected readonly level = computed(() => riskLevel(this.score()));
}

@Component({
  selector: 'app-note',
  template: `<i class="pi" [class]="warn() ? 'pi-exclamation-triangle' : 'pi-info-circle'" aria-hidden="true"></i><div><ng-content /></div>`,
  host: { role: 'note', '[class.warn]': 'warn()' },
  styles: `
    :host { display: flex; gap: 0.75rem; padding: 0.75rem 1rem; border-radius: 8px; font-size: 0.9rem; background: var(--ds-accent-soft); color: var(--ds-text); }
    :host(.warn) { background: var(--ds-warn-soft); }
    .pi { margin-top: 0.2rem; }`,
})
export class Note { readonly warn = input(false, { transform: booleanAttribute }); }

@Component({
  selector: 'app-empty',
  template: `<i class="pi" [class]="icon()" aria-hidden="true"></i><p>{{ text() }}</p><ng-content />`,
  styles: `:host { display: flex; flex-direction: column; align-items: center; gap: 0.75rem; padding: 2rem 1rem; text-align: center; color: var(--ds-muted); } .pi { font-size: 1.75rem; }`,
})
export class Empty {
  readonly icon = input('pi-inbox');
  readonly text = input.required<string>();
}

/** Placeholder shown while the first result arrives. */
@Component({
  selector: 'app-loading',
  template: `<span class="sr-only" role="status">{{ i18n.t('common.loading') }}</span>@for (line of lines(); track $index) { <div class="bone" aria-hidden="true"></div> }`,
  styles: `
    :host { display: flex; flex-direction: column; gap: 0.75rem; }
    .bone { height: 1.75rem; border-radius: 6px; background: linear-gradient(90deg, var(--ds-raised), var(--ds-border), var(--ds-raised)); background-size: 200% 100%; animation: slide 1.4s linear infinite; }
    @keyframes slide { to { background-position: -200% 0; } }`,
})
export class Loading {
  protected readonly i18n = inject(I18n);
  readonly rows = input(4);
  protected readonly lines = computed(() => Array.from({ length: this.rows() }));
}

@Component({
  selector: 'app-copy',
  imports: [ButtonDirective],
  template: `<button pButton type="button" size="small" [text]="true" (click)="copy()"><i class="pi pi-copy" aria-hidden="true"></i>{{ i18n.t('common.copy') }}</button>`,
})
export class Copy {
  protected readonly i18n = inject(I18n);
  private readonly notifier = inject(Notifier);
  readonly value = input.required<string>();

  protected async copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.value());
      this.notifier.success('common.copied');
    } catch { this.notifier.warn('common.copyFailed'); }
  }
}
