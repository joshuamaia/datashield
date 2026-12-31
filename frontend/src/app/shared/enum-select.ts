import { Component, computed, inject, input, output, signal } from '@angular/core';
import { ControlValueAccessor, FormsModule, NgControl } from '@angular/forms';
import { Select } from 'primeng/select';
import { I18n } from '../core/i18n';

let sequence = 0;

/** Labelled drop-down of an enumeration, translated by `kind`. Works with reactive forms and ngModel. */
@Component({
  selector: 'app-enum',
  imports: [Select, FormsModule],
  template: `
    <label [id]="id + '-label'" [for]="id" [class.sr-only]="hideLabel()">{{ label() }}</label>
    <p-select [inputId]="id" [ariaLabelledBy]="id + '-label'" [options]="options()" optionLabel="label" optionValue="value" [ngModel]="value()" (ngModelChange)="pick($event)" (onBlur)="touched()"
      [disabled]="disabled()" [filter]="values().length > 10" [showClear]="clearable()" [placeholder]="clearable() ? i18n.t('common.any') : ''" appendTo="body" [fluid]="true" />
    @if (hint(); as text) { <span class="hint">{{ text }}</span> }`,
  host: { class: 'field' },
})
export class EnumSelect implements ControlValueAccessor {
  protected readonly i18n = inject(I18n);
  protected readonly id = `enum-${sequence++}`;
  readonly kind = input.required<string>();
  readonly values = input.required<readonly string[]>();
  readonly label = input.required<string>();
  readonly hint = input<string>();
  readonly hideLabel = input(false);
  readonly clearable = input(false);
  readonly picked = output<string | null>();
  protected readonly value = signal<string | null>(null);
  protected readonly disabled = signal(false);
  protected readonly options = computed(() => this.values().map((value) => ({ value, label: this.i18n.t(`${this.kind()}.${value}`) })));
  private changed: (value: string | null) => void = () => undefined;
  protected touched: () => void = () => undefined;

  constructor() {
    const control = inject(NgControl, { self: true, optional: true });
    if (control) control.valueAccessor = this;
  }

  protected pick(value: string | null): void {
    this.value.set(value);
    this.changed(value);
    this.picked.emit(value);
  }

  writeValue(value: string | null): void { this.value.set(value); }
  registerOnChange(changed: (value: string | null) => void): void { this.changed = changed; }
  registerOnTouched(touched: () => void): void { this.touched = touched; }
  setDisabledState(disabled: boolean): void { this.disabled.set(disabled); }
}
