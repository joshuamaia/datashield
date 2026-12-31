export const ROLES = ['ADMIN', 'SECURITY_ANALYST', 'AUDITOR', 'VIEWER'] as const;
export type Role = (typeof ROLES)[number];
export const DATA_TYPES = ['CPF', 'CNPJ', 'PERSON_NAME', 'EMAIL', 'PHONE', 'CEP', 'ADDRESS', 'BIRTH_DATE', 'AGE', 'DEMOGRAPHIC_ATTRIBUTE', 'CREDIT_CARD', 'PIX_KEY',
  'FINANCIAL_DATA', 'HEALTH_DATA', 'IP_ADDRESS', 'URL', 'JWT', 'ACCESS_TOKEN', 'API_KEY', 'CREDENTIAL', 'CUSTOM'] as const;
export type DataType = (typeof DATA_TYPES)[number];
export const TECHNIQUES = ['NONE', 'MASK_PARTIAL', 'MASK_FULL', 'SUPPRESS', 'GENERALIZE', 'SYNTHETIC', 'PSEUDONYMIZE_HMAC', 'TOKENIZE', 'HASH_SHA256', 'ENCRYPT_AES_GCM'] as const;
export type Technique = (typeof TECHNIQUES)[number];
export const LEVELS = ['PUBLIC', 'INTERNAL', 'CONFIDENTIAL', 'RESTRICTED'] as const;
export type Level = (typeof LEVELS)[number];
export const EXPOSURES = ['RESTRICTED_ACCESS', 'INTERNAL', 'PARTNER', 'PUBLIC'] as const;
export type Exposure = (typeof EXPOSURES)[number];
export const PURPOSES = ['INTERNAL_OPERATION', 'ANALYTICS', 'SUPPORT', 'TESTING', 'MARKETING', 'PARTNER_SHARING'] as const;
export type Purpose = (typeof PURPOSES)[number];
export const FORMATS = ['TXT', 'CSV', 'JSON', 'XML', 'XLSX'] as const;
export type Format = (typeof FORMATS)[number];
export const CATEGORIES = ['IDENTIFIER', 'CONTACT', 'FINANCIAL', 'HEALTH', 'SECRET', 'LOCATION', 'NETWORK', 'DEMOGRAPHIC', 'CUSTOM'] as const;
export const RISK_LEVELS = ['LOW', 'MODERATE', 'HIGH', 'CRITICAL'] as const;
export type RiskLevel = (typeof RISK_LEVELS)[number];

export interface LocalizedText { pt: string; en: string }
export interface Page<T> { items: T[]; total: number; page: number; size: number }
export interface PageRequest { page: number; size: number }
export interface Me { username: string; name: string; roles: Role[]; csrfToken: string }
export interface Problem { status: number; code: string; detail: string; correlationId?: string; errors?: { field: string; message: string }[] }

export interface Count { key: string; count: number }
export interface Dashboard {
  totals: { analyses: number; findings: number; confirmed: number; protectedCount: number; records: number; averageInitialRisk: number | null; averageResidualRisk: number | null };
  byType: Count[]; byLevel: Count[]; techniques: Count[]; jobs: Count[];
  timeline: { date: string; analyses: number; findings: number; initialRisk: number | null; residualRisk: number | null }[];
  recent: { id: string; source: string; label: string; level: Level; findings: number; protectedCount: number; initialRisk: number; residualRisk: number; createdAt: string }[];
}

export interface Factor { factor: string; weight: number; initialPoints: number; residualPoints: number }
export interface ExposedData { type: DataType; level: Level; occurrences: number; technique: Technique }
export interface Assessment {
  modelVersion: string; initialScore: number; initialLevel: RiskLevel; residualScore: number; residualLevel: RiskLevel; factors: Factor[];
  recommendations: { data: ExposedData; technique: Technique }[]; impacts: { technique: Technique; score: number; reduction: number }[];
}
export interface Analysis {
  id: string; source: 'TEXT' | 'FILE'; label: string; format: Format; records: number; level: Level; justification: LocalizedText; correlationId: string; durationMs: number; createdAt: string;
  summary: { total: number; confirmed: number; possible: number; protectedCount: number; initialRisk: number; residualRisk: number; byType: Partial<Record<DataType, number>>; byLevel: Partial<Record<Level, number>>; techniques: Partial<Record<Technique, number>> };
}
export interface Finding {
  id: string; type: DataType; line: number; column: number; fieldName: string | null; maskedValue: string | null; confidence: number; method: string; confirmed: boolean; ruleId: string;
  suggestedLevel: Level; level: Level; justification: LocalizedText | null; recommended: Technique; applied: Technique | null; overrideReason: string | null; overriddenBy: string | null;
}
export interface ScanResult { analysis: Analysis; findings: Finding[]; truncated: boolean; risk: Assessment }
export interface PreviewRow { line: number; column: number; field: string | null; type: DataType; technique: Technique; original: string; result: string; policy: string | null }
export interface ProtectedText { content: string; findings: number; protectedCount: number; changes: PreviewRow[]; encryptionKeyId: string | null; risk: Assessment }

