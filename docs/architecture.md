# Architecture

## Containers

```mermaid
flowchart LR
  user([Browser])
  subgraph edge[edge network]
    web[Angular + Nginx<br/>:4200]
    kc[Keycloak<br/>:8180]
    bff[NestJS BFF<br/>:3000]
  end
  subgraph internal[internal network, no way out]
    api[Spring Boot API<br/>not published]
  end
  subgraph data[data network, no way out]
    db[(PostgreSQL<br/>not published)]
  end
  user --> web
  user -- sign in --> kc
  web -- /api, /auth --> bff
  bff -- OIDC --> kc
  bff -- REST + access token --> api
  api -- public keys --> kc
  api --> db
  kc --> db
```

All published ports listen on `127.0.0.1` only.

| Part | Responsible for | Not responsible for |
|---|---|---|
| Angular | Interface, forms, feedback, translations | Any security decision. Hiding a button is a courtesy |
| Nginx | Static files, CSP and other headers, same-origin proxy | |
| BFF | Session, CSRF, rate limit, profile check, input shape, streaming relay | Data protection rules |
| Backend | Every business rule, ownership, authorisation, audit, persistence | Sessions and cookies |
| Keycloak | Accounts, passwords, tokens | |

## Backend: a modular monolith

Each module is a hexagon with the same layout:

```
<module>/
  domain/           rules in plain Java
  application/
    ports/in        what the module offers
    ports/out       what it needs
    usecases        orchestration and transactions
  infrastructure/
    adapters/in     REST controllers and DTOs
    adapters/out    JPA, files, metrics, libraries
```

| Module | Content |
|---|---|
| `detection` | Built-in detectors, check digits, field dictionary, custom rules |
| `classification` | Matrix of data type to level |
| `protection` | Masking, generalisation, tokens, pseudonyms, k-anonymity |
| `cryptography` | AES-GCM, RSA-OAEP, hybrid, hashing, temporary keys |
| `policy` | Conditions, priorities, versions, simulation, conflicts |
| `processing` | Text analysis, file formats, background jobs, events |
| `risk` | Explainable risk model |
| `compliance` | Controls, automatic checks, assessments |
| `reporting` | Dashboard and documents |
| `audit` | Append-only events and hash chain |
| `playground` | Practical scenarios |
| `security` | JWT validation, profiles, preferences |
| `shared` | Types used by all modules, error handling, correlation |

`ArchitectureTest` checks the dependency direction on every build. Use cases carry Spring annotations by choice
([ADR 1](adr/0001-modular-monolith.md)); the domain does not.

## Protecting a file

```mermaid
sequenceDiagram
  autonumber
  participant B as Browser
  participant F as BFF
  participant S as Backend
  participant T as Temporary storage (tmpfs)
  participant D as PostgreSQL
  B->>F: POST /api/v1/files (stream)
  F->>F: session, CSRF, profile, rate limit, size
  F->>S: same stream + access token + correlation id
  S->>T: input under a random identifier
  S->>D: job RECEIVED
  S-->>B: 202 with the job
  B->>F: GET /jobs/{id}/events (SSE)
  F->>S: relay
  S->>S: content check, then detect, classify and apply policies while reading
  S-->>B: progress with units really processed
  S->>T: protected output, original deleted
  S->>D: counts, positions, risk, audit event
  S-->>B: COMPLETED
  B->>F: GET /jobs/{id}/download
```

CSV, JSON, XML and TXT are read as a stream. XLSX is loaded in memory, inside the file size and expansion limits.

## Sign-in

```mermaid
sequenceDiagram
  participant B as Browser
  participant F as BFF
  participant K as Keycloak
  B->>F: GET /auth/login
  F->>F: state, nonce and PKCE verifier kept in the session
  F-->>B: 302 to Keycloak with the challenge
  B->>K: credentials
  K-->>B: 302 /auth/callback?code&state
  B->>F: code
  F->>K: code + verifier + client secret
  K-->>F: tokens
  F->>F: check signature, issuer, audience, nonce; new session id
  F-->>B: HttpOnly cookie. The tokens stay here
```

The BFF renews the access token before it expires, once per session even when several requests arrive together. The
backend validates signature, issuer, audience and expiry again on every request.

## Data model

Fourteen tables. None has a column for file contents or detected values: `detection_finding_metadata` keeps type,
position, field name, confidence, rule and level. See
[`V1__schema.sql`](../backend/src/main/resources/db/migration/V1__schema.sql).

Three database accounts are used: the schema owner runs migrations, the application account has no DDL and can only insert
and read audit events, and Keycloak has its own database.

## Observability

- One correlation identifier goes from the browser through Nginx, BFF and backend, appears in every structured log line,
  in the audit event and in the error shown to the user.
- Metrics are exposed on a separate management port inside the internal network: `datashield_jobs_active`,
  `datashield_jobs_duration_seconds`, `datashield_findings_total` and the standard HTTP and JVM ones.
- Labels are limited to format, status, source and route templates. No user, file name or value is used as a label.

![Grafana dashboard](images/grafana.png)

## Decisions

See the [architecture decision records](adr/README.md).
