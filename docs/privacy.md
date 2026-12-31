# Privacy and retention

## What is stored, where and for how long

| Data | Where | Until |
|---|---|---|
| Text typed in the scanner or laboratories | Memory of the request | The answer is sent |
| Original file | Temporary storage | Processing ends, including on failure or cancellation |
| Protected file and its preview | Temporary storage | 30 minutes (`RESULT_RETENTION`) or manual deletion |
| Laboratory and file encryption keys | Memory | 60 minutes (`CRYPTO_KEY_TTL`), manual disposal or restart |
| Tokens and session | Memory of the BFF | 30 idle minutes, 8 hours or sign-out |
| Analysis metadata: type, position, field name, level, counts | PostgreSQL | Deleted by the user |
| Risk assessments, compliance history, reports' parameters | PostgreSQL | Not removed automatically |
| Audit events | PostgreSQL | Not removed: the table refuses changes |

With Docker Compose the temporary storage is a `tmpfs`: files live in memory and disappear with the container.

Never stored: original contents, detected values (not even masked), typed passwords, private keys, decrypted text.

## Principles in the code

- **Minimisation.** The database has no column for a detected value. Masked values are shown once, in the answer to the analysis.
- **Isolation.** Every query for analyses, jobs, keys and reports includes the owner. Somebody else's identifier answers 404.
- **Purpose.** Files are processed for a declared purpose, which policies can test.
- **No telemetry.** No analytics, external fonts, CDN or third-party call. Anonymous reporting of Grafana is off.
- **Logs.** Identifiers, counts, durations and codes. Validation errors name the field and never repeat the value.

A field name or an analysis label is written by the user or comes from the file header. Avoid personal data in them,
because they are stored.

## Limits of deletion

Deleting a file removes its directory entry. On modern storage this does not erase the bytes: SSDs relocate blocks,
journaling and copy-on-write file systems keep old versions, and backups and snapshots have copies. Overwriting is not
reliable on them, so the application does not pretend to do it.

- `tmpfs` avoids the disk, but memory pages can reach swap. Disable or encrypt swap where this matters.
- Outside Docker files go to the directory in `STORAGE_PATH`. Use an encrypted volume.
- Java strings cannot be wiped. Sensitive text stays in the heap until it is collected.

## Anonymisation

The platform does not claim irreversible anonymisation. k-anonymity measures how many people share the same
quasi-identifiers. It does not protect against somebody who knows more about the group, nor when everybody in it has the
same sensitive value. Masked, tokenised, encrypted and pseudonymised data can still be personal data under LGPD and GDPR.
