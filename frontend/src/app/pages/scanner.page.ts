import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ConfirmationService } from 'primeng/api';
import { ButtonDirective } from 'primeng/button';
import { Dialog } from 'primeng/dialog';
import { InputText } from 'primeng/inputtext';
import { Paginator, PaginatorState } from 'primeng/paginator';
import { TableModule } from 'primeng/table';
import { Textarea } from 'primeng/textarea';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { Analysis, Assessment, EXPOSURES, Finding, Format, LEVELS, Page as PageOf, ProtectedText, PURPOSES, ScanResult } from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { FileDrop, SamplePicker } from '../shared/file-input';
import { Changes, RiskPanel } from '../shared/results';
import { Copy, Empty, LevelTag, Loading, Note, Page, RiskScore } from '../shared/ui';

const MAX_TEXT = 500_000;

@Component({
  selector: 'app-scanner',
  imports: [Page, ReactiveFormsModule, EnumSelect, FileDrop, SamplePicker, ButtonDirective, InputText, Textarea, TableModule, Paginator, Dialog, Note, Empty, Loading, LevelTag, RiskScore, RiskPanel, Changes, Copy],
  templateUrl: './scanner.page.html',
})
export class ScannerPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  private readonly api = inject(Api);
  private readonly notifier = inject(Notifier);
  private readonly confirm = inject(ConfirmationService);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly maxText = MAX_TEXT;
  protected readonly textFormats = ['TXT', 'CSV', 'JSON', 'XML'];
  protected readonly exposures = EXPOSURES;
  protected readonly purposes = PURPOSES;
  protected readonly levels = LEVELS;

  protected readonly form = this.fb.group({
    label: ['', Validators.maxLength(200)], text: ['', [Validators.required, Validators.maxLength(MAX_TEXT)]],
    format: this.fb.control<Format>('TXT'), exposure: this.fb.control<(typeof EXPOSURES)[number]>('INTERNAL'), purpose: this.fb.control<(typeof PURPOSES)[number]>('INTERNAL_OPERATION'),
  });
  protected readonly scan = task<ScanResult>();
  protected readonly protection = task<ProtectedText>();
  protected readonly analysis = signal<Analysis | undefined>(undefined);
  protected readonly findings = signal<Finding[]>([]);
  protected readonly risk = signal<Assessment | undefined>(undefined);

  protected readonly typeFilter = signal<string | null>(null);
  protected readonly levelFilter = signal<string | null>(null);
  protected readonly certaintyFilter = signal<string | null>(null);
  protected readonly typesFound = computed(() => [...new Set(this.findings().map((f) => f.type))].sort());
  protected readonly filtered = computed(() => this.findings().filter((f) => (!this.typeFilter() || f.type === this.typeFilter())
    && (!this.levelFilter() || f.level === this.levelFilter()) && (!this.certaintyFilter() || (this.certaintyFilter() === 'CONFIRMED') === f.confirmed)));

  protected readonly history = task<PageOf<Analysis>>();
  protected readonly page = signal({ page: 0, size: 10 });
  private readonly stored = task<PageOf<Finding>>();
  protected readonly editing = signal<Finding | undefined>(undefined);
  protected readonly override = this.fb.group({ level: this.fb.control<(typeof LEVELS)[number]>('CONFIDENTIAL'), reason: ['', [Validators.required, Validators.minLength(5), Validators.maxLength(500)]] });
  protected readonly saving = task<Analysis>();

  constructor() { effect(() => { this.page(); untracked(() => this.loadHistory()); }); }

  protected loadHistory(): void { this.history.run(this.api.scans(this.page())); }

  protected analyze(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const { label, text, format, exposure } = this.form.getRawValue();
    this.protection.clear();
    this.scan.run(this.api.scan({ label: label.trim() || undefined, text, format, exposure }), (result) => {
      this.show(result.analysis, result.findings);
      this.risk.set(result.risk);
      this.loadHistory();
    });
  }

  protected protect(): void {
    const { text, format, exposure, purpose } = this.form.getRawValue();
    this.protection.run(this.api.protectText({ text, format, exposure, purpose }));
  }

  protected async open(file: File): Promise<void> {
    const format = file.name.split('.').pop()?.toUpperCase() ?? '';
    if (!this.textFormats.includes(format)) return this.notifier.warn('scanner.onlyText');
    const text = await file.text();
    if (text.length > MAX_TEXT) return this.notifier.warn('scanner.tooLong');
    this.form.patchValue({ text, format: format as Format, label: file.name });
  }

  /** Stored analyses keep no value, not even masked: only where and what was found. */
  protected reopen(analysis: Analysis): void {
    this.scan.clear();
    this.protection.clear();
    this.risk.set(undefined);
    this.stored.run(this.api.findings(analysis.id, { page: 0, size: 100 }), (found) => this.show(analysis, found.items));
  }

  protected remove(analysis: Analysis): void {
    this.confirm.confirm({
      header: this.t('scanner.deleteTitle'), message: this.t('scanner.deleteText'), acceptLabel: this.t('common.delete'), rejectLabel: this.t('common.cancel'), acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.api.deleteScan(analysis.id).subscribe(() => {
        if (this.analysis()?.id === analysis.id) this.analysis.set(undefined);
        this.notifier.success('common.deleted');
        this.loadHistory();
      }),
    });
  }

  protected edit(finding: Finding): void {
    this.editing.set(finding);
    this.override.reset({ level: finding.level, reason: '' });
  }

  protected reclassify(): void {
    const finding = this.editing();
    const analysis = this.analysis();
    if (!finding || !analysis || this.override.invalid) { this.override.markAllAsTouched(); return; }
    const { level, reason } = this.override.getRawValue();
    this.saving.run(this.api.reclassify(analysis.id, finding.id, level, reason), (updated) => {
      this.analysis.set(updated);
      this.findings.update((all) => all.map((f) => (f.id === finding.id ? { ...f, level, overrideReason: reason } : f)));
      this.editing.set(undefined);
      this.notifier.success('scanner.reclassified');
      this.loadHistory();
    });
  }

  protected turn(event: PaginatorState): void { this.page.set({ page: event.page ?? 0, size: event.rows ?? 10 }); }

  private show(analysis: Analysis, findings: Finding[]): void {
    this.analysis.set(analysis);
    this.findings.set(findings);
    for (const filter of [this.typeFilter, this.levelFilter, this.certaintyFilter]) filter.set(null);
  }
}
