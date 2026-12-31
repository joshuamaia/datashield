/** Vocabulary shared with the backend. The contract test compares it with the OpenAPI document of the API. */
export const DATA_TYPES = ['CPF', 'CNPJ', 'PERSON_NAME', 'EMAIL', 'PHONE', 'CEP', 'ADDRESS', 'BIRTH_DATE', 'AGE', 'DEMOGRAPHIC_ATTRIBUTE', 'CREDIT_CARD', 'PIX_KEY',
  'FINANCIAL_DATA', 'HEALTH_DATA', 'IP_ADDRESS', 'URL', 'JWT', 'ACCESS_TOKEN', 'API_KEY', 'CREDENTIAL', 'CUSTOM'] as const;
export const TECHNIQUES = ['NONE', 'HASH_SHA256', 'MASK_PARTIAL', 'GENERALIZE', 'PSEUDONYMIZE_HMAC', 'TOKENIZE', 'SYNTHETIC', 'ENCRYPT_AES_GCM', 'MASK_FULL', 'SUPPRESS'] as const;
export const LEVELS = ['PUBLIC', 'INTERNAL', 'CONFIDENTIAL', 'RESTRICTED'] as const;
export const EXPOSURES = ['RESTRICTED_ACCESS', 'INTERNAL', 'PARTNER', 'PUBLIC'] as const;
export const PURPOSES = ['INTERNAL_OPERATION', 'ANALYTICS', 'SUPPORT', 'TESTING', 'MARKETING', 'PARTNER_SHARING'] as const;
export const FORMATS = ['CSV', 'JSON', 'XML', 'XLSX', 'TXT'] as const;
export const CIPHERS = ['AES_256_GCM', 'RSA_OAEP_SHA256', 'HYBRID_RSA_AES'] as const;
export const HASHES = ['SHA_256', 'SHA_384', 'SHA_512'] as const;
export const PASSWORD_SCHEMES = ['ARGON2ID', 'BCRYPT'] as const;
export const MASK_MODES = ['TYPE_DEFAULT', 'FULL', 'KEEP_PREFIX', 'KEEP_SUFFIX', 'KEEP_BOTH', 'POSITIONS'] as const;
export const POLICY_STATUS = ['DRAFT', 'ACTIVE', 'INACTIVE'] as const;
export const CONDITION_ATTRIBUTES = ['DATA_TYPE', 'CATEGORY', 'CLASSIFICATION', 'FIELD_NAME', 'PURPOSE', 'CONFIDENCE'] as const;
export const CONDITION_OPERATORS = ['EQUALS', 'NOT_EQUALS', 'IN', 'CONTAINS', 'AT_LEAST'] as const;
export const CONTROL_STATUS = ['NOT_ASSESSED', 'NOT_IMPLEMENTED', 'PARTIAL', 'IMPLEMENTED', 'NOT_APPLICABLE'] as const;
export const REPORT_TYPES = ['CONSOLIDATED', 'ANALYSIS', 'COMPARISON', 'COMPLIANCE'] as const;
export const REPORT_FORMATS = ['CSV', 'PDF', 'JSON'] as const;
export const OUTCOMES = ['SUCCESS', 'FAILURE', 'DENIED', 'CANCELLED'] as const;
export const THEMES = ['SYSTEM', 'LIGHT', 'DARK'] as const;
export const LANGUAGES = ['PT_BR', 'EN_US'] as const;
