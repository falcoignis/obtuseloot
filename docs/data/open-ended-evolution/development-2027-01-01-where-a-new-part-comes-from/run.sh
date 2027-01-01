#!/usr/bin/env bash
# Runs every n-th of the jobs, one for each core.   run.sh <classes> <directory for the output> <which> <of how many>
set -uo pipefail
# 2027-01-01: the first start handed over one word too many, so machine k ran every k-th job in place of its own share. Since then a count that is no count stops it, and
# only the jobs in left.txt are run: those that no machine finished by then had run.
[ $# = 4 ] && [[ "$3" =~ ^[0-9]+$ && "$4" =~ ^[0-9]+$ ]] || { echo "run.sh <classes> <output> <which> <of how many>, not: $*" >&2; exit 2; }
export classes=$(cd "$1" && pwd); mkdir -p "$2"; export out=$(cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd)
one() { local draw=$1 acts=$2 world=$3 seed=$4 began; began=$(date +%s); mkdir -p "$out/$draw-$acts"
  java -Xmx2500m -XX:+UseSerialGC -Dlook.draw="${draw/now/}" -cp "$classes/$acts/test-classes:$classes/$acts/classes:$classes/$acts/lib/*" obtuseloot.ecology.OpenEndedEvolutionTest "$world" 24000 "$seed" SELECTION \
    > "$out/$draw-$acts/$world-$seed.out" 2> "$out/$draw-$acts/$world-$seed.err"; echo "$draw $acts $world $seed exit $? after $(( $(date +%s) - began )) s" | tee -a "$out/log-$which.txt"; }
export -f one; export which=$3
cat "$here/left.txt" | awk -v n="$3" -v of="$4" 'NR % of == n % of' | xargs -P"$(nproc)" -L1 bash -c 'one "$@"' one
java -version 2>&1 | head -2 | tee -a "$out/log-$which.txt"
! grep -v 'exit 0 ' "$out/log-$which.txt" | grep 'exit '
