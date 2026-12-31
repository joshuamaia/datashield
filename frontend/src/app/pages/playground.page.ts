import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ButtonDirective } from 'primeng/button';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { Scenario } from '../core/models';
import { task } from '../core/task';
import { Loading, Note, Page } from '../shared/ui';

@Component({
  selector: 'app-playground',
  imports: [Page, RouterLink, ButtonDirective, Loading, Note],
  template: `
    <app-page [heading]="t('playground.title')" [subtitle]="t('playground.subtitle')">
      <app-note>{{ t('playground.synthetic') }}</app-note>
      @if (scenarios.value(); as all) {
        <ul class="grid-3 list">
          @for (s of all; track s.id) {
            <li class="card stack-sm"><span class="muted small">{{ t('playground.number', { number: s.number }) }}</span><h2>{{ i18n.text(s.title) }}</h2><p class="small">{{ i18n.text(s.context) }}</p>
              <p class="small muted">{{ t('playground.target', { target: s.targetRisk }) }}</p><div class="foot"><a pButton [outlined]="true" [routerLink]="['/playground', s.id]" [attr.aria-label]="t('playground.open') + ': ' + i18n.text(s.title)">{{ t('playground.open') }}</a></div></li>
          }
        </ul>
      } @else { <app-loading [rows]="6" /> }
    </app-page>`,
  styles: `.list { list-style: none; padding: 0; align-items: stretch; } .foot { margin-top: auto; }`,
})
export class PlaygroundPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly scenarios = task<Scenario[]>();
  constructor() { this.scenarios.run(inject(Api).scenarios()); }
}
