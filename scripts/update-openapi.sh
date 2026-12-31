#!/usr/bin/env bash
# Regenerates docs/openapi/backend.json from the running controllers.
set -uo pipefail
cd "$(dirname "$0")/../backend"
./mvnw ${MVN_FLAGS:-} -q -B test-compile jacoco:prepare-agent surefire:test -Dtest=OpenApiIT -Dtest.reports=target/surefire-reports/openapi -Djacoco.destFile=target/openapi.exec > target/openapi.log 2>&1
rm -f target/openapi.exec
[ -f target/openapi.json ] || { grep -m5 -E 'Caused by|ERROR' target/openapi.log; exit 1; }
mkdir -p ../docs/openapi && cp target/openapi.json ../docs/openapi/backend.json && echo "docs/openapi/backend.json updated"
