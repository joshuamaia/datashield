import { Component, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ButtonDirective } from 'primeng/button';
import { I18n } from '../core/i18n';
import { Empty, Page } from '../shared/ui';

/** Page not found and access refused. `key` comes from the route. */
@Component({
  selector: 'app-notice',
  imports: [Page, Empty, RouterLink, ButtonDirective],
  template: `<app-page [heading]="t(key() + '.title')"><div class="card"><app-empty icon="pi-compass" [text]="t(key() + '.text')"><a pButton [outlined]="true" routerLink="/dashboard">{{ t('common.backHome') }}</a></app-empty></div></app-page>`,
})
export class NoticePage {
  protected readonly t = inject(I18n).t;
  readonly key = input.required<string>();
}
