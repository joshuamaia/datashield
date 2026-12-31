import { Component, inject } from '@angular/core';
import { FormArray, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { InputNumber } from 'primeng/inputnumber';
import { InputText } from 'primeng/inputtext';
import { ToggleSwitch } from 'primeng/toggleswitch';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { DATA_TYPES, DataType, Item, Values } from '../core/models';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { Note, Page } from '../shared/ui';

const EXAMPLES: Item[] = [
  { type: 'CPF', value: '529.982.247-25' }, { type: 'EMAIL', value: 'ana.sintetica@example.com' }, { type: 'CREDIT_CARD', value: '4111 1111 1111 1111' },
  { type: 'PHONE', value: '(83) 90000-0001' }, { type: 'PERSON_NAME', value: 'Ana Sintética Exemplo' },
];

@Component({
  selector: 'app-masking',
  imports: [Page, ReactiveFormsModule, EnumSelect, ButtonDirective, InputText, InputNumber, ToggleSwitch, Note],
  template: `
    <app-page [heading]="t('masking.title')" [subtitle]="t('masking.subtitle')">
      <form class="card stack" [formGroup]="form" (ngSubmit)="run()">
        <div class="form" formGroupName="config">
          <app-enum kind="MaskMode" [values]="modes" [label]="t('masking.mode')" formControlName="mode" [hint]="t('MaskModeText.' + form.controls.config.controls.mode.value)" />
          @if (uses('KEEP_PREFIX', 'KEEP_BOTH')) { <div class="field"><label for="start">{{ t('masking.start') }}</label><p-inputnumber inputId="start" formControlName="visibleStart" [min]="0" [max]="100" [showButtons]="true" /></div> }
          @if (uses('KEEP_SUFFIX', 'KEEP_BOTH')) { <div class="field"><label for="end">{{ t('masking.end') }}</label><p-inputnumber inputId="end" formControlName="visibleEnd" [min]="0" [max]="100" [showButtons]="true" /></div> }
          @if (uses('POSITIONS')) { <div class="field"><label for="positions">{{ t('masking.positions') }}</label><input pInputText id="positions" formControlName="positions" placeholder="1-3,8" maxlength="200"><span class="hint">{{ t('masking.positionsText') }}</span></div> }
          <div class="field"><label for="character">{{ t('masking.character') }}</label><input pInputText id="character" formControlName="maskCharacter" maxlength="1"></div>
          <div class="field"><span class="label">{{ t('masking.format') }}</span><div class="check"><p-toggleswitch inputId="format" formControlName="preserveFormat" /><label for="format" class="small">{{ t('masking.formatText') }}</label></div></div>
        </div>
        <div class="table-wrap"><table class="plain">
          <thead><tr><th scope="col">{{ t('changes.type') }}</th><th scope="col">{{ t('changes.original') }}</th><th scope="col">{{ t('masking.masked') }}</th><th scope="col"><span class="sr-only">{{ t('common.actions') }}</span></th></tr></thead>
          <tbody formArrayName="items">
            @for (item of items.controls; track item; let i = $index) {
              <tr [formGroupName]="i">
                <td style="min-width: 11rem"><app-enum kind="DataType" [values]="types" [label]="t('changes.type')" [hideLabel]="true" formControlName="type" /></td>
                <td style="min-width: 14rem"><input pInputText class="mono" style="width: 100%" formControlName="value" maxlength="2000" [attr.aria-label]="t('changes.original')" autocomplete="off" spellcheck="false"></td>
                <td style="min-width: 12rem"><code>{{ result.value()?.results?.[i] ?? '–' }}</code></td>
                <td><button pButton type="button" size="small" [text]="true" severity="danger" [disabled]="items.length === 1" [attr.aria-label]="t('common.remove')" (click)="remove(i)"><i class="pi pi-trash" aria-hidden="true"></i></button></td>
              </tr>
            }
          </tbody>
        </table></div>
        <div class="row"><button pButton type="submit" [loading]="result.loading()"><i class="pi pi-eye-slash" aria-hidden="true"></i>{{ t('masking.apply') }}</button><button pButton type="button" [outlined]="true" (click)="add()">{{ t('common.addRow') }}</button></div>
        <app-note warn>{{ t('masking.notice') }}</app-note>
      </form>
    </app-page>`,
})
export class MaskingPage {
  protected readonly t = inject(I18n).t;
  private readonly api = inject(Api);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly modes = ['TYPE_DEFAULT', 'FULL', 'KEEP_PREFIX', 'KEEP_SUFFIX', 'KEEP_BOTH', 'POSITIONS'];
  protected readonly types = DATA_TYPES;
  protected readonly form = this.fb.group({
    config: this.fb.group({ mode: 'TYPE_DEFAULT', visibleStart: 2, visibleEnd: 2, positions: '1-3', maskCharacter: ['*', [Validators.required, Validators.maxLength(1)]], preserveFormat: true }),
    items: new FormArray(EXAMPLES.map((item) => this.row(item))),
  });
  protected readonly result = task<Values>();

  protected get items() { return this.form.controls.items; }
  protected uses(...modes: string[]): boolean { return modes.includes(this.form.controls.config.controls.mode.value); }

  constructor() { this.run(); }

  private row(item: Item) { return this.fb.group({ type: this.fb.control<DataType>(item.type), value: item.value }); }

  protected add(): void { this.items.push(this.row({ type: 'CUSTOM', value: '' })); }

  protected remove(index: number): void {
    this.items.removeAt(index);
    this.result.clear();
  }

  protected run(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const { items, config } = this.form.getRawValue();
    this.result.run(this.api.mask(items, config));
  }
}
