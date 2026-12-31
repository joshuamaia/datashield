#!/usr/bin/env bash
# Merges the coverage of the parallel suites and prints it per module.
set -euo pipefail
cd "$(dirname "$0")/../backend"
./mvnw ${MVN_FLAGS:-} -q -B jacoco:merge jacoco:report -Dproject.build.dir=target 2>/dev/null
awk -F, 'NR>1 { split($2,p,"."); m=p[5]; l=p[6]; k=m; mi[k]+=$8; co[k]+=$9; tm+=$8; tc+=$9; if ($2 ~ /\.domain/) { dm+=$8; dc+=$9 } }
  END { for (k in mi) printf "%-16s %5.1f%% lines\n", k, 100*co[k]/(co[k]+mi[k]); printf "%-16s %5.1f%% lines\n", "DOMAIN LAYER", 100*dc/(dc+dm); printf "%-16s %5.1f%% lines\n", "TOTAL", 100*tc/(tc+tm) }' target/site/jacoco/jacoco.csv | sort
