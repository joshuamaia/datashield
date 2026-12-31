import { globSync, readFileSync } from 'node:fs';
import en from '../../public/i18n/en.json';
import pt from '../../public/i18n/pt-BR.json';
import * as models from '../app/core/models';

const sources = globSync('src/app/**/*.{ts,html}').filter((file) => !file.endsWith('.spec.ts')).map((file) => readFileSync(file, 'utf8'));
const flatten = (value: object, prefix = ''): Record<string, string> => Object.assign({}, ...Object.entries(value).map(([key, v]) => (typeof v === 'string' ? { [prefix + key]: v } : flatten(v as object, `${prefix}${key}.`))));
const ptKeys = flatten(pt);
const enKeys = flatten(en);
const code = sources.join('\n');

describe('translations', () => {
  it('cover the same keys in both languages', () => { expect(Object.keys(ptKeys).sort()).toEqual(Object.keys(enKeys).sort()); });

  it('use the same parameters in both languages', () => {
    const parameters = (text: string) => (text.match(/\{\{?\w+\}?\}/g) ?? []).sort();
    for (const key of Object.keys(ptKeys)) expect(parameters(ptKeys[key]), key).toEqual(parameters(enKeys[key]));
  });

  it('exist for every key written in the code', () => {
    const used = [...code.matchAll(/'((?:nav|common|welcome|forbidden|notFound|dashboard|scanner|rules|classification|files|changes|masking|anonymization|k|crypto|hashing|policies|risk|compliance|audit|reports|playground|errors)\.[A-Za-z0-9_.]*[A-Za-z0-9_])'/g)].map((m) => m[1]);
    expect(used.length).toBeGreaterThan(200);
    expect([...new Set(used)].filter((key) => !(key in ptKeys))).toEqual([]);
  });

  it.each([
    ['DataType', models.DATA_TYPES], ['Technique', models.TECHNIQUES], ['TechniqueText', models.TECHNIQUES], ['Level', models.LEVELS], ['LevelText', models.LEVELS], ['Exposure', models.EXPOSURES],
    ['Purpose', models.PURPOSES], ['Format', models.FORMATS], ['Category', models.CATEGORIES], ['RiskLevel', models.RISK_LEVELS], ['Role', models.ROLES], ['Cipher', models.CIPHERS], ['Hash', models.HASHES],
    ['Attribute', models.CONDITION_ATTRIBUTES], ['ControlStatus', models.CONTROL_STATUS],
  ])('name every value of %s', (group, values) => { for (const value of values) expect(ptKeys, `${group}.${value}`).toHaveProperty([`${group}.${value}`]); });
});
