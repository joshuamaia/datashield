import { Type } from 'class-transformer';
import {
  ArrayMaxSize, ArrayNotEmpty, Equals, IsArray, IsBoolean, IsDateString, IsIn, IsInt, IsNotEmpty, IsObject, IsOptional, IsString, IsUUID, Length, Matches, Max, MaxLength, Min,
  MinLength, ValidateNested,
} from 'class-validator';
import * as c from './contracts.js';

const Flag = () => (target: object, key: string) => { Type(() => String)(target, key); IsIn(['true', 'false'])(target, key); };

// ---- Queries. Values stay as text when they are only forwarded.

export class PageQuery {
  @IsOptional() @Type(() => Number) @IsInt() @Min(0) @Max(100_000) page?: number;
  @IsOptional() @Type(() => Number) @IsInt() @Min(1) @Max(100) size?: number;
}

export class PolicyQuery extends PageQuery {
  @IsOptional() @IsIn(c.POLICY_STATUS) status?: string;
}

export class DashboardQuery {
  @IsOptional() @Type(() => Number) @IsInt() @Min(1) @Max(365) days?: number;
  @IsOptional() @Flag() allUsers?: string;
}

export class AuditQuery extends PageQuery {
  @IsOptional() @MaxLength(100) text?: string;
  @IsOptional() @Matches(/^[A-Z_]{3,60}$/) operation?: string;
  @IsOptional() @IsIn(c.OUTCOMES) outcome?: string;
  @IsOptional() @IsDateString() from?: string;
  @IsOptional() @IsDateString() to?: string;
  @IsOptional() @IsUUID() processingId?: string;
}

export class AuditExportQuery extends AuditQuery {
  @IsIn(c.REPORT_FORMATS) as: string;
  @IsOptional() @Flag() english?: string;
}

export class UploadQuery {
  @IsOptional() @IsIn(c.PURPOSES) purpose?: string;
  @IsOptional() @IsIn(c.EXPOSURES) exposure?: string;
  @IsOptional() @Flag() protectUnmatched?: string;
}

export class FileHashQuery {
  @IsOptional() @IsIn(c.HASHES) algorithm?: string;
  @IsOptional() @Matches(/^[0-9a-fA-F]{0,128}$/) expected?: string;
}

// ---- Scanner

export class ScanRequest {
  @IsOptional() @IsString() @MaxLength(200) label?: string;
  @IsString() @IsNotEmpty() @MaxLength(500_000) text: string;
  @IsOptional() @IsIn(c.FORMATS) format?: string;
  @IsOptional() @IsIn(c.EXPOSURES) exposure?: string;
}

export class ProtectTextRequest {
  @IsString() @IsNotEmpty() @MaxLength(500_000) text: string;
  @IsOptional() @IsIn(c.FORMATS) format?: string;
  @IsOptional() @IsIn(c.PURPOSES) purpose?: string;
  @IsOptional() @IsIn(c.EXPOSURES) exposure?: string;
  @IsOptional() @IsBoolean() protectUnmatched?: boolean;
}

export class ReclassifyRequest {
  @IsIn(c.LEVELS) level: string;
  @IsString() @Length(5, 500) reason: string;
}

export class DetectionRuleRequest {
  @IsString() @Length(1, 120) name: string;
  @IsOptional() @IsString() @MaxLength(500) description?: string;
  @IsString() @Length(1, 200) pattern: string;
  @IsOptional() @IsString() @MaxLength(80) fieldHint?: string;
  @IsInt() @Min(1) @Max(100) confidence: number;
  @IsIn(c.LEVELS) classification: string;
  @IsBoolean() enabled: boolean;
}

export class TestRuleRequest {
  @ValidateNested() @Type(() => DetectionRuleRequest) @IsObject() rule: DetectionRuleRequest;
  @IsString() @MaxLength(10_000) sample: string;
}

// ---- Classification

export class ClassifyRequest {
  @ArrayNotEmpty() @ArrayMaxSize(50) @IsIn(c.DATA_TYPES, { each: true }) dataTypes: string[];
}

export class MatrixRuleRequest {
  @IsIn(c.LEVELS) level: string;
  @IsString() @Length(5, 500) justification: string;
}

// ---- Protection laboratories

export class ItemRequest {
  @IsString() @MaxLength(2_000) value: string;
  @IsIn(c.DATA_TYPES) type: string;
}

export class MaskingConfigRequest {
  @IsOptional() @IsIn(c.MASK_MODES) mode?: string;
  @IsInt() @Min(0) @Max(100) visibleStart: number;
  @IsInt() @Min(0) @Max(100) visibleEnd: number;
  @IsOptional() @IsString() @MaxLength(200) positions?: string;
  @IsOptional() @IsString() @Length(1, 1) maskCharacter?: string;
  @IsOptional() @IsBoolean() preserveFormat?: boolean;
}

export class MaskingRequest {
  @ArrayNotEmpty() @ArrayMaxSize(200) @ValidateNested({ each: true }) @Type(() => ItemRequest) items: ItemRequest[];
  @IsOptional() @ValidateNested() @Type(() => MaskingConfigRequest) config?: MaskingConfigRequest;
}

export class TransformRequest {
  @ArrayNotEmpty() @ArrayMaxSize(200) @ValidateNested({ each: true }) @Type(() => ItemRequest) items: ItemRequest[];
  @IsIn(c.TECHNIQUES) technique: string;
  @IsInt() @Min(0) @Max(3) level: number;
  @IsOptional() @IsString() @MaxLength(60) scope?: string;
}

