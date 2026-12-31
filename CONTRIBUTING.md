# Contributing

1. Read [docs/development.md](docs/development.md) to run the applications and their tests.
2. Create a branch from `main`.
3. Keep changes small. A change of behaviour comes with a test that fails without it.
4. Run the checks of what you touched. The CI runs all of them.
5. Open a pull request that says what changes for the user and why.

## Rules of the code base

- `domain` packages of the backend do not import Spring, JPA or anything from `infrastructure`. `ArchitectureTest` fails otherwise.
- The BFF adapts and protects. Rules about data protection belong to the backend.
- JPA entities never leave the persistence adapters.
- Never log or persist file contents, detected values, keys, passwords or tokens. A new log line should make sense with identifiers and counts only.
- Do not implement cryptographic algorithms. Use the platform.
- Texts of the interface go to both `frontend/public/i18n/pt-BR.json` and `en.json`. A test compares them.
- After changing a backend endpoint run `scripts/update-openapi.sh`; the BFF contract tests read that file.
- Only synthetic data and non-working credentials in tests, samples and screenshots.
- Decisions that are hard to reverse get a short record in [docs/adr](docs/adr).
