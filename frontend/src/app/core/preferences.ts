import { inject, Injectable, signal } from '@angular/core';
import { Api } from './api';
import { I18n, Lang } from './i18n';
import { Preferences } from './models';

const KEY = 'datashield.preferences';
const DEFAULTS: Preferences = { theme: 'SYSTEM', language: 'PT_BR' };

/** Theme and language. Kept in the browser for the page before the login, and in the account afterwards. */
@Injectable({ providedIn: 'root' })
export class PreferenceStore {
  private readonly api = inject(Api);
  private readonly i18n = inject(I18n);
  private readonly system = matchMedia('(prefers-color-scheme: dark)');
  readonly current = signal<Preferences>(this.stored());
  readonly dark = signal(false);

  async start(): Promise<void> {
    this.system.addEventListener('change', () => this.applyTheme());
    await this.apply(this.current());
  }

  /** Follows the account once somebody signs in. An account without choices keeps the ones made here. */
  sync(): void { this.api.preferences().subscribe({ next: (saved) => { if (saved) void this.apply(saved); }, error: () => undefined }); }

  change(change: Partial<Preferences>, signedIn: boolean): void {
    const next = { ...this.current(), ...change };
    void this.apply(next);
    if (signedIn) this.api.savePreferences(next).subscribe({ error: () => undefined });
  }

  private async apply(preferences: Preferences): Promise<void> {
    this.current.set(preferences);
    localStorage.setItem(KEY, JSON.stringify(preferences));
    this.applyTheme();
    const lang: Lang = preferences.language === 'EN_US' ? 'en' : 'pt-BR';
    await this.i18n.use(lang);
  }

  private applyTheme(): void {
    const { theme } = this.current();
    const dark = theme === 'DARK' || (theme === 'SYSTEM' && this.system.matches);
    document.documentElement.classList.toggle('dark', dark);
    this.dark.set(dark);
  }

  private stored(): Preferences {
    try {
      const saved = JSON.parse(localStorage.getItem(KEY) ?? 'null') as Partial<Preferences> | null;
      return saved ? { ...DEFAULTS, ...saved } : { ...DEFAULTS, language: navigator.language.startsWith('pt') ? 'PT_BR' : 'EN_US' };
    } catch {
      return DEFAULTS;
    }
  }
}
