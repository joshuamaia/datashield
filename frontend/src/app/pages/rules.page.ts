import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ConfirmationService } from 'primeng/api';
import { ButtonDirective } from 'primeng/button';
import { InputNumber } from 'primeng/inputnumber';
import { InputText } from 'primeng/inputtext';
import { Textarea } from 'primeng/textarea';
import { ToggleSwitch } from 'primeng/toggleswitch';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { DetectionRule, Level, LEVELS } from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { Empty, LevelTag, Loading, Note, Page, Tag } from '../shared/ui';

@Component({
  selector: 'app-rules',
  imports: [Page, ReactiveFormsModule, EnumSelect, ButtonDirective, InputText, InputNumber, Textarea, ToggleSwitch, Note, Empty, Loading, LevelTag, Tag],
  template: `
    <app-page [heading]="t('rules.title')" [subtitle]="t('rules.subtitle')">
      <form class="card stack" [formGroup]="form" (ngSubmit)="save()">
        <h2>{{ t(editing() ? 'rules.edit' : 'rules.new') }}</h2>
        <div class="form">
          <div class="field"><label for="name">{{ t('common.name') }}</label><input pInputText id="name" formControlName="name" maxlength="120">@if (form.controls.name.touched && form.controls.name.invalid) { <span class="invalid">{{ t('common.required') }}</span> }</div>
          <app-enum kind="Level" [values]="levels" [label]="t('scanner.level')" formControlName="classification" />
          <div class="field"><label for="confidence">{{ t('scanner.confidence') }} (%)</label><p-inputnumber inputId="confidence" formControlName="confidence" [min]="1" [max]="100" [showButtons]="true" /></div>
          <div class="field"><label for="hint">{{ t('rules.hint') }}</label><input pInputText id="hint" formControlName="fieldHint" maxlength="80"><span class="hint">{{ t('rules.hintText') }}</span></div>
          <div class="field wide"><label for="description">{{ t('common.description') }}</label><input pInputText id="description" formControlName="description" maxlength="500"></div>
          <div class="field wide"><label for="pattern">{{ t('rules.pattern') }}</label><input pInputText id="pattern" class="mono" formControlName="pattern" maxlength="200" spellcheck="false" autocomplete="off" placeholder="MAT-\\d{6}"><span class="hint">{{ t('rules.patternText') }}</span>@if (form.controls.pattern.touched && form.controls.pattern.invalid) { <span class="invalid">{{ t('common.required') }}</span> }</div>
          <div class="check"><p-toggleswitch inputId="enabled" formControlName="enabled" /><label for="enabled">{{ t('rules.enabled') }}</label></div>
        </div>
        <div class="field"><label for="sample">{{ t('rules.sample') }}</label><textarea pTextarea id="sample" class="editor" rows="4" [formControl]="sample" spellcheck="false"></textarea></div>
        <div class="row">
          <button pButton type="submit" [loading]="saving.loading()">{{ t('common.save') }}</button>
          <button pButton type="button" [outlined]="true" [loading]="test.loading()" (click)="tryOut()">{{ t('rules.test') }}</button>
          @if (editing()) { <button pButton type="button" [text]="true" (click)="reset()">{{ t('common.cancel') }}</button> }
        </div>
        @if (highlighted(); as parts) {
          <div aria-live="polite" class="stack-sm"><p>{{ t('rules.matches', { count: test.value()!.length }) }}</p><pre class="output">@for (part of parts; track $index) {@if (part.match) {<mark>{{ part.text }}</mark>} @else {<span>{{ part.text }}</span>}}</pre></div>
        }
        <app-note>{{ t('rules.safety') }}</app-note>
      </form>
      <section class="card stack-sm">
        <h2>{{ t('rules.list') }}</h2>
        @if (rules.value(); as all) {
          @if (all.length) {
            <div class="table-wrap" tabindex="0" role="region" [attr.aria-label]="t('rules.list')"><table class="plain">
              <thead><tr><th scope="col">{{ t('common.name') }}</th><th scope="col">{{ t('rules.pattern') }}</th><th scope="col">{{ t('scanner.level') }}</th><th scope="col">{{ t('common.status') }}</th><th scope="col"><span class="sr-only">{{ t('common.actions') }}</span></th></tr></thead>
              <tbody>@for (rule of all; track rule.id) { <tr><td><strong>{{ rule.name }}</strong><div class="muted">{{ rule.description }}</div></td><td><code>{{ rule.pattern }}</code></td><td><app-level [value]="rule.classification" /></td><td><app-tag kind="Switch" [value]="rule.enabled ? 'ACTIVE' : 'INACTIVE'" /></td>
                <td><div class="row"><button pButton type="button" size="small" [text]="true" (click)="edit(rule)">{{ t('common.edit') }}</button><button pButton type="button" size="small" [text]="true" severity="danger" (click)="remove(rule)">{{ t('common.delete') }}</button></div></td></tr> }</tbody>
            </table></div>
          } @else { <app-empty [text]="t('rules.empty')" /> }
        } @else if (rules.loading()) { <app-loading /> }
      </section>
    </app-page>`,
  styles: `mark { background: var(--ds-warn-soft); color: var(--ds-text); outline: 1px solid var(--ds-warn); border-radius: 2px; }`,
})
export class RulesPage {
  protected readonly t = inject(I18n).t;
  private readonly api = inject(Api);
  private readonly notifier = inject(Notifier);
  private readonly confirm = inject(ConfirmationService);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly levels = LEVELS;
  protected readonly form = this.fb.group({
    name: ['', Validators.required], description: '', pattern: ['', [Validators.required, Validators.maxLength(200)]], fieldHint: '', confidence: [80, [Validators.required, Validators.min(1), Validators.max(100)]],
    classification: this.fb.control<Level>('CONFIDENTIAL'), enabled: true,
  });
  protected readonly sample = this.fb.control('');
  protected readonly editing = signal<DetectionRule | undefined>(undefined);
  protected readonly rules = task<DetectionRule[]>();
  protected readonly saving = task<DetectionRule>();
  protected readonly test = task<{ start: number; end: number }[]>();
  private readonly tested = signal('');
  protected readonly highlighted = computed(() => {
    const matches = this.test.value();
    if (!matches) return undefined;
    const text = this.tested();
    const parts: { text: string; match: boolean }[] = [];
    let at = 0;
    for (const { start, end } of matches) {
      parts.push({ text: text.slice(at, start), match: false }, { text: text.slice(start, end), match: true });
      at = end;
    }
    return [...parts, { text: text.slice(at), match: false }];
  });

