import { Component, ElementRef, inject, input, output, signal, viewChild } from '@angular/core';
import { ButtonDirective } from 'primeng/button';
import { Select, SelectChangeEvent } from 'primeng/select';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { task } from '../core/task';
import { Sample } from '../core/models';

/** Drag and drop area that is also an ordinary button for the keyboard. */
@Component({
  selector: 'app-drop',
  imports: [ButtonDirective],
  template: `
    <i class="pi pi-cloud-upload" aria-hidden="true"></i>
    <p>{{ i18n.t('common.dropHere') }}</p>
    <button pButton type="button" [outlined]="true" (click)="picker.click()">{{ i18n.t('common.chooseFile') }}</button>
    @if (hint(); as text) { <p class="small muted">{{ text }}</p> }
    <input #picker type="file" class="sr-only" tabindex="-1" [attr.aria-label]="i18n.t('common.chooseFile')" [accept]="accept()" [multiple]="multiple()" (change)="choose(picker)">`,
  host: { '[class.over]': 'over()', '(dragover)': 'hover($event)', '(dragleave)': 'over.set(false)', '(drop)': 'drop($event)' },
  styles: `
    :host { display: flex; flex-direction: column; align-items: center; gap: 0.6rem; padding: 1.5rem 1rem; border: 2px dashed var(--ds-border); border-radius: 12px; text-align: center; }
    :host(.over) { border-color: var(--ds-accent); background: var(--ds-accent-soft); }
    .pi-cloud-upload { font-size: 1.75rem; color: var(--ds-accent); }`,
})
export class FileDrop {
  protected readonly i18n = inject(I18n);
  readonly accept = input('');
  readonly multiple = input(false);
  readonly hint = input<string>();
  readonly chosen = output<File[]>();
  protected readonly over = signal(false);
  protected readonly input = viewChild<ElementRef<HTMLInputElement>>('picker');

  protected choose(picker: HTMLInputElement): void {
    this.emit(picker.files);
    picker.value = ''; // choosing the same file again must work
  }

  protected hover(event: DragEvent): void {
    event.preventDefault();
    this.over.set(true);
  }

  protected drop(event: DragEvent): void {
    event.preventDefault();
    this.over.set(false);
    this.emit(event.dataTransfer?.files);
  }

  private emit(files: FileList | null | undefined): void {
    if (files?.length) this.chosen.emit(this.multiple() ? [...files] : [files[0]]);
  }
}

/** Loads one of the synthetic files of the project, without a manual upload. */
@Component({
  selector: 'app-sample',
  imports: [Select],
  template: `<p-select [options]="options()" optionLabel="name" [ariaLabel]="i18n.t('common.loadSample')" [placeholder]="i18n.t('common.loadSample')" [loading]="loading.loading()" (onChange)="load($event)" appendTo="body" />`,
})
export class SamplePicker {
  protected readonly i18n = inject(I18n);
  private readonly api = inject(Api);
  /** Text screens cannot show a workbook. */
  readonly textOnly = input(false);
  readonly loaded = output<File>();
  protected readonly options = signal<Sample[]>([]);
  protected readonly loading = task<Blob>();

  constructor() { task<Sample[]>().run(this.api.samples(), (samples) => this.options.set(samples.filter((s) => !this.textOnly() || s.extension.toUpperCase() !== 'XLSX'))); }

  protected load(event: SelectChangeEvent): void {
    const sample = event.value as Sample;
    this.loading.run(this.api.sample(sample.name), (blob) => this.loaded.emit(new File([blob], sample.name)));
  }
}
