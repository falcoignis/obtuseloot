#!/usr/bin/env bash
# Runs every n-th of the jobs, one for each core.   run.sh <classes> <directory for the output> beforehand|run <which> <of how many>
set -uo pipefail
export classes=$(cd "$1" && pwd); mkdir -p "$2"; export out=$(cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd)
one() { local part=$1 state=$2 share=$3 ignored=$4 turns=$5 arms=$6 world=$7 seed=$8 began; began=$(date +%s); [ "$arms" = all ] && arms=
  mkdir -p "$out/$part/$state"; java -Xmx2500m -XX:+UseSerialGC -Dobtuseloot.crouching="$share" -Dobtuseloot.crouchDoesNotCount="$ignored" -cp "$classes/test-classes:$classes/classes:$classes/lib/*" obtuseloot.ecology.OpenEndedEvolutionTest "$world" "$turns" "$seed" $arms \
    > "$out/$part/$state/$world-$seed.out" 2> "$out/$part/$state/$world-$seed.err"; echo "$part $state $world $seed exit $? after $(( $(date +%s) - began )) s" | tee -a "$out/log-$which.txt"; }
export -f one; export which=$4
bash "$here/jobs.sh" "$3" | awk -v n="$4" -v of="$5" 'NR % of == n % of' | xargs -P"$(nproc)" -L1 bash -c 'one "$@"' one
java -version 2>&1 | head -2 | tee -a "$out/log-$which.txt"; grep -m1 'model name' /proc/cpuinfo | tee -a "$out/log-$which.txt"
! grep -v 'exit 0 ' "$out/log-$which.txt" | grep 'exit '