export interface DetectionRuleDraft { name: string; description: string | null; pattern: string; fieldHint: string | null; confidence: number; classification: Level; enabled: boolean }
export interface DetectionRule extends DetectionRuleDraft { id: string; createdAt: string; updatedAt: string }

export interface MatrixRule { dataType: DataType; category: string; level: Level; justification: LocalizedText; updatedBy: string; updatedAt: string }
export interface Classification { level: Level; justification: LocalizedText; items: { dataType: DataType; level: Level; justification: LocalizedText }[] }

export interface Item { value: string; type: DataType }
export interface MaskingConfig { mode: string; visibleStart: number; visibleEnd: number; positions: string; maskCharacter: string; preserveFormat: boolean }
export interface Values { results: string[]; notice: LocalizedText }
export interface KReport { k: number; targetK: number; satisfied: boolean; records: number; classes: number; uniqueRecords: number; recordsAtRisk: number; maxRisk: number; averageRisk: number; classSizes: Record<string, number> }
export type Row = Record<string, string>;
export interface DatasetColumn { type: DataType; technique: Technique; level: number }
export interface DatasetResult { rows: Row[]; before: KReport; after: KReport; notice: LocalizedText }

export const CIPHERS = ['AES_256_GCM', 'RSA_OAEP_SHA256', 'HYBRID_RSA_AES'] as const;
export type Cipher = (typeof CIPHERS)[number];
export const HASHES = ['SHA_256', 'SHA_384', 'SHA_512'] as const;
export type Hash = (typeof HASHES)[number];
export interface KeyInfo { id: string; algorithm: Cipher; keyBits: number; publicKeyPem: string | null; createdAt: string; expiresAt: string }
export interface CipherResult { algorithm: Cipher; keyId: string; keyBits: number; output: string; inputBytes: number; outputBytes: number; elapsedNanos: number }
export interface HashResult { algorithm: string; hash: string; bits: number; elapsedNanos: number }
export interface Avalanche { first: string; second: string; differentBits: number; totalBits: number; percentage: number }
export interface PasswordResult { scheme: string; first: string; second: string; elapsedNanos: number }
export interface Benchmark { algorithm: string; iterations: number; averageMicros: number }
export interface BruteForce { recovered: boolean; attempts: number; elapsedNanos: number; fullSpaceSeconds: number }

export type JobStatus = 'RECEIVED' | 'VALIDATING' | 'SCANNING' | 'CLASSIFYING' | 'PROTECTING' | 'GENERATING_OUTPUT' | 'COMPLETED' | 'FAILED' | 'CANCELLED';
export interface Job {
  id: string; fileLabel: string; format: Format; sizeBytes: number; purpose: Purpose; exposure: Exposure; status: JobStatus; progress: number; processedUnits: number; totalUnits: number;
  errorCode: string | null; analysisId: string | null; encryptionKeyId: string | null; policies: string | null; downloadable: boolean; createdAt: string; finishedAt: string | null; expiresAt: string | null;
}
export const terminal = (status: JobStatus) => status === 'COMPLETED' || status === 'FAILED' || status === 'CANCELLED';

