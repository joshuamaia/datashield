import { getMetadataStorage } from 'class-validator';
import { SwaggerModule } from '@nestjs/swagger';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import * as contracts from '../src/features/contracts';
import * as dto from '../src/features/requests.dto';
import { type Stack, startStack } from './harness';

interface Schema { $ref?: string; enum?: string[]; properties?: Record<string, Schema>; items?: Schema; type?: string }
interface Document { paths: Record<string, Record<string, { requestBody?: { content: Record<string, { schema: Schema }> }; parameters?: { name: string; in: string }[] }>>; components: { schemas: Record<string, Schema> } }

/** Published by the backend tests (OpenApiIT); see scripts/update-openapi.sh. */
const api = JSON.parse(readFileSync(join(__dirname, '../../docs/openapi/backend.json'), 'utf8')) as Document;
const anonymous = (path: string) => path.replace(/\{\w+\}/g, '{}');
const backend = new Map(Object.entries(api.paths).map(([path, operations]) => [anonymous(path), operations]));
const resolve = (schema?: Schema): Schema | undefined => (schema?.$ref ? api.components.schemas[schema.$ref.split('/').at(-1)!] : schema);

describe('contract with the backend', () => {
  let stack: Stack;
  let routes: Document;
  beforeAll(async () => {
    stack = await startStack();
    routes = SwaggerModule.createDocument(stack.app, { openapi: '3.0.0', info: { title: '', version: '' } }) as unknown as Document;
  });
  afterAll(() => stack.stop());

  it('forwards only to operations that exist', () => {
    const missing = Object.entries(routes.paths).filter(([path]) => path.startsWith('/api/'))
      .flatMap(([path, operations]) => Object.keys(operations).filter((method) => !backend.get(anonymous(path))?.[method]).map((method) => `${method} ${path}`));
    expect(missing).toEqual([]);
  });

  it('offers every operation of the backend, except the session record it uses itself', () => {
    const offered = new Map(Object.entries(routes.paths).map(([path, operations]) => [anonymous(path), operations]));
    const absent = [...backend].flatMap(([path, operations]) => Object.keys(operations).filter((method) => !offered.get(path)?.[method]).map((method) => `${method} ${path}`));
    expect(absent).toEqual(['post /api/v1/audit/sessions']);
  });

  const BODIES: [string, string, new () => object][] = [
    ['post', '/api/v1/scans', dto.ScanRequest], ['post', '/api/v1/protection/text', dto.ProtectTextRequest],
    ['patch', '/api/v1/scans/{}/findings/{}/classification', dto.ReclassifyRequest], ['post', '/api/v1/detection-rules', dto.DetectionRuleRequest],
    ['post', '/api/v1/detection-rules/test', dto.TestRuleRequest], ['post', '/api/v1/classifications', dto.ClassifyRequest],
    ['put', '/api/v1/classifications/matrix/{}', dto.MatrixRuleRequest], ['post', '/api/v1/protection/masking', dto.MaskingRequest],
    ['post', '/api/v1/protection/anonymization', dto.TransformRequest], ['post', '/api/v1/protection/dataset', dto.DatasetRequest],
    ['post', '/api/v1/crypto/keys', dto.KeyRequest], ['post', '/api/v1/crypto/encrypt', dto.CipherRequest], ['post', '/api/v1/crypto/base64', dto.EncodingRequest],
    ['post', '/api/v1/crypto/hash', dto.HashRequest], ['post', '/api/v1/crypto/verify', dto.VerifyHashRequest], ['post', '/api/v1/crypto/avalanche', dto.AvalancheRequest],
    ['post', '/api/v1/crypto/passwords/hash', dto.PasswordRequest], ['post', '/api/v1/crypto/passwords/verify', dto.PasswordVerifyRequest],
    ['post', '/api/v1/crypto/legacy', dto.TextRequest], ['post', '/api/v1/crypto/low-entropy', dto.CpfRequest], ['post', '/api/v1/policies', dto.PolicyRequest],
    ['post', '/api/v1/policies/import', dto.PolicyImportRequest], ['post', '/api/v1/policies/{}/simulate', dto.SimulationRequest], ['post', '/api/v1/risks/assess', dto.RiskRequest],
    ['put', '/api/v1/compliance/controls/{}', dto.ControlRequest], ['post', '/api/v1/reports', dto.ReportRequest], ['post', '/api/v1/scenarios/{}/evaluate', dto.EvaluateRequest],
    ['put', '/api/v1/preferences', dto.PreferencesRequest],
  ];

  it.each(BODIES)('%s %s accepts the same fields', (method, path, type) => {
    const schema = resolve(backend.get(path)?.[method].requestBody?.content['application/json'].schema);
    const declared = new Set(getMetadataStorage().getTargetValidationMetadatas(type, '', true, false).map((m) => m.propertyName));
    expect([...declared].sort()).toEqual(Object.keys(schema!.properties!).sort());
  });

  it('knows the same vocabulary', () => {
    const published = new Set<string>();
    const visit = (value: unknown): void => {
      if (Array.isArray(value)) value.forEach(visit);
      else if (value && typeof value === 'object') {
        const values = (value as Schema).enum;
        if (Array.isArray(values)) published.add([...values].sort().join());
        Object.values(value).forEach(visit);
      }
    };
    visit(api);
    // MASK_MODES and the others are compared as whole sets: an extra or a missing value fails.
    const unknown = Object.entries(contracts).filter(([, values]) => !published.has([...values].sort().join())).map(([name]) => name);
    expect(unknown).toEqual([]);
  });
});
