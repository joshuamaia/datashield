<div align="center">

# DataShield

**Data Privacy & Security Platform**

Detect. Classify. Protect. Govern.

![Java 25](https://img.shields.io/badge/Java-25-1d4ed8) ![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4.2-1d4ed8) ![NestJS 11](https://img.shields.io/badge/NestJS-11-1d4ed8) ![Angular 21](https://img.shields.io/badge/Angular-21-1d4ed8) ![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL-18-1d4ed8) ![License MIT](https://img.shields.io/badge/license-MIT-1d4ed8)

[Português](README.pt-BR.md) · [Architecture](docs/architecture.md) · [Threat model](docs/threat-model.md) · [API](docs/api.md) · [Development](docs/development.md)

</div>

![Security dashboard](docs/images/dashboard-dark.png)

DataShield finds sensitive data in text and files, explains how risky it is, protects it according to policies and keeps
evidence of everything that was done. It runs entirely on your machine, with open-source components, no paid API, no AI
service and no telemetry.

It is a portfolio project: the goal is to show, in working code, how security and privacy concepts such as DLP, privacy by
design, zero trust between services and LGPD/GDPR principles turn into architecture decisions.

> Educational project. It does not certify organisations, does not guarantee legal compliance and does not claim
> irreversible anonymisation. Use synthetic data.

## Run it

You need Docker with Compose, and about 4 GB of memory for the containers.

```bash
git clone <this repository> datashield && cd datashield
docker compose up --build
```

Open <http://localhost:4200> and sign in with one of the demo users. The first build downloads the dependencies and takes a
few minutes.

| User | Password | Profile | Can |
|---|---|---|---|
| `admin.dev` | `dev-only-admin` | Administrator | Everything |
| `analyst.dev` | `dev-only-analyst` | Security analyst | Scan, protect, manage policies and controls |
| `auditor.dev` | `dev-only-auditor` | Auditor | Read, audit trail, reports |
| `viewer.dev` | `dev-only-viewer` | Viewer | Read, laboratories, scenarios |

**These accounts and every `dev-only-` value are public and exist for local development only.** See
[SECURITY.md](SECURITY.md) before exposing the platform.

## What it does

| Module | Highlights |
|---|---|
| **Dashboard** | Indicators and charts from real analyses only, each with a table view |
| **Scanner** | Twenty data types with check digits and context, custom RE2 rules, position, confidence, confirmed or possible |
| **Classification** | Public, Internal, Confidential, Restricted; editable matrix; overrides need a reason |
| **Masking studio** | Per type or custom, with before and after |
| **Anonymisation** | Generalisation, suppression, tokens, HMAC pseudonyms, k-anonymity before and after |
| **Cryptography studio** | AES-256-GCM, RSA-OAEP, hybrid encryption, temporary keys |
| **Hashing laboratory** | SHA-2, HMAC, Argon2id, bcrypt, and why hashing a CPF is not anonymisation |
| **File protection** | CSV, JSON, XML, XLSX and TXT in the background, real progress over SSE, download that expires |
| **Policy engine** | Visual conditions, priorities, versions, simulation, conflicts, import and export |
| **Risk analyser** | Index from 0 to 100 with the points of each factor |
| **Compliance centre** | Ten LGPD/GDPR concepts, automatic checks and manual declarations kept apart, gap report |
| **Audit and reports** | Searchable append-only trail with a verifiable hash chain; CSV, PDF and JSON |

There are also six **practical scenarios**, with synthetic data, a goal and feedback for each choice.

<table>
<tr><td width="50%"><img src="docs/images/scanner.png" alt="Scanner result with masked values and confidence"><p align="center">Scanner</p></td><td width="50%"><img src="docs/images/files.png" alt="File protection with a finished job"><p align="center">File protection</p></td></tr>
<tr><td><img src="docs/images/policies.png" alt="List of policies with priorities and versions"><p align="center">Policies</p></td><td><img src="docs/images/compliance.png" alt="Compliance controls"><p align="center">Compliance</p></td></tr>
<tr><td><img src="docs/images/audit.png" alt="Audit trail with filters"><p align="center">Audit trail</p></td><td><img src="docs/images/anonymization.png" alt="Anonymisation laboratory"><p align="center">Anonymisation</p></td></tr>
</table>

More pictures: [risk analysis](docs/images/risk.png), [scenario](docs/images/scenario.png), [hashing](docs/images/hashing.png),
[cryptography](docs/images/cryptography.png), [phone](docs/images/phone.png), [Grafana](docs/images/grafana.png).
The interface is available in Portuguese and English.

### Try this first

1. Sign in as `analyst.dev`, open **Scanner**, load the sample `application-config.txt` and analyse it.
2. Open **File protection**, choose the sample `customers.csv` and download the protected file.
3. Sign in as `auditor.dev`, open **Audit** and verify the chain: both operations are there.
4. Open **Playground** and try to bring the risk of the first scenario below its goal.

## Architecture

```mermaid
flowchart LR
  user([Browser]) --> web[Angular + Nginx]
  user -- sign in --> kc[Keycloak]
  web -- cookie session --> bff[NestJS BFF]
  bff -- OIDC + PKCE --> kc
  bff -- access token --> api[Spring Boot<br/>modular monolith]
  api --> db[(PostgreSQL)]
  api --> tmp[/tmpfs/]
```

- **Backend:** Java 25, Spring Boot 4, thirteen modules in hexagonal layout with a framework-free domain, checked by ArchUnit.
- **BFF:** NestJS 11. Holds the tokens and the session, checks CSRF, profile and input, relays uploads and events. No data protection rule.
- **Front end:** Angular 21 with standalone components, signals and lazy routes, PrimeNG and Chart.js.
- **Data:** the database has no column for a file content or a detected value.

How a file is protected:

```mermaid
flowchart LR
  A[Upload] --> B[Check content<br/>and size] --> C[Detect] --> D[Classify] --> E[Apply policies] --> F[Protected file<br/>expires in 30 min]
  B -. original .-> X[Deleted when<br/>processing ends]
  E --> G[Metadata, risk<br/>and audit event]
```

Sequence diagrams, module map and data model are in [docs/architecture.md](docs/architecture.md). The reasons behind the main
choices are in the [decision records](docs/adr/README.md).

## Security and privacy

- Tokens never reach the browser. The cookie is `HttpOnly`, `SameSite` and `Secure` on HTTPS.
- Profiles are checked in the BFF **and** in the backend. Every record is filtered by its owner.
- Originals are deleted after processing, results expire after 30 minutes and in Docker they only live in memory.
- User expressions run in linear time. Archives are measured before parsing. Macros and external XML entities are refused.
- Only the standard Java cryptography. Keys are temporary and never stored.
- Logs, errors and metric labels carry no values. A correlation identifier follows each request end to end.
- Containers run without root, capabilities or a writable file system. Database and backend are not published.

What remains open is written down: [threat model](docs/threat-model.md) and [privacy and retention](docs/privacy.md).

**Known limitations**

- Detection uses patterns, check digits, field names and context. It misses things and it flags things that are not personal data.
- Names and addresses are recognised mostly from field names and labels, not from free text.
- Spreadsheets lose macros, charts, comments and metadata, and formulas become text.
- A value encrypted in a file can only be decrypted while its temporary key exists: 60 minutes, or until a restart.
- Sessions, keys and running jobs live in memory, so the platform runs as a single instance.
- Analysis metadata stays until the user deletes it. There is no automatic expiry for it.

## Tests

| Suite | Result on 2026-12-31 | Coverage of lines |
|---|---|---|
| Backend: unit, architecture, integration with real PostgreSQL | 316 passed | 96.3%, domain 96.9% |
| BFF: unit, authorisation, contract, streaming | 93 passed | 98.4% |
| Front end: services, components, forms, navigation, translations | 54 passed | 74.8% |
| End to end and accessibility (axe, WCAG 2.2 A and AA rules, light and dark) | 58 passed | |

The build fails when the domain layer goes below 80%. Automated accessibility rules find only part of the problems, so this is
not a claim of WCAG conformance. Commands are in [docs/development.md](docs/development.md#tests).

The CI also runs lint, npm audit, Gitleaks, Trivy and SBOM generation; OWASP Dependency-Check runs weekly.

## Project

```
frontend/         Angular application and end-to-end tests
bff/              NestJS backend for frontend
backend/          Spring Boot API
infrastructure/   Keycloak realm, PostgreSQL, Prometheus, Grafana
samples/          Synthetic files, also available inside the application
docs/             Architecture, threat model, privacy, risk model, API, decisions
scripts/          Tests, samples and generated files
```

```bash
docker compose --profile observability up --build     # Prometheus :9090 and Grafana :3001 (admin / dev-only-grafana)
```

API reference and cURL examples: [docs/api.md](docs/api.md). Risk formula: [docs/risk-model.md](docs/risk-model.md).

## Roadmap

Ideas, not implemented:

- Configurable retention for analysis metadata
- Publishing the last audit hash to an external place
- Shared session store, to run more than one instance
- l-diversity and t-closeness next to k-anonymity
- PDF and DOCX as input

## License and author

[MIT](LICENSE). Created by **Joshua Maia Rodrigues**. Contributions follow [CONTRIBUTING.md](CONTRIBUTING.md).
