#!/usr/bin/env bash
# Runs every n-th of the jobs, one for each core.   run.sh <classes> <directory for the output> <which> <of how many>
set -uo pipefail
export classes=$(cd "$1" && pwd); mkdir -p "$2"; export out=$(cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd)
one() { local state=$1 share=$2 ignored=$3 world=$4 seed=$5 began; began=$(date +%s); mkdir -p "$out/$state"
  java -Xmx2500m -XX:+UseSerialGC -Dobtuseloot.crouching="$share" -Dobtuseloot.crouchDoesNotCount="$ignored" -cp "$classes/test-classes:$classes/classes:$classes/lib/*" obtuseloot.ecology.OpenEndedEvolutionTest "$world" 24000 "$seed" SELECTION \
    > "$out/$state/$world-$seed.out" 2> "$out/$state/$world-$seed.err"; echo "$state $world $seed exit $? after $(( $(date +%s) - began )) s" | tee -a "$out/log-$which.txt"; }
export -f one; export which=$3
bash "$here/jobs.sh" | awk -v n="$3" -v of="$4" 'NR % of == n % of' | xargs -P"$(nproc)" -L1 bash -c 'one "$@"' one
java -version 2>&1 | head -2 | tee -a "$out/log-$which.txt"
! grep -v 'exit 0 ' "$out/log-$which.txt" | grep 'exit '
