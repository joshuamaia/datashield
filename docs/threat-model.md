# Threat model

Simplified STRIDE analysis of the stack started by `docker compose up`.

**Assets:** files in transit, protected results, keys, sessions and tokens, policies, audit trail.
**Actors:** visitor without account, user with a lower profile, user against another user, author of a malicious file,
administrator of the database.
**Trust boundaries:** browser → Nginx/BFF, BFF → backend, backend → PostgreSQL, everything → Keycloak.

| | Threat | Impact | Controls | Residual risk |
|---|---|---|---|---|
| **S** | Stolen token used from another place | Impersonation | Tokens stay in the BFF. `HttpOnly`, `SameSite=Lax` cookie, `Secure` on HTTPS, new identifier after sign-in | Malware in the user's browser can use the open session |
| **S** | Forged callback or replayed code | Session with another account | `state`, `nonce`, PKCE, signature and issuer checks | |
| **S** | Password guessing | Account takeover | Keycloak brute-force protection | Demo passwords are public: remove them |
| **T** | Cross-site request | Unwanted change | SameSite, token bound to the session, Origin check, no CORS | |
| **T** | SQL injection | Reading or changing the database | Parameterised queries, validated input, application account without DDL | |
| **T** | Script injection | Actions as the user | Angular escaping, no `innerHTML`, CSP `script-src 'self'` | Styles allow `'unsafe-inline'`, required by PrimeNG |
| **T** | Formula in an exported CSV | Code run by a spreadsheet | Risky cells become plain text in reports and protected CSV files, macros refused, formulas never evaluated | |
| **T** | Edited audit event | Hidden action | Append-only triggers, restricted account, HMAC chain, verification | See repudiation |
| **R** | User denies an operation | No accountability | Audit with user, time, result and correlation identifier | Whoever has the database **and** the key can rebuild the chain. Removal of the latest events is not detected without an external copy |
| **I** | Access to somebody else's file | Leak | Owner in every query and path, 404 for others, unpredictable identifiers | |
| **I** | Sensitive value in logs, errors, metrics | Leak through operations | RFC 9457 errors without internals, no values in logs, fixed metric labels | Labels and field names chosen by the user are stored |
| **I** | Server-side requests by a crafted XML | Reading files, internal network | DTD and external entities disabled | |
| **I** | Oracle on decryption | Key or text recovery | Authenticated encryption, OAEP, one message for every failure | |
| **D** | Regular expression that never ends | CPU exhaustion | RE2, linear time, no backreference, length and match limits | |
| **D** | Zip bomb, huge or endless file | Memory and disk exhaustion | Real expansion measured before parsing, limits of size, entries, columns, depth, time | A burst from several accounts can fill the queue |
| **D** | Too many requests | Unavailability | Limit per user or address, lower for heavy operations, bounded queue, memory limit per container | Counters are per instance. No protection from distributed attacks |
| **E** | Lower profile calls a protected route | Unauthorised change | Profile checked in the BFF **and** in the backend | |
| **E** | Executable disguised as data | Code execution | Content signature checked, nothing from a file is executed | |
| **E** | Escape from a container | Control of the host | Non-root, no capabilities, read-only file system, `no-new-privileges`, networks without exit | Depends on the kernel and Docker |

## Accepted for local use

- HTTP between browser and services, and inside the Docker networks.
- Keycloak in development mode with imported demo users.
- Default secrets in the repository, all prefixed with `dev-only-`.
- PostgreSQL and Keycloak images have known vulnerabilities that depend on their publishers. In the PostgreSQL image most
  are in `gosu`, which only runs at start-up to drop privileges.

[SECURITY.md](../SECURITY.md) lists what to change before exposing the platform.
