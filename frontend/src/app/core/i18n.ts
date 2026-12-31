import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { TranslocoLoader, TranslocoService } from '@jsverse/transloco';
import { PrimeNG } from 'primeng/config';
import { firstValueFrom } from 'rxjs';
import { LocalizedText } from './models';

export type Lang = 'pt-BR' | 'en';

@Injectable({ providedIn: 'root' })
export class TranslationLoader implements TranslocoLoader {
  private readonly http = inject(HttpClient);
  getTranslation = (lang: string) => this.http.get<Record<string, unknown>>(`/i18n/${lang}.json`);
}

/** Translations and formats as functions that follow the language signal, so templates update by themselves. */
@Injectable({ providedIn: 'root' })
export class I18n {
  private readonly transloco = inject(TranslocoService);
  private readonly prime = inject(PrimeNG);
  readonly lang = signal<Lang>('pt-BR');

  async use(lang: Lang): Promise<void> {
    await firstValueFrom(this.transloco.load(lang));
    this.transloco.setActiveLang(lang);
    this.lang.set(lang);
    document.documentElement.lang = lang;
    this.prime.setTranslation(this.transloco.translateObject('primeng', {}, lang));
  }

  readonly t = (key: string, params?: Record<string, unknown>): string => this.transloco.translate(key, params, this.lang());
  readonly has = (key: string): boolean => this.t(key) !== key;
  readonly text = (value: LocalizedText | null | undefined): string => (value ? (this.lang() === 'en' ? value.en : value.pt) : '');
  readonly number = (value: number | null | undefined, digits = 0): string =>
    value == null ? '–' : new Intl.NumberFormat(this.lang(), { maximumFractionDigits: digits }).format(value);
  readonly percent = (value: number, digits = 1): string => new Intl.NumberFormat(this.lang(), { style: 'percent', maximumFractionDigits: digits }).format(value);
  readonly date = (value: string | null | undefined, time = true): string =>
    value ? new Intl.DateTimeFormat(this.lang(), { dateStyle: 'short', ...(time ? { timeStyle: 'medium' } : {}) }).format(new Date(value)) : '–';
  /** A date without time must not move to the day before in negative offsets. */
  readonly day = (value: string): string => new Intl.DateTimeFormat(this.lang(), { day: '2-digit', month: '2-digit', timeZone: 'UTC' }).format(new Date(value));
  readonly bytes = (value: number): string =>
    value < 1024 ? `${value} B` : value < 1024 ** 2 ? `${this.number(value / 1024, 1)} KB` : `${this.number(value / 1024 ** 2, 1)} MB`;
  readonly nanos = (value: number): string =>
    value < 1e6 ? `${this.number(value / 1e3, 1)} µs` : value < 1e9 ? `${this.number(value / 1e6, 1)} ms` : `${this.number(value / 1e9, 1)} s`;
}
