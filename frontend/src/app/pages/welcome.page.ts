import { Component, computed, inject, input } from '@angular/core';
import { ButtonDirective } from 'primeng/button';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { DisplaySettings } from '../layout/display-settings';
import { Note } from '../shared/ui';

@Component({
  selector: 'app-welcome',
  imports: [ButtonDirective, DisplaySettings, Note],
  template: `
    <header class="row between"><span class="brand"><img src="favicon.svg" alt="" width="32" height="32"> DataShield</span><app-display-settings /></header>
    <main class="stack">
      <div class="stack-sm">
        <h1>{{ t('welcome.heading') }}</h1>
        <p class="muted lead">{{ t('welcome.lead') }}</p>
      </div>
      @if (problem(); as code) { <app-note warn role="alert">{{ t('welcome.errors.' + code) }}</app-note> }
      <div class="row"><a pButton [href]="login()"><i class="pi pi-sign-in" aria-hidden="true"></i>{{ t('welcome.login') }}</a></div>
      <ul class="grid-2 steps">
        @for (step of steps; track step.key) { <li class="card"><i class="pi" [class]="step.icon" aria-hidden="true"></i><div><h2>{{ t('welcome.' + step.key) }}</h2><p class="muted small">{{ t('welcome.' + step.key + 'Text') }}</p></div></li> }
      </ul>
      <p class="muted small">{{ t('welcome.local') }}</p>
    </main>`,
  styles: `
    :host { display: block; max-width: 60rem; margin: 0 auto; padding: 1rem 1.25rem 3rem; }
    .brand { display: flex; align-items: center; gap: 0.6rem; font-weight: 700; font-size: 1.2rem; }
    main { padding-top: clamp(1.5rem, 8vh, 5rem); }
    h1 { font-size: clamp(1.75rem, 5vw, 2.6rem); max-width: 22ch; text-wrap: balance; }
    .lead { font-size: 1.1rem; max-width: 60ch; }
    .steps { list-style: none; padding: 0; }
    .steps li { display: flex; gap: 1rem; } .steps .pi { font-size: 1.4rem; color: var(--ds-accent); }`,
})
export class WelcomePage {
  protected readonly t = inject(I18n).t;
  private readonly auth = inject(Auth);
  readonly returnTo = input<string>();
  /** Comes from the query string: ?error=login_failed. */
  readonly error = input<string>();
  protected readonly login = computed(() => this.auth.loginUrl(this.returnTo()));
  protected readonly problem = computed(() => ['login_failed', 'login_expired', 'provider_unavailable', 'session_expired'].find((code) => code === this.error()));
  protected readonly steps = [{ key: 'detect', icon: 'pi-search' }, { key: 'classify', icon: 'pi-tags' }, { key: 'protect', icon: 'pi-shield' }, { key: 'govern', icon: 'pi-check-square' }];
}
