import { effect, inject, Injectable, signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';
import { I18n } from './i18n';

/** Route titles are translation keys, so the tab follows the language. */
@Injectable({ providedIn: 'root' })
export class PageTitles extends TitleStrategy {
  private readonly title = inject(Title);
  private readonly i18n = inject(I18n);
  private readonly key = signal<string | undefined>(undefined);

  constructor() {
    super();
    effect(() => { const key = this.key(); this.title.setTitle(key ? `${this.i18n.t(key)} · DataShield` : 'DataShield'); });
  }

  override updateTitle(snapshot: RouterStateSnapshot): void { this.key.set(this.buildTitle(snapshot)); }
}
