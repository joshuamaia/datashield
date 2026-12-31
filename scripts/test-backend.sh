#!/usr/bin/env bash
# Runs the backend suites in parallel after a single compilation: unit, governance+access and processing.
set -uo pipefail
cd "$(dirname "$0")/../backend"
./mvnw ${MVN_FLAGS:-} -q -B test-compile || exit 1
run() { # name, excluded groups, classes
  ./mvnw ${MVN_FLAGS:-} -B jacoco:prepare-agent surefire:test -Dtest.excludedGroups="$2" ${3:+-Dtest="$3"} -Dsurefire.failIfNoSpecifiedTests=false \
    -DtempDir="surefire-$1" -Djacoco.destFile="target/jacoco-$1.exec" -Dtest.reports="target/surefire-reports/$1" > "target/$1.log" 2>&1
  local code=$?
  echo "== $1 (exit $code): $(grep -E 'Tests run:.*[0-9]$' "target/$1.log" | tail -1)"
  [ $code -eq 0 ] || grep -E "^\[ERROR\]" "target/$1.log" | grep -vE "\bat |<<< (ERROR|FAILURE)|Failed to execute|Help 1|dump" | cut -c1-500 | head -30
  return $code
}
run unit integration & a=$!
run governance none 'GovernanceIT,AuthorizationIT,OpenApiIT' & b=$!
run processing none 'ScanIT,FileProcessingIT,LaboratoriesIT' & c=$!
wait $a; ra=$?; wait $b; rb=$?; wait $c; rc=$?
exit $((ra | rb | rc))
