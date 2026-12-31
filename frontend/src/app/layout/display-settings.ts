import { Component, computed, inject } from '@angular/core';
import { ButtonDirective } from 'primeng/button';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { PreferenceStore } from '../core/preferences';

@Component({
  selector: 'app-display-settings',
  imports: [ButtonDirective],
  template: `
    <button pButton type="button" [text]="true" [attr.lang]="other().lang" [attr.aria-label]="other().label" (click)="store.change({ language: other().value }, !!auth.user())">{{ other().short }}</button>
    <button pButton type="button" [text]="true" [attr.aria-label]="t(store.dark() ? 'nav.light' : 'nav.dark')" [attr.title]="t(store.dark() ? 'nav.light' : 'nav.dark')" (click)="store.change({ theme: store.dark() ? 'LIGHT' : 'DARK' }, !!auth.user())">
      <i class="pi" [class]="store.dark() ? 'pi-sun' : 'pi-moon'" aria-hidden="true"></i>
    </button>`,
  styles: `:host { display: flex; }`,
})
export class DisplaySettings {
  private readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly auth = inject(Auth);
  protected readonly store = inject(PreferenceStore);
  protected readonly other = computed(() => this.i18n.lang() === 'en'
    ? { value: 'PT_BR' as const, lang: 'pt-BR', short: 'PT', label: 'PT: mudar para português' }
    : { value: 'EN_US' as const, lang: 'en', short: 'EN', label: 'EN: switch to English' });
}
