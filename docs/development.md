# Development

## Requirements

Docker with Compose. To run an application outside Docker: JDK 25, Node.js 24. Maven comes with the wrapper.

## Everything in Docker

```bash
docker compose up --build                             # http://localhost:4200
docker compose --profile observability up --build     # plus Prometheus :9090 and Grafana :3001
docker compose down                                   # add -v to erase the database
```

Default ports: application 4200, BFF 3000, Keycloak 8180. PostgreSQL and the backend are not published.

## One application at a time

Start what they depend on. This publishes PostgreSQL on 5433 and the backend on 8080, for this machine only.

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d postgres keycloak
```

| Application | Commands | Needs |
|---|---|---|
| Backend | `cd backend && ./mvnw spring-boot:run` | postgres, keycloak |
| BFF | `cd bff && npm ci && cp .env.example .env && npm run build && node --env-file=.env dist/main.js` | backend, keycloak |
| Front end | `cd frontend && npm ci && npm start` | BFF on port 3000 |

The front end development server also uses port 4200 and forwards `/api` and `/auth` to the BFF, so stop the `frontend` container.

## Tests

| What | Command | Needs |
|---|---|---|
| Backend, all, with the coverage rule | `cd backend && ./mvnw verify` | Docker (Testcontainers) |
| Backend, three groups in parallel | `scripts/test-backend.sh`, then `scripts/coverage-backend.sh` | Docker |
| BFF | `cd bff && npm run lint && npm test` | |
| Front end | `cd frontend && npm run lint && npm test` | |
| End to end and accessibility | `cd frontend && npx playwright install chromium && npm run e2e -- --project=e2e` | running stack |
| Smoke test | `node scripts/smoke-test.mjs` | running stack |
| Every documented request | `node scripts/postman.mjs --run` | running stack |

If browsers block each other when several start together, which happens with some antivirus software, use one for all workers:
`npm run e2e:shared -- --project=e2e`.

## Generated files

| File | Command |
|---|---|
| `docs/openapi/backend.json` | `scripts/update-openapi.sh` |
| `docs/postman/*.json` | `node scripts/postman.mjs` |
| `docs/images/*.png` | `cd frontend && npm run e2e -- --project=screenshots` on a clean database |
| `samples/` | `node scripts/generate-samples.mjs` and `scripts/GenerateEmployeesSample.java` |

## Security checks

```bash
docker run --rm -v "$PWD:/repo:ro" zricethezav/gitleaks:v8.28.0 dir /repo --config /repo/.gitleaks.toml --redact
docker run --rm -v /var/run/docker.sock:/var/run/docker.sock aquasec/trivy:0.77.0 image datashield-backend
cd backend && ./mvnw -Psecurity dependency-check:check   # slow without a free NVD_API_KEY
```

Images install the fixes published after their base image. Docker caches that step: use `docker compose build --pull --no-cache`
to look for newer ones.

## Continuous integration

`ci.yml` runs on pushes to `main` and on pull requests: build, tests and lint of the three applications, npm audit, Gitleaks,
Compose validation, Trivy, SBOM, smoke test and end-to-end tests. `dependency-check.yml` runs weekly.

GitHub Actions is free for public repositories. Private ones have a monthly allowance of minutes and artifact storage that
depends on the plan, see [the billing page](https://docs.github.com/billing/managing-billing-for-github-actions). Artifacts
are kept for 7 or 30 days for this reason. NVD limits downloads without a key, so the weekly check can take long: create a
free key and save it as the secret `NVD_API_KEY`.

## Problems

- **`unable to verify the first certificate` while building:** something inspects TLS on your machine. See
  [infrastructure/certificates](../infrastructure/certificates/README.md).
- **Port in use:** another program has 4200, 3000 or 8180.
- **Changed database passwords do nothing:** they are applied when the volume is created. Run `docker compose down -v`, which erases the data.
