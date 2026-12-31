import { HttpClient, HttpContext, HttpEvent } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { SILENT } from './http';
import * as m from './models';

const V1 = '/api/v1';
type Params = Record<string, string | number | boolean>;

/** Every call to the BFF. */
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  dashboard = (days: number, allUsers: boolean) => this.get<m.Dashboard>('/dashboard', { days, allUsers });

  scan = (body: { label?: string; text: string; format: m.Format; exposure: m.Exposure }) => this.post<m.ScanResult>('/scans', body);
  scans = (page: m.PageRequest) => this.get<m.Page<m.Analysis>>('/scans', { ...page });
  analysis = (id: string) => this.get<m.Analysis>(`/scans/${id}`);
  findings = (id: string, page: m.PageRequest) => this.get<m.Page<m.Finding>>(`/scans/${id}/findings`, { ...page });
  reclassify = (id: string, finding: string, level: m.Level, reason: string) => this.http.patch<m.Analysis>(`${V1}/scans/${id}/findings/${finding}/classification`, { level, reason });
  deleteScan = (id: string) => this.delete(`/scans/${id}`);
  protectText = (body: { text: string; format: m.Format; purpose: m.Purpose; exposure: m.Exposure }) => this.post<m.ProtectedText>('/protection/text', body);

  rules = () => this.get<m.DetectionRule[]>('/detection-rules');
  saveRule = (rule: m.DetectionRuleDraft, id?: string) => (id ? this.put<m.DetectionRule>(`/detection-rules/${id}`, rule) : this.post<m.DetectionRule>('/detection-rules', rule));
  deleteRule = (id: string) => this.delete(`/detection-rules/${id}`);
  testRule = (rule: m.DetectionRuleDraft, sample: string) => this.post<{ start: number; end: number }[]>('/detection-rules/test', { rule, sample });

  matrix = () => this.get<m.MatrixRule[]>('/classifications/matrix');
  saveMatrixRule = (type: m.DataType, level: m.Level, justification: string) => this.put<m.MatrixRule>(`/classifications/matrix/${type}`, { level, justification });
  classify = (dataTypes: m.DataType[]) => this.post<m.Classification>('/classifications', { dataTypes });

  mask = (items: m.Item[], config: m.MaskingConfig) => this.post<m.Values>('/protection/masking', { items, config });
  transform = (kind: 'anonymization' | 'pseudonymization', body: { items: m.Item[]; technique: m.Technique; level: number; scope?: string }) => this.post<m.Values>(`/protection/${kind}`, body);
  dataset = (body: { rows: m.Row[]; columns: Record<string, m.DatasetColumn>; quasiIdentifiers: string[]; targetK: number }) => this.post<m.DatasetResult>('/protection/dataset', body);

  keys = () => this.get<m.KeyInfo[]>('/crypto/keys');
  generateKey = (algorithm: m.Cipher) => this.post<m.KeyInfo>('/crypto/keys', { algorithm });
  discardKey = (id: string) => this.delete(`/crypto/keys/${id}`);
  cipher = (operation: 'encrypt' | 'decrypt', body: { algorithm: m.Cipher; keyId: string; content: string }) => this.post<m.CipherResult>(`/crypto/${operation}`, body);
  base64 = (content: string, decode: boolean) => this.post<{ result: string; notice: m.LocalizedText }>('/crypto/base64', { content, decode });
  hash = (body: { algorithm: m.Hash; content: string; secret?: string }) => this.post<m.HashResult>('/crypto/hash', body);
  verifyHash = (body: { algorithm: m.Hash; content: string; secret?: string; expected: string }) => this.post<{ matches: boolean; actual: string }>('/crypto/verify', body);
  hashFile = (file: File, algorithm: m.Hash, expected: string) => this.http.post<{ hash: m.HashResult; matches: boolean | null }>(`${V1}/crypto/files/hash`, form(file), { params: { algorithm, expected } });
  avalanche = (algorithm: m.Hash, first: string, second: string) => this.post<m.Avalanche>('/crypto/avalanche', { algorithm, first, second });
  hashPassword = (scheme: string, password: string) => this.post<m.PasswordResult>('/crypto/passwords/hash', { scheme, password });
  verifyPassword = (password: string, hash: string) => this.post<{ matches: boolean }>('/crypto/passwords/verify', { password, hash });
  benchmark = (content: string) => this.post<m.Benchmark[]>('/crypto/benchmark', { content });
  legacyHash = (content: string) => this.post<{ hashes: m.HashResult[]; warning: m.LocalizedText }>('/crypto/legacy', { content });
  lowEntropy = (cpf: string) => this.post<m.BruteForce>('/crypto/low-entropy', { cpf });

  upload = (file: File, options: { purpose: m.Purpose; exposure: m.Exposure; protectUnmatched: boolean }): Observable<HttpEvent<m.Job>> =>
    this.http.post<m.Job>(`${V1}/files`, form(file), { params: options, reportProgress: true, observe: 'events' });
  jobs = (page: m.PageRequest) => this.get<m.Page<m.Job>>('/jobs', { ...page });
  job = (id: string) => this.http.get<m.Job>(`${V1}/jobs/${id}`, { context: new HttpContext().set(SILENT, true) });
  cancelJob = (id: string) => this.post<m.Job>(`/jobs/${id}/cancel`, null);
  preview = (id: string) => this.get<m.PreviewRow[]>(`/jobs/${id}/preview`);
  downloadJob = (id: string) => this.download(`/jobs/${id}/download`);
  deleteJob = (id: string) => this.delete(`/jobs/${id}`);

  policies = (page: m.PageRequest, status?: string) => this.get<m.Page<m.Policy>>('/policies', { ...page, ...(status ? { status } : {}) });
  savePolicy = (policy: m.PolicyDraft, id?: string) => (id ? this.put<m.Policy>(`/policies/${id}`, policy) : this.post<m.Policy>('/policies', policy));
  policyAction = (id: string, action: 'activate' | 'deactivate' | 'duplicate') => this.post<m.Policy>(`/policies/${id}/${action}`, null);
  policyVersions = (id: string) => this.get<m.PolicyVersion[]>(`/policies/${id}/versions`);
  simulatePolicy = (id: string, subject: m.PolicySubject) => this.post<m.Simulation>(`/policies/${id}/simulate`, subject);
  conflicts = () => this.get<m.Conflict[]>('/policies/conflicts');
  exportPolicies = () => this.get<m.PolicyExchange>('/policies/export');
  importPolicies = (exchange: m.PolicyExchange) => this.post<m.Policy[]>('/policies/import', exchange);

  riskModel = () => this.get<m.RiskModel>('/risks/model');
  risks = (page: m.PageRequest) => this.get<m.Page<m.RiskRecord>>('/risks', { ...page });
  assessRisk = (body: { data: m.ExposedData[]; records: number; exposure: m.Exposure }) => this.post<m.RiskRecord>('/risks/assess', body);

  controls = () => this.get<m.Control[]>('/compliance/controls');
  saveControl = (code: string, body: { enabled: boolean; status?: m.ControlStatus; evidence?: string }) => this.put<m.Control>(`/compliance/controls/${code}`, body);
  assessCompliance = () => this.post<m.ComplianceAssessment>('/compliance/assessments', null);
  assessments = (page: m.PageRequest) => this.get<m.Page<m.ComplianceAssessment>>('/compliance/assessments', { ...page });

  audit = (filter: m.AuditFilter, page: m.PageRequest) => this.get<m.Page<m.AuditEvent>>('/audit', { ...filter, ...page });
  verifyAudit = () => this.get<m.Verification>('/audit/verification');
  exportAudit = (filter: m.AuditFilter, as: string, english: boolean) => this.download('/audit/export', { ...filter, as, english });
  reports = (page: m.PageRequest) => this.get<m.Page<m.Report>>('/reports', { ...page });
  createReport = (body: m.ReportRequest) => this.post<m.Report>('/reports', body);
  downloadReport = (id: string) => this.download(`/reports/${id}/download`);

  scenarios = () => this.get<m.Scenario[]>('/scenarios');
  openScenario = (id: string) => this.get<m.OpenedScenario>(`/scenarios/${id}`);
  evaluate = (id: string, identifiedFields: string[], choices: Partial<Record<m.DataType, m.Technique>>) => this.post<m.Evaluation>(`/scenarios/${id}/evaluate`, { identifiedFields, choices });
  samples = () => this.get<m.Sample[]>('/samples');
  sample = (name: string) => this.http.get(`${V1}/samples/${name}`, { responseType: 'blob' });

  preferences = () => this.http.get<m.Preferences | null>(`${V1}/preferences`, { context: new HttpContext().set(SILENT, true) });
  savePreferences = (preferences: m.Preferences) => this.http.put<m.Preferences>(`${V1}/preferences`, preferences, { context: new HttpContext().set(SILENT, true) });

  private get = <T>(path: string, params: Params = {}) => this.http.get<T>(V1 + path, { params });
  private post = <T>(path: string, body: unknown) => this.http.post<T>(V1 + path, body);
  private put = <T>(path: string, body: unknown) => this.http.put<T>(V1 + path, body);
  private delete = (path: string) => this.http.delete<void>(V1 + path);

  private download = (path: string, params: Params = {}) => this.http.get(V1 + path, { params, responseType: 'blob', observe: 'response' }).pipe(
    tap((response) => saveAs(response.body!, /filename="([^"]+)"/.exec(response.headers.get('Content-Disposition') ?? '')?.[1] ?? 'datashield')));
}

function form(file: File): FormData {
  const data = new FormData();
  data.append('file', file);
  return data;
}

export function saveAs(content: Blob, name: string): void {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(content);
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 10_000);
}
