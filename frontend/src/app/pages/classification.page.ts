import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { Dialog } from 'primeng/dialog';
import { InputText } from 'primeng/inputtext';
import { MultiSelect } from 'primeng/multiselect';
import { Textarea } from 'primeng/textarea';
import { Api } from '../core/api';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { Classification, DATA_TYPES, DataType, Level, LEVELS, MatrixRule } from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { LevelTag, Loading, Note, Page } from '../shared/ui';

@Component({
  selector: 'app-classification',
  imports: [Page, FormsModule, ReactiveFormsModule, EnumSelect, ButtonDirective, InputText, MultiSelect, Textarea, Dialog, Note, Loading, LevelTag],
  template: `
    <app-page [heading]="t('classification.title')" [subtitle]="t('classification.subtitle')">
      <ul class="grid-3 levels">@for (level of levels; track level) { <li class="card stack-sm"><app-level [value]="level" /><p class="small muted">{{ t('LevelText.' + level) }}</p></li> }</ul>
      <section class="card stack">
        <h2>{{ t('classification.try') }}</h2>
        <div class="row end">
          <div class="field grow"><label for="types">{{ t('classification.types') }}</label><p-multiselect inputId="types" [options]="typeOptions()" optionLabel="label" optionValue="value" [ngModel]="chosen()" (ngModelChange)="chosen.set($event)" [filter]="true" display="chip" appendTo="body" [fluid]="true" [maxSelectedLabels]="6" /></div>
          <button pButton type="button" [disabled]="!chosen().length" [loading]="result.loading()" (click)="classify()">{{ t('classification.classify') }}</button>
        </div>
        @if (result.value(); as r) {
          <div class="stack-sm" aria-live="polite"><div class="row"><strong>{{ t('classification.overall') }}</strong><app-level [value]="r.level" /></div><p>{{ i18n.text(r.justification) }}</p>
            <ul class="items">@for (item of r.items; track item.dataType) { <li><strong>{{ t('DataType.' + item.dataType) }}</strong> <app-level [value]="item.level" /> <span class="muted">{{ i18n.text(item.justification) }}</span></li> }</ul></div>
        }
        <app-note>{{ t('classification.contextNote') }}</app-note>
      </section>
      <section class="card stack-sm">
        <div class="row between end"><h2>{{ t('classification.matrix') }}</h2><div class="field"><label for="filter">{{ t('common.search') }}</label><input pInputText id="filter" type="search" [ngModel]="search()" (ngModelChange)="search.set($event)"></div></div>
        @if (matrix.value()) {
          <div class="table-wrap" tabindex="0" role="region" [attr.aria-label]="t('classification.matrix')"><table class="plain">
            <thead><tr><th scope="col">{{ t('changes.type') }}</th><th scope="col">{{ t('classification.category') }}</th><th scope="col">{{ t('scanner.level') }}</th><th scope="col">{{ t('classification.justification') }}</th><th scope="col">{{ t('common.updated') }}</th>@if (auth.analyst()) { <th scope="col"><span class="sr-only">{{ t('common.actions') }}</span></th> }</tr></thead>
            <tbody>@for (rule of rows(); track rule.dataType) { <tr><td><strong>{{ t('DataType.' + rule.dataType) }}</strong></td><td>{{ t('Category.' + rule.category) }}</td><td><app-level [value]="rule.level" /></td><td>{{ i18n.text(rule.justification) }}</td><td>{{ i18n.date(rule.updatedAt, false) }}<div class="muted">{{ rule.updatedBy }}</div></td>@if (auth.analyst()) { <td><button pButton type="button" size="small" [text]="true" [attr.aria-label]="t('common.edit') + ' ' + t('DataType.' + rule.dataType)" (click)="edit(rule)">{{ t('common.edit') }}</button></td> }</tr> } @empty { <tr><td colspan="6">{{ t('common.noMatches') }}</td></tr> }</tbody>
          </table></div>
        } @else { <app-loading [rows]="8" /> }
      </section>
      <p-dialog [visible]="!!editing()" (visibleChange)="editing.set(undefined)" [modal]="true" [draggable]="false" [header]="editing() ? t('DataType.' + editing()!.dataType) : ''" [style]="{ width: 'min(30rem, 95vw)' }">
        <form class="stack" [formGroup]="form" (ngSubmit)="save()">
          <app-enum kind="Level" [values]="levels" [label]="t('scanner.level')" formControlName="level" />
          <div class="field"><label for="justification">{{ t('classification.justification') }}</label><textarea pTextarea id="justification" rows="3" formControlName="justification" maxlength="500"></textarea>@if (form.controls.justification.touched && form.controls.justification.invalid) { <span class="invalid">{{ t('scanner.reasonHint') }}</span> }</div>
          <div class="row"><button pButton type="submit" [loading]="saving.loading()">{{ t('common.save') }}</button><button pButton type="button" [text]="true" (click)="editing.set(undefined)">{{ t('common.cancel') }}</button></div>
        </form>
      </p-dialog>
    </app-page>`,
  styles: `.levels, .items { list-style: none; padding: 0; } .items { display: flex; flex-direction: column; gap: 0.5rem; }`,
})
export class ClassificationPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly auth = inject(Auth);
  private readonly api = inject(Api);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly levels = LEVELS;
  protected readonly typeOptions = computed(() => DATA_TYPES.map((value) => ({ value, label: this.t(`DataType.${value}`) })));
  protected readonly chosen = signal<DataType[]>(['PERSON_NAME', 'EMAIL']);
  protected readonly result = task<Classification>();
  protected readonly matrix = task<MatrixRule[]>();
  protected readonly search = signal('');
  protected readonly rows = computed(() => {
    const term = this.search().trim().toLocaleLowerCase();
    return (this.matrix.value() ?? []).filter((rule) => !term || `${this.t('DataType.' + rule.dataType)} ${this.t('Category.' + rule.category)} ${this.t('Level.' + rule.level)}`.toLocaleLowerCase().includes(term));
  });
  protected readonly editing = signal<MatrixRule | undefined>(undefined);
  protected readonly saving = task<MatrixRule>();
  protected readonly form = this.fb.group({ level: this.fb.control<Level>('INTERNAL'), justification: ['', [Validators.required, Validators.minLength(5)]] });

  constructor() { this.matrix.run(this.api.matrix()); }

  protected classify(): void { this.result.run(this.api.classify(this.chosen())); }

  protected edit(rule: MatrixRule): void {
    this.editing.set(rule);
    this.form.reset({ level: rule.level, justification: '' });
  }

  protected save(): void {
    const rule = this.editing();
    if (!rule || this.form.invalid) { this.form.markAllAsTouched(); return; }
    const { level, justification } = this.form.getRawValue();
    this.saving.run(this.api.saveMatrixRule(rule.dataType, level, justification), (saved) => {
      this.matrix.value.update((all) => all?.map((r) => (r.dataType === saved.dataType ? saved : r)));
      this.editing.set(undefined);
      this.notifier.success('common.saved');
    });
  }
}
