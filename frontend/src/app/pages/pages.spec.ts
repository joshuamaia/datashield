import { HttpTestingController } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { button, setUp, signInAs, type } from '../../testing/app';
import { Analysis, DataType, Finding, Level } from '../core/models';
import { FilesPage } from './files.page';
import { PoliciesPage } from './policies.page';
import { RulesPage } from './rules.page';
import { ScannerPage } from './scanner.page';

const NOTHING = { items: [], page: 0, size: 10, total: 0 };
let http: HttpTestingController;
beforeEach(async () => { http = await setUp(provideRouter([])); signInAs('ADMIN'); });

async function open<T>(page: Type<T>, answers: Record<string, unknown>) {
  const fixture = TestBed.createComponent(page);
  await fixture.whenStable();
  for (const [url, body] of Object.entries(answers)) http.match((r) => r.url === url).forEach((r) => r.flush(body as object));
  await fixture.whenStable();
  return { fixture, root: fixture.nativeElement as HTMLElement };
}
const click = async (fixture: ComponentFixture<unknown>, text: string) => { button(fixture.nativeElement, text).click(); await fixture.whenStable(); };

describe('ScannerPage', () => {
  const finding = (id: string, dataType: DataType, level: Level, confirmed: boolean): Finding => ({ id, type: dataType, line: 1, column: 5, fieldName: null, maskedValue: '***', confidence: 95, method: 'CHECK_DIGIT', confirmed, ruleId: 'r', suggestedLevel: level, level, justification: null, recommended: 'TOKENIZE', applied: null, overrideReason: null, overriddenBy: null });
  const analysis: Analysis = { id: 'a1', source: 'TEXT', label: 'x', format: 'TXT', records: 1, level: 'CONFIDENTIAL', justification: { pt: 'a', en: 'b' }, correlationId: 'c', durationMs: 1, createdAt: '2026-01-01T00:00:00Z', summary: { total: 2, confirmed: 1, possible: 1, protectedCount: 0, initialRisk: 40, residualRisk: 40, byType: { CPF: 1, EMAIL: 1 }, byLevel: { CONFIDENTIAL: 1, INTERNAL: 1 }, techniques: {} } };
  const start = () => open(ScannerPage, { '/api/v1/scans': NOTHING, '/api/v1/samples': [] });

  it('asks for a text before calling the server', async () => {
    const { fixture, root } = await start();
    await click(fixture, 'Analisar');
    http.expectNone((r) => r.method === 'POST');
    expect(root.textContent).toContain('Informe um texto para analisar');
  });

  it('sends the text once, filters the result and requires a reason to reclassify', async () => {
    const { fixture, root } = await start();
    type(root.querySelector('#text'), 'CPF 529.982.247-25');
    await click(fixture, 'Analisar');
    const request = http.expectOne((r) => r.method === 'POST');
    expect(request.request.body).toEqual({ label: undefined, text: 'CPF 529.982.247-25', format: 'TXT', exposure: 'INTERNAL' });
    request.flush({
      analysis,
      truncated: false,
      findings: [finding('f1', 'CPF', 'CONFIDENTIAL', true), finding('f2', 'EMAIL', 'INTERNAL', false)],
      risk: { initialScore: 40, residualScore: 40, factors: [], recommendations: [] },
    });
    http.match('/api/v1/scans');
    await fixture.whenStable();
    const page = fixture.componentInstance as unknown as { filtered(): { id: string }[]; certaintyFilter: { set(v: string | null): void }; levelFilter: { set(v: string | null): void }; edit(f: unknown): void; reclassify(): void; override: { patchValue(v: object): void } };
    page.certaintyFilter.set('CONFIRMED');
    expect(page.filtered().map((f) => f.id)).toEqual(['f1']);
    page.levelFilter.set('INTERNAL');
    expect(page.filtered()).toEqual([]);

    page.edit(finding('f1', 'CPF', 'CONFIDENTIAL', true));
    page.reclassify();
    http.expectNone((r) => /classification|findings/.test(r.url) && r.method !== 'GET');
    page.override.patchValue({ level: 'RESTRICTED', reason: 'motivo válido' });
    page.reclassify();
    expect(http.expectOne((r) => r.method !== 'GET').request.body).toMatchObject({ level: 'RESTRICTED', reason: 'motivo válido' });
  });
});

