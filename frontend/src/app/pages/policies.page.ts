import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { FormArray, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { Dialog } from 'primeng/dialog';
import { InputNumber } from 'primeng/inputnumber';
import { InputText } from 'primeng/inputtext';
import { MultiSelect } from 'primeng/multiselect';
import { Paginator, PaginatorState } from 'primeng/paginator';
import { Api, saveAs } from '../core/api';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import {
  CATEGORIES, Condition, CONDITION_ATTRIBUTES, ConditionAttribute, Conflict, DATA_TYPES, DataType, Level, LEVELS, Page as PageOf, Policy, PolicyDefinition, PolicyExchange, PolicyVersion, Purpose, PURPOSES,
  Simulation, Technique, TECHNIQUES,
} from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { Empty, Loading, Note, Page, Tag } from '../shared/ui';

/** What each attribute accepts: its operators and, when closed, its values. */
const ATTRIBUTES: Record<ConditionAttribute, { operators: string[]; kind?: string; values?: readonly string[] }> = {
  DATA_TYPE: { operators: ['EQUALS', 'NOT_EQUALS', 'IN'], kind: 'DataType', values: DATA_TYPES },
  CATEGORY: { operators: ['EQUALS', 'NOT_EQUALS', 'IN'], kind: 'Category', values: CATEGORIES },
  CLASSIFICATION: { operators: ['EQUALS', 'NOT_EQUALS', 'IN', 'AT_LEAST'], kind: 'Level', values: LEVELS },
  FIELD_NAME: { operators: ['EQUALS', 'NOT_EQUALS', 'CONTAINS'] },
  PURPOSE: { operators: ['EQUALS', 'NOT_EQUALS', 'IN'], kind: 'Purpose', values: PURPOSES },
  CONFIDENCE: { operators: ['AT_LEAST'] },
};

@Component({
  selector: 'app-policies',
  imports: [Page, ReactiveFormsModule, EnumSelect, ButtonDirective, InputText, InputNumber, MultiSelect, Paginator, Dialog, Note, Empty, Loading, Tag],
  templateUrl: './policies.page.html',
  styles: `.condition { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 11rem), 1fr)); gap: 0.75rem; align-items: end; padding: 0.75rem; border: 1px solid var(--ds-border); border-radius: 8px; background: var(--ds-raised); } .versions { padding-left: 1.2rem; }`,
})
export class PoliciesPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly auth = inject(Auth);
  private readonly api = inject(Api);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly attributes = CONDITION_ATTRIBUTES;
  protected readonly actions = TECHNIQUES.filter((technique) => technique !== 'NONE');
  protected readonly types = DATA_TYPES;
  protected readonly levels = LEVELS;
  protected readonly purposes = PURPOSES;

  protected readonly page = signal({ page: 0, size: 10 });
  protected readonly status = signal<string | null>(null);
  protected readonly list = task<PageOf<Policy>>();
  protected readonly conflicts = task<Conflict[]>();

  protected readonly editing = signal<Policy | 'new' | undefined>(undefined);
  protected readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(120)]], description: ['', Validators.maxLength(500)], priority: [100, [Validators.required, Validators.min(0), Validators.max(1000)]],
    logic: this.fb.control<'ALL' | 'ANY'>('ALL'), conditions: new FormArray([this.condition()]), technique: this.fb.control<Technique>('MASK_FULL'), level: '2',
  });
  protected readonly saving = task<Policy>();

  protected readonly versions = task<PolicyVersion[]>();
  protected readonly versionsOf = signal<Policy | undefined>(undefined);
  protected readonly simulating = signal<Policy | undefined>(undefined);
  protected readonly subject = this.fb.group({ dataType: this.fb.control<DataType>('CPF'), classification: this.fb.control<Level>('CONFIDENTIAL'), fieldName: '', purpose: this.fb.control<Purpose>('INTERNAL_OPERATION'), confidence: 95 });
  protected readonly simulation = task<Simulation>();
  protected readonly editorTitle = computed(() => this.t(this.editing() === 'new' ? 'policies.new' : 'policies.edit'));

  constructor() { effect(() => { this.page(); this.status(); untracked(() => this.load()); }); }

  protected get conditions() { return this.form.controls.conditions; }

  protected load(): void {
    this.list.run(this.api.policies(this.page(), this.status() ?? undefined));
    this.conflicts.run(this.api.conflicts());
  }

  private condition(c?: Condition) {
    return this.fb.group({ attribute: this.fb.control<ConditionAttribute>(c?.attribute ?? 'DATA_TYPE'), operator: c?.operator ?? 'EQUALS', values: [c?.values ?? (['CPF'] as string[]), Validators.required] });
  }

  protected spec(attribute: ConditionAttribute) { return ATTRIBUTES[attribute]; }
  protected options(attribute: ConditionAttribute) { const { kind, values } = ATTRIBUTES[attribute]; return (values ?? []).map((value) => ({ value, label: this.t(`${kind}.${value}`) })); }

  /** Another attribute has other operators and values. */
  protected attributeChanged(index: number): void {
    const group = this.conditions.at(index);
    const { operators, values } = ATTRIBUTES[group.controls.attribute.value];
    group.patchValue({ operator: operators[0], values: values ? [values[0]] : group.controls.attribute.value === 'CONFIDENCE' ? ['80'] : [] });
  }

  protected addCondition(): void { this.conditions.push(this.condition()); }
  protected single(index: number): boolean { return this.conditions.at(index).controls.operator.value !== 'IN'; }
  protected setValue(index: number, value: string | null): void { this.conditions.at(index).controls.values.setValue(value ? [value] : []); }
  protected operatorChanged(index: number): void { if (this.single(index)) this.conditions.at(index).controls.values.setValue(this.conditions.at(index).controls.values.value.slice(0, 1)); }

  protected edit(policy: Policy | 'new'): void {
    const p = policy === 'new' ? undefined : policy;
    this.form.reset({ name: p?.name ?? '', description: p?.description ?? '', priority: p?.priority ?? 100, logic: p?.definition.logic ?? 'ALL', technique: p?.definition.action.technique ?? 'MASK_FULL', level: String(p?.definition.action.generalizationLevel || 2) });
    this.conditions.clear();
    (p?.definition.conditions ?? [undefined]).forEach((c) => this.conditions.push(this.condition(c)));
    this.editing.set(policy);
  }

  protected save(): void {
    const editing = this.editing();
    if (!editing || this.form.invalid) { this.form.markAllAsTouched(); return; }
    const { name, description, priority, logic, conditions, technique, level } = this.form.getRawValue();
    const existing = editing === 'new' ? undefined : editing;
    this.saving.run(this.api.savePolicy({ name, description: description || null, priority, definition: { logic, conditions, action: { technique, generalizationLevel: Number(level) } }, ...(existing ? { lockVersion: existing.lockVersion } : {}) }, existing?.id), () => {
      this.notifier.success('common.saved');
      this.editing.set(undefined);
      this.load();
    });
  }

  protected act(policy: Policy, action: 'activate' | 'deactivate' | 'duplicate'): void { this.api.policyAction(policy.id, action).subscribe(() => { this.notifier.success(`policies.done.${action}`); this.load(); }); }

  protected showVersions(policy: Policy): void { this.versionsOf.set(policy); this.versions.clear(); this.versions.run(this.api.policyVersions(policy.id)); }
  protected openSimulation(policy: Policy): void { this.simulation.clear(); this.simulating.set(policy); }

  protected simulate(): void {
    const value = this.subject.getRawValue();
    this.simulation.run(this.api.simulatePolicy(this.simulating()!.id, { ...value, fieldName: value.fieldName || null }));
  }

  protected export(): void { this.api.exportPolicies().subscribe((exchange) => saveAs(new Blob([JSON.stringify(exchange, null, 2)], { type: 'application/json' }), 'datashield-policies.json')); }

  protected async import(input: HTMLInputElement): Promise<void> {
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    let exchange: PolicyExchange;
    try { exchange = JSON.parse(await file.text()) as PolicyExchange; } catch { return this.notifier.warn('policies.badFile'); }
    this.api.importPolicies(exchange).subscribe((imported) => { this.notifier.success('policies.imported', { count: imported.length }); this.load(); });
  }

  /** The rule in words. */
  protected describe(definition: PolicyDefinition): string {
    const conditions = definition.conditions.map((c) => {
      const kind = ATTRIBUTES[c.attribute].kind;
      const values = c.values.map((v) => (kind ? this.t(`${kind}.${v}`) : v)).join(', ');
      return `${this.t('Attribute.' + c.attribute)} ${this.t('Operator.' + c.operator)} ${values}${c.attribute === 'CONFIDENCE' ? '%' : ''}`;
    });
    return `${conditions.join(` ${this.t('Logic.' + definition.logic + '_JOIN')} `)} → ${this.t('Technique.' + definition.action.technique)}`;
  }

  protected turn(event: PaginatorState): void { this.page.set({ page: event.page ?? 0, size: event.rows ?? 10 }); }
}
