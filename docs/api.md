# API

The browser talks to the BFF at `http://localhost:4200` (or directly at `:3000`). The backend has the same paths under
`/api/v1`, accepts access tokens instead of cookies and is not published by default.

- Interactive documentation: <http://localhost:3000/docs>
- Backend contract: [`docs/openapi/backend.json`](openapi/backend.json)
- Postman: [`docs/postman/datashield.postman_collection.json`](postman/datashield.postman_collection.json)

## Session

| Method and path | Purpose |
|---|---|
| `GET /auth/login?returnTo=/dashboard&lang=en` | Starts the sign-in |
| `GET /auth/callback` | Return from Keycloak |
| `GET /auth/me` | User, profiles and CSRF token |
| `POST /auth/logout` | Ends the session here and in Keycloak |

Every request that changes something needs the header `X-CSRF-Token` with the token of `/auth/me`.

## Endpoints

Profiles: **A** administrator, **S** security analyst, **U** auditor, **V** viewer.

| Path under `/api/v1` | Methods | Profiles |
|---|---|---|
| `/dashboard` | GET | all |
| `/scans`, `/scans/{id}`, `/scans/{id}/findings` | GET, POST, DELETE | A S |
| `/scans/{id}/findings/{findingId}/classification` | PATCH | A S |
| `/detection-rules`, `/detection-rules/{id}`, `/detection-rules/test` | GET, POST, PUT, DELETE | A S |
| `/files` | POST multipart | A S |
| `/jobs`, `/jobs/{id}` and `/cancel`, `/events`, `/preview`, `/download` | GET, POST, DELETE | A S |
| `/protection/text` | POST | A S |
| `/protection/masking`, `/anonymization`, `/pseudonymization`, `/dataset` | POST | all |
| `/crypto/**` | GET, POST, DELETE | all |
| `/classifications`, `/classifications/matrix` | GET, POST | all |
| `/classifications/matrix/{type}` | PUT | A S |
| `/policies`, `/policies/{id}`, `/versions`, `/conflicts`, `/export` | GET | all |
| `/policies` and `/{id}`, `/activate`, `/deactivate`, `/duplicate`, `/simulate`, `/import` | POST, PUT | A S |
| `/risks`, `/risks/model` | GET | all |
| `/risks/assess` | POST | A S |
| `/compliance/controls`, `/compliance/assessments` | GET | all |
| `/compliance/controls/{code}`, `/compliance/assessments` | PUT, POST | A S |
| `/reports`, `/reports/{id}/download` | GET, POST | A S U |
| `/audit`, `/audit/verification`, `/audit/export` | GET | A U |
| `/scenarios`, `/scenarios/{id}`, `/scenarios/{id}/evaluate` | GET, POST | all |
| `/samples`, `/samples/{name}` | GET | all |
| `/preferences` | GET, PUT | all |

## Errors

RFC 9457, always with a stable `code` and the correlation identifier. Rejected values are never repeated.

```json
{
  "type": "about:blank",
  "status": 400,
  "title": "Bad Request",
  "code": "VALIDATION_ERROR",
  "detail": "The request is invalid",
  "errors": [{ "field": "exposure", "message": "exposure must be one of the following values: RESTRICTED_ACCESS, INTERNAL, PARTNER, PUBLIC" }],
  "correlationId": "37dcd290-3a0f-4cd5-b782-5f7dec40c616"
}
```

## cURL

Sign in with the browser, copy the value of the cookie `datashield.sid` and keep it in a variable.

```bash
BASE=http://localhost:4200
COOKIE='datashield.sid=<value>'
CSRF=$(curl -s -b "$COOKIE" $BASE/auth/me | sed -E 's/.*"csrfToken":"([^"]+)".*/\1/')

# Analyse a text
curl -s -b "$COOKIE" -H "X-CSRF-Token: $CSRF" -H 'Content-Type: application/json' $BASE/api/v1/scans \
  -d '{"label":"Example","text":"CPF 529.982.247-25","format":"TXT","exposure":"PARTNER"}'

# Protect a file, follow it and download the result
curl -s -b "$COOKIE" -H "X-CSRF-Token: $CSRF" -F file=@samples/customers.csv "$BASE/api/v1/files?purpose=ANALYTICS&exposure=INTERNAL"
curl -N -b "$COOKIE" $BASE/api/v1/jobs/<id>/events
curl -OJ -b "$COOKIE" $BASE/api/v1/jobs/<id>/download

# Calculate a risk
curl -s -b "$COOKIE" -H "X-CSRF-Token: $CSRF" -H 'Content-Type: application/json' $BASE/api/v1/risks/assess \
  -d '{"records":1000,"exposure":"PARTNER","data":[{"type":"CPF","level":"RESTRICTED","occurrences":1000,"technique":"NONE"}]}'

# Verify the audit chain
curl -s -b "$COOKIE" $BASE/api/v1/audit/verification
```

The number `529.982.247-25` is a well-known example with valid check digits.

`node scripts/postman.mjs --run` signs in and sends every request of the collection to the running stack.
