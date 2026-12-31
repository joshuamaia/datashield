import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { InputNumber } from 'primeng/inputnumber';
import { InputText } from 'primeng/inputtext';
import { Api } from '../core/api';
import { parseCsv } from '../core/csv';
import { I18n } from '../core/i18n';
import { DATA_TYPES, DatasetColumn, DatasetResult, DataType, Row, Technique, Values } from '../core/models';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { KComparison } from '../shared/results';
import { Loading, Note, Page } from '../shared/ui';

const SAMPLE = 'analytics-customers.csv';
const SHOWN = 12;
const DEFAULTS: Record<string, DatasetColumn> = {
  codigo: { type: 'CUSTOM', technique: 'TOKENIZE', level: 0 }, nome: { type: 'PERSON_NAME', technique: 'SUPPRESS', level: 0 }, email: { type: 'EMAIL', technique: 'PSEUDONYMIZE_HMAC', level: 0 },
  idade: { type: 'AGE', technique: 'GENERALIZE', level: 2 }, cep: { type: 'CEP', technique: 'GENERALIZE', level: 2 }, sexo: { type: 'DEMOGRAPHIC_ATTRIBUTE', technique: 'NONE', level: 0 },
};

@Component({
  selector: 'app-anonymization',
  imports: [Page, FormsModule, ReactiveFormsModule, EnumSelect, ButtonDirective, InputText, InputNumber, KComparison, Loading, Note],
  templateUrl: './anonymization.page.html',
})
export class AnonymizationPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  private readonly api = inject(Api);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly types = DATA_TYPES;
  protected readonly techniques: Technique[] = ['SUPPRESS', 'GENERALIZE', 'SYNTHETIC', 'PSEUDONYMIZE_HMAC', 'TOKENIZE'];
  protected readonly columnTechniques: Technique[] = ['NONE', ...this.techniques, 'MASK_PARTIAL', 'MASK_FULL'];
  protected readonly generalizationLevels = ['1', '2', '3'];

  protected readonly form = this.fb.group({ value: 'ana.sintetica@example.com', type: this.fb.control<DataType>('EMAIL'), technique: this.fb.control<Technique>('PSEUDONYMIZE_HMAC'), level: '2', scope: 'campanha-a' });
  protected readonly single = task<Values>();

  protected readonly rows = signal<Row[]>([]);
  protected readonly names = computed(() => Object.keys(this.rows()[0] ?? {}));
  protected readonly columns = signal<Record<string, DatasetColumn>>({});
  protected readonly quasi = signal<string[]>(['idade', 'cep', 'sexo']);
  protected readonly targetK = signal(3);
  protected readonly dataset = task<DatasetResult>();
  protected readonly shown = computed(() => this.rows().slice(0, SHOWN).map((before, i) => ({ before, after: this.dataset.value()?.rows[i] })));

  constructor() {
    task<Blob>().run(this.api.sample(SAMPLE), (blob) => void blob.text().then((text) => {
      this.rows.set(parseCsv(text));
      this.columns.set(Object.fromEntries(this.names().map((name) => [name, DEFAULTS[name] ?? { type: 'CUSTOM', technique: 'NONE', level: 0 }])));
    }));
  }

  protected transform(): void {
    const { value, type, technique, level, scope } = this.form.getRawValue();
    const pseudonym = technique === 'PSEUDONYMIZE_HMAC' || technique === 'TOKENIZE';
    // The value goes twice, to show that the result is consistent inside a scope.
    this.single.run(this.api.transform(pseudonym ? 'pseudonymization' : 'anonymization', { items: [{ value, type }, { value, type }], technique, level: Number(level), scope: pseudonym ? scope : undefined }));
  }

  protected change(name: string, change: Partial<DatasetColumn>): void {
    this.columns.update((all) => {
      const column = { ...all[name], ...change };
      if (column.technique === 'GENERALIZE' && column.level === 0) column.level = 2;
      return { ...all, [name]: column };
    });
  }

  protected toggleQuasi(name: string, selected: boolean): void { this.quasi.update((all) => (selected ? [...all, name] : all.filter((n) => n !== name))); }

  protected anonymize(): void {
    this.dataset.run(this.api.dataset({ rows: this.rows(), columns: this.columns(), quasiIdentifiers: this.quasi(), targetK: this.targetK() }));
  }
}