  constructor() { this.load(); }

  private load(): void { this.rules.run(this.api.rules()); }

  private draft() {
    const value = this.form.getRawValue();
    return { ...value, description: value.description || null, fieldHint: value.fieldHint || null };
  }

  protected save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.run(this.api.saveRule(this.draft(), this.editing()?.id), () => { this.notifier.success('common.saved'); this.reset(); this.load(); });
  }

  protected tryOut(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.tested.set(this.sample.value);
    this.test.run(this.api.testRule(this.draft(), this.sample.value));
  }

  protected edit(rule: DetectionRule): void {
    this.editing.set(rule);
    this.test.clear();
    this.form.reset({ name: rule.name, description: rule.description ?? '', pattern: rule.pattern, fieldHint: rule.fieldHint ?? '', confidence: rule.confidence, classification: rule.classification, enabled: rule.enabled });
    document.getElementById('name')?.focus();
  }

  protected reset(): void { this.editing.set(undefined); this.test.clear(); this.form.reset(); }

  protected remove(rule: DetectionRule): void {
    this.confirm.confirm({
      header: this.t('rules.deleteTitle'), message: this.t('rules.deleteText', { name: rule.name }), acceptLabel: this.t('common.delete'), rejectLabel: this.t('common.cancel'), acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.api.deleteRule(rule.id).subscribe(() => { this.notifier.success('common.deleted'); if (this.editing()?.id === rule.id) this.reset(); this.load(); }),
    });
  }
}