describe('RulesPage', () => {
  it('marks what the draft finds, as text and never as HTML', async () => {
    const { fixture, root } = await open(RulesPage, { '/api/v1/detection-rules': [] });
    type(root.querySelector('#name'), 'Matrícula');
    type(root.querySelector('#pattern'), 'M\\d');
    type(root.querySelector('#sample'), '<b>M1</b> M2');
    await click(fixture, 'Testar');
    http.expectOne((r) => r.method === 'POST').flush([{ start: 3, end: 5 }, { start: 10, end: 12 }]);
    await fixture.whenStable();
    expect([...root.querySelectorAll('mark')].map((m) => m.textContent)).toEqual(['M1', 'M2']);
    expect(root.querySelector('pre')!.textContent).toBe('<b>M1</b> M2');
    expect(root.querySelector('pre b')).toBeNull();
  });

  it('asks before deleting', async () => {
    const rule = { id: 'r1', name: 'Regra', pattern: 'a', confidence: 80, classification: 'INTERNAL', enabled: true };
    const { fixture } = await open(RulesPage, { '/api/v1/detection-rules': [rule] });
    const confirm = vi.spyOn(TestBed.inject(ConfirmationService), 'confirm');
    await click(fixture, 'Excluir');
    http.expectNone((r) => r.method === 'DELETE');
    confirm.mock.calls[0][0].accept!();
    expect(http.expectOne((r) => r.method === 'DELETE').request.url).toBe('/api/v1/detection-rules/r1');
  });
});

describe('PoliciesPage', () => {
  const policy = { id: 'p1', name: 'Regra', description: null, priority: 10, status: 'ACTIVE', version: 3, lockVersion: 7, updatedAt: '2026-01-01T00:00:00Z', updatedBy: 'x', definition: { logic: 'ALL', conditions: [{ attribute: 'DATA_TYPE', operator: 'IN', values: ['CPF', 'EMAIL'] }], action: { technique: 'GENERALIZE', generalizationLevel: 3 } } };
  interface Editor { edit(p: unknown): void; save(): void; attributeChanged(i: number): void; operatorChanged(i: number): void; addCondition(): void; form: { controls: { conditions: { at(i: number): { patchValue(v: object): void; getRawValue(): object } } }; valid: boolean } }

  it('sends the version it was editing, so another change is not lost', async () => {
    const { fixture } = await open(PoliciesPage, { '/api/v1/policies': { ...NOTHING, items: [policy], total: 1 }, '/api/v1/policies/conflicts': [] });
    const page = fixture.componentInstance as unknown as Editor;
    page.edit(policy);
    page.save();
    const { request } = http.expectOne((r) => r.method === 'PUT');
    expect(request.url).toBe('/api/v1/policies/p1');
    expect(request.body).toMatchObject({ lockVersion: 7, priority: 10, definition: policy.definition });
  });

  it('keeps the conditions coherent while they change', async () => {
    const { fixture } = await open(PoliciesPage, { '/api/v1/policies': NOTHING, '/api/v1/policies/conflicts': [] });
    const page = fixture.componentInstance as unknown as Editor;
    page.edit(policy);
    const first = page.form.controls.conditions.at(0);
    first.patchValue({ operator: 'EQUALS' });
    page.operatorChanged(0);
    expect(first.getRawValue()).toEqual({ attribute: 'DATA_TYPE', operator: 'EQUALS', values: ['CPF'] });
    first.patchValue({ attribute: 'FIELD_NAME' });
    page.attributeChanged(0);
    expect(first.getRawValue()).toMatchObject({ values: [] });
    page.save();
    http.expectNone((r) => r.method === 'PUT');
  });
});

describe('FilesPage', () => {
  it('refuses unknown types before uploading', async () => {
    const { fixture } = await open(FilesPage, { '/api/v1/jobs': NOTHING, '/api/v1/samples': [] });
    const add = vi.spyOn(TestBed.inject(MessageService), 'add');
    const page = fixture.componentInstance as unknown as { send(files: File[]): void; uploads(): unknown[] };
    page.send([new File(['x'], 'a.exe'), new File(['x'], 'b.csv')]);
    expect(add).toHaveBeenCalledTimes(1);
    expect(page.uploads()).toHaveLength(1);
    expect(http.match((r) => r.method === 'POST')).toHaveLength(1);
  });
});