/** Column names are free text, so rows and columns are maps; the backend validates each entry. */
export class DatasetRequest {
  @ArrayNotEmpty() @ArrayMaxSize(1_000) @IsObject({ each: true }) rows: Record<string, string>[];
  @IsObject() columns: Record<string, object>;
  @ArrayNotEmpty() @ArrayMaxSize(10) @IsString({ each: true }) quasiIdentifiers: string[];
  @IsInt() @Min(2) @Max(100) targetK: number;
}

// ---- Cryptography laboratories

export class KeyRequest { @IsIn(c.CIPHERS) algorithm: string; }

export class CipherRequest {
  @IsIn(c.CIPHERS) algorithm: string;
  @IsUUID() keyId: string;
  @IsString() @IsNotEmpty() @MaxLength(200_000) content: string;
}

export class EncodingRequest {
  @IsString() @MaxLength(50_000) content: string;
  @IsBoolean() decode: boolean;
}

export class HashRequest {
  @IsOptional() @IsIn(c.HASHES) algorithm?: string;
  @IsString() @MaxLength(50_000) content: string;
  @IsOptional() @IsString() @Length(8, 200) secret?: string;
}

export class VerifyHashRequest {
  @IsIn(c.HASHES) algorithm: string;
  @IsString() @MaxLength(50_000) content: string;
  @IsOptional() @IsString() @Length(8, 200) secret?: string;
  @IsString() @Length(1, 128) expected: string;
}

export class AvalancheRequest {
  @IsIn(c.HASHES) algorithm: string;
  @IsString() @MaxLength(50_000) first: string;
  @IsString() @MaxLength(50_000) second: string;
}

export class PasswordRequest {
  @IsIn(c.PASSWORD_SCHEMES) scheme: string;
  @IsString() @Length(1, 72) password: string;
}

export class PasswordVerifyRequest {
  @IsString() @Length(1, 72) password: string;
  @IsString() @Length(1, 300) hash: string;
}

export class TextRequest { @IsString() @MaxLength(10_000) content: string; }

export class CpfRequest { @Matches(/^\d{3}\.?\d{3}\.?\d{3}-?\d{2}$/) cpf: string; }

// ---- Policies

export class ConditionRequest {
  @IsIn(c.CONDITION_ATTRIBUTES) attribute: string;
  @IsIn(c.CONDITION_OPERATORS) operator: string;
  @ArrayNotEmpty() @ArrayMaxSize(30) @IsString({ each: true }) @MaxLength(100, { each: true }) values: string[];
}

export class ActionRequest {
  @IsIn(c.TECHNIQUES) technique: string;
  @IsInt() @Min(0) @Max(3) generalizationLevel: number;
}

export class DefinitionRequest {
  @IsIn(['ALL', 'ANY']) logic: string;
  @ArrayNotEmpty() @ArrayMaxSize(10) @ValidateNested({ each: true }) @Type(() => ConditionRequest) conditions: ConditionRequest[];
  @IsObject() @ValidateNested() @Type(() => ActionRequest) action: ActionRequest;
}

export class PolicyRequest {
  @IsString() @Length(1, 120) name: string;
  @IsOptional() @IsString() @MaxLength(500) description?: string;
  @IsInt() @Min(0) @Max(1000) priority: number;
  @IsObject() @ValidateNested() @Type(() => DefinitionRequest) definition: DefinitionRequest;
  @IsOptional() @IsInt() lockVersion?: number;
}

export class PolicyImportRequest {
  @Equals(1) formatVersion: number;
  @IsArray() @ArrayNotEmpty() @ArrayMaxSize(100) @ValidateNested({ each: true }) @Type(() => PolicyRequest) policies: PolicyRequest[];
}

export class SimulationRequest {
  @IsIn(c.DATA_TYPES) dataType: string;
  @IsIn(c.LEVELS) classification: string;
  @IsOptional() @IsString() @MaxLength(80) fieldName?: string;
  @IsOptional() @IsIn(c.PURPOSES) purpose?: string;
  @IsInt() @Min(0) @Max(100) confidence: number;
}

// ---- Risk, compliance, reports, playground, preferences

export class ExposedDataRequest {
  @IsIn(c.DATA_TYPES) type: string;
  @IsIn(c.LEVELS) level: string;
  @IsInt() @Min(1) @Max(100_000_000) occurrences: number;
  @IsOptional() @IsIn(c.TECHNIQUES) technique?: string;
}

export class RiskRequest {
  @ArrayNotEmpty() @ArrayMaxSize(100) @ValidateNested({ each: true }) @Type(() => ExposedDataRequest) data: ExposedDataRequest[];
  @IsInt() @Min(0) records: number;
  @IsIn(c.EXPOSURES) exposure: string;
}

export class ControlRequest {
  @IsBoolean() enabled: boolean;
  @IsOptional() @IsIn(c.CONTROL_STATUS) status?: string;
  @IsOptional() @IsString() @MaxLength(2_000) evidence?: string;
}

export class ReportRequest {
  @IsIn(c.REPORT_TYPES) type: string;
  @IsIn(c.REPORT_FORMATS) format: string;
  @IsOptional() @IsBoolean() english?: boolean;
  @IsOptional() @IsUUID() analysisId?: string;
  @IsOptional() @IsUUID() otherAnalysisId?: string;
  @IsOptional() @IsUUID() assessmentId?: string;
}

export class EvaluateRequest {
  @IsArray() @ArrayMaxSize(100) @IsString({ each: true }) @MinLength(1, { each: true }) @MaxLength(100, { each: true }) identifiedFields: string[];
  /** Technique chosen for each data type. */
  @IsObject() choices: Record<string, string>;
}

export class PreferencesRequest {
  @IsIn(c.THEMES) theme: string;
  @IsIn(c.LANGUAGES) language: string;
}