export const CONDITION_ATTRIBUTES = ['DATA_TYPE', 'CATEGORY', 'CLASSIFICATION', 'FIELD_NAME', 'PURPOSE', 'CONFIDENCE'] as const;
export type ConditionAttribute = (typeof CONDITION_ATTRIBUTES)[number];
export interface Condition { attribute: ConditionAttribute; operator: string; values: string[] }
export interface PolicyDefinition { logic: 'ALL' | 'ANY'; conditions: Condition[]; action: { technique: Technique; generalizationLevel: number } }
export interface PolicyDraft { name: string; description: string | null; priority: number; definition: PolicyDefinition; lockVersion?: number }
export interface Policy extends PolicyDraft { id: string; version: number; status: 'DRAFT' | 'ACTIVE' | 'INACTIVE'; owner: string; createdAt: string; updatedAt: string; lockVersion: number }
export interface PolicyVersion { id: string; version: number; name: string; priority: number; definition: PolicyDefinition; changedBy: string; createdAt: string }
export interface PolicySubject { dataType: DataType; classification: Level; fieldName: string | null; purpose: Purpose | null; confidence: number }
export interface Simulation { matches: boolean; winner: Policy | null; overridden: Policy[] }
export interface Conflict { winner: Policy; loser: Policy; example: PolicySubject; samePriority: boolean }
export interface PolicyExchange { formatVersion: 1; policies: PolicyDraft[] }

export interface RiskRecord { id: string; exposure: Exposure; records: number; assessment: Assessment; notice: LocalizedText; createdAt: string }
export interface RiskModel {
  version: string; weights: Record<string, number>; categories: Record<string, number>; levels: Record<Level, number>; exposures: Record<Exposure, number>; effectiveness: Record<Technique, number>;
  quantityCap: number; volumeCap: number;
}

export const CONTROL_STATUS = ['NOT_ASSESSED', 'NOT_IMPLEMENTED', 'PARTIAL', 'IMPLEMENTED', 'NOT_APPLICABLE'] as const;
export type ControlStatus = (typeof CONTROL_STATUS)[number];
export interface Control {
  code: string; principle: string; title: LocalizedText; description: LocalizedText; recommendation: LocalizedText; references: string; feature: string; automatic: boolean; enabled: boolean;
  status: ControlStatus; evidence: string | null; updatedBy: string; updatedAt: string;
}
export interface ComplianceAssessment {
  id: string; score: number; gaps: number; createdAt: string;
  results: { code: string; principle: string; title: LocalizedText; automatic: boolean; status: ControlStatus; evidence: string | null; recommendation: LocalizedText; gap: boolean }[];
}

export interface AuditEvent {
  sequence: number; id: string; occurredAt: string; username: string; operation: string; outcome: string; correlationId: string | null; processingId: string | null; policyVersion: string | null;
  occurrences: number | null; durationMs: number | null; metadata: Record<string, string>; previousHash: string; hash: string;
}
export interface AuditFilter { text?: string; operation?: string; outcome?: string; from?: string; to?: string }
export interface Verification { valid: boolean; eventsChecked: number; brokenAt: number | null; problem: string }
export interface Report { id: string; type: string; format: 'CSV' | 'PDF' | 'JSON'; title: string; createdAt: string }
export interface ReportRequest { type: string; format: string; english: boolean; analysisId?: string; otherAnalysisId?: string; assessmentId?: string }

export interface Scenario {
  id: string; number: number; title: LocalizedText; context: LocalizedText; objective: LocalizedText; explanation: LocalizedText; format: Format; sample: string; purpose: Purpose; exposure: Exposure;
  simulatedRecords: number; targetRisk: number; mustKeep: DataType[]; quasiIdentifiers: string[]; techniques: Technique[];
}
export interface Feedback { type: DataType; level: Level; technique: Technique; occurrences: number; rating: 'GOOD' | 'ACCEPTABLE' | 'WEAK' | 'EXCESSIVE' | 'UNPROTECTED' }
export interface OpenedScenario { scenario: Scenario; content: string; fields: string[]; data: Feedback[]; risk: Assessment }
export interface Evaluation {
  identification: { score: number; correct: string[]; missed: string[]; unexpected: string[] }; feedback: Feedback[]; risk: Assessment; output: string; changes: PreviewRow[];
  encryptionKeyId: string | null; kBefore: KReport | null; kAfter: KReport | null; riskReached: boolean; solved: boolean;
}
export interface Sample { name: string; extension: string; size: number }
export interface Preferences { theme: 'SYSTEM' | 'LIGHT' | 'DARK'; language: 'PT_BR' | 'EN_US' }
