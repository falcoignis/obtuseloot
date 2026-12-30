#!/usr/bin/env bash
# Runs one disposable server scenario inside its own network namespace. See README.md for the isolation rules.
set -euo pipefail
WORK=$(realpath "$1"); MODE=$2; BACKEND=$3; HERE=$(cd "$(dirname "$0")" && pwd)
JAVA=${JAVA_HOME:?set JAVA_HOME to Java 25}/bin/java
"$JAVA" --version 2>/dev/null | grep -q "^openjdk 25" || { echo "JAVA_HOME must point to Java 25" >&2; exit 2; }

if [ "${INSIDE_NAMESPACE:-}" != 1 ]; then
  # A new network namespace has no interface but loopback, so nothing here can reach another network.
  INSIDE_NAMESPACE=1 exec unshare --net --mount-proc --pid --fork --kill-child env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS \
    -u HTTPS_PROXY -u HTTP_PROXY -u https_proxy -u http_proxy bash "$0" "$@"
fi
python3 - <<'PY'
import fcntl, socket, struct
s = socket.socket()
fcntl.ioctl(s, 0x8914, struct.pack('16sH14s', b'lo', 0x1 | 0x40, b''))  # bring loopback up
PY

DIR=$WORK/runs/$MODE-$BACKEND${COMPANIONS:+-companions}
[ ! -e "$DIR" ] || { echo "$DIR exists; keep or remove the earlier evidence first" >&2; exit 2; }
mkdir -p "$DIR/plugins/ObtuseLoot" "$DIR/plugins/ObtuseLootReleaseProbe"
PROBE=$DIR/plugins/ObtuseLootReleaseProbe
cp "$WORK"/jars/*.jar "$DIR/plugins/"
for part in libraries versions cache; do ln -s "$WORK/base/$part" "$DIR/$part"; done
cat > "$DIR/server.properties" <<'EOF'
server-ip=127.0.0.1
server-port=25598
online-mode=false
enforce-secure-profile=false
enable-rcon=false
enable-query=false
spawn-protection=0
max-players=4
view-distance=4
simulation-distance=4
difficulty=peaceful
generate-structures=false
level-type=minecraft\:flat
generator-settings={"biome"\:"minecraft\:plains","layers"\:[{"block"\:"minecraft\:bedrock","height"\:1},{"block"\:"minecraft\:dirt","height"\:2},{"block"\:"minecraft\:grass_block","height"\:1}]}
allow-flight=true
EOF
echo "eula=true" > "$DIR/eula.txt" # requires the owner's acceptance for this disposable server
unzip -p "$WORK"/jars/ObtuseLoot-*.jar config.yml | sed "s/^  unasked-pass-one-in: 10/  unasked-pass-one-in: 0/; s/^  backend: yaml/  backend: $BACKEND/; s/^  port: 3306/  port: 33917/; s/^  host: localhost/  host: 127.0.0.1/; s/^  username: root/  username: probe/; s/^  password: change-me/  password: disposable/; s/^  autosave-interval-seconds: 300/  autosave-interval-seconds: ${AUTOSAVE:-300}/" > "$DIR/plugins/ObtuseLoot/config.yml"

if [ "$BACKEND" = mysql ]; then
  DB=$DIR/mysql; mkdir -p "$DB"
  mysqld --no-defaults --initialize-insecure --user=root --datadir="$DB/data" > "$DB/init.log" 2>&1
  mysqld --no-defaults --user=root --datadir="$DB/data" --port=33917 --bind-address=127.0.0.1 --mysqlx=OFF --socket="$DB/s.sock" --pid-file="$DB/pid" > "$DB/server.log" 2>&1 &
  DBPID=$!; trap 'kill $DBPID 2>/dev/null; wait $DBPID 2>/dev/null || true' EXIT
  for _ in $(seq 100); do mysql --no-defaults -uroot -S "$DB/s.sock" -e 'select 1' > /dev/null 2>&1 && break; sleep .2; done
  mysql --no-defaults -uroot -S "$DB/s.sock" -e "create database obtuseloot; create user probe@'127.0.0.1' identified by 'disposable'; grant all on obtuseloot.* to probe@'127.0.0.1';"
fi

serve() { # name: runs the server to its own shutdown within a finite deadline
  (cd "$DIR" && timeout --signal=TERM "${DEADLINE:-420}" "$JAVA" -Xmx1500m -Dpaper.disableStartupVersionCheck=true -Dprobe.deadlineTicks=$((${DEADLINE:-420} * 20)) \
    -jar "$WORK/dl/purpur.jar" nogui < /dev/null > "$DIR/$1.log" 2>&1)
}
client() { # phase
  for _ in $(seq 240); do grep -q 'Done (' "$DIR/$1.log" 2>/dev/null && break; sleep .5; done
  timeout $((${DEADLINE:-420} - 20)) node "$HERE/client.cjs" "$PROBE" "$WORK/client/node_modules" "$1" 2>&1 | tee "$DIR/client-$1.log"
}
problems() { # name: unexpected ObtuseLoot log lines and exceptions; Mojang's key lookup and PlaceholderAPI's update check always fail without a network
  grep -nE '(WARN|ERROR|SEVERE).{0,4}\[ObtuseLoot\]|Exception|Error:|^\s+at obtuseloot' "$DIR/$1.log" \
    | grep -vE "Duplicated artifact '|api\.minecraftservices\.com|com\.mojang\.authlib|(check|ecloud)\.placeholderapi\.com" | head -20 || true
}
[ "$MODE" != fights ] || { export FIGHTS=1; DEADLINE=${DEADLINE:-1500}; }
# The abilities that act added about four minutes, the evolved ones that do things five more. 2026-12-27: 1,800 in place of 1,500; with the checks of round 13 a whole
# play run on files was cut off after 1,480 seconds, four checks before its end, with none failed. Later that day: 2,100; a whole play run took about 1,600 seconds
# of the 1,780 its client was given, and three more checks were added after that. Round 14, the same day: 2,400; its twenty-seven checks take about 190 seconds
# on top of about 1,650 (measured the day after: 1,776 for a whole play run on files). Round 20, 2026-12-29: 3,000; round 19's whole play run on files had taken
# 2,308 seconds of the 2,380 its client was given, and with round 20's checks one was cut off at 2,380, seven checks before its end, with 435 passed and none failed.
[ "$MODE" != play ] || DEADLINE=${DEADLINE:-3600} # 3,000 until 2026-12-29: round 23 added some eighty seconds of checks to a run of 2,552
STATUS=0
if [ "$MODE" = storage ]; then
  DEADLINE=${DEADLINE:-90}; touch "$PROBE/storage-seed"; serve first || { echo "first start exit $?"; problems first; exit 1; }; rm "$PROBE/storage-seed"; [ ! -e "$PROBE/warnings.json" ] || mv "$PROBE/warnings.json" "$PROBE/warnings-first.json"
  touch "$PROBE/storage-check"; serve second || { STATUS=1; echo "second start exit $?"; }
  python3 -I -c 'import json,sys; r=json.load(open(sys.argv[1])); print(json.dumps(r)); sys.exit(not r["passed"])' "$PROBE/storage-restart.json" || STATUS=1
  LOGS="first second"
else
  cp "$WORK/dl/viaversion.jar" "$WORK/dl/viabackwards.jar" "$DIR/plugins/"
  [ -z "${COMPANIONS:-}" ] || cp -r "$COMPANIONS"/. "$DIR/plugins/"
  serve play & SERVER=$!; client play || STATUS=1; wait $SERVER || { STATUS=1; echo "play server exit $?"; }
  [ -e "$PROBE/expected.json" ] || { cat "$PROBE/failure.txt" 2>/dev/null; echo "RESULT $MODE $BACKEND FAILED before the restart"; exit 1; }
  rm -f "$PROBE/request.properties" "$PROBE/snapshot.json"; cp "$PROBE/expected.json" "$PROBE/expected-play.json" || STATUS=1
  touch "$PROBE/play-check"; serve restart & SERVER=$!; client restart || STATUS=1; wait $SERVER || { STATUS=1; echo "restart server exit $?"; }
  python3 -I -c 'import json,sys; r=json.load(open(sys.argv[1])); print(json.dumps(r)); sys.exit(not r["passed"])' "$PROBE/play-restart.json" || STATUS=1
  LOGS="play restart"
fi
# Pictures of what the two players were sent (item tooltips, chat, the line above the hotbar, the bar at the top), drawn as
# the game lays them out. They are for looking at; a run neither passes nor fails by them.
for phase in play restart; do
  [ -e "$PROBE/look-$phase.json" ] || continue
  cp "$PROBE/look-$phase.json" "$DIR/look-$phase.json"
  if timeout 240 node "$HERE/render/render.cjs" "$DIR/look-$phase.json" "$DIR/look-$phase" > "$DIR/look-$phase.log" 2>&1; then
    echo "LOOK $phase: $(ls "$DIR/look-$phase" | grep -c '\.png$') pictures in $DIR/look-$phase, $(python3 -I -c 'import json,sys; print(len(json.load(open(sys.argv[1])).get("warnings", [])))' "$DIR/look-$phase/report.json" 2>/dev/null || echo '?') warnings (report.json)"
  else echo "LOOK $phase: no pictures, see $DIR/look-$phase.log"; fi
done
[ ! -e "$PROBE/failure.txt" ] || { STATUS=1; cat "$PROBE/failure.txt"; echo; }
for log in $LOGS; do found=$(problems $log); [ -z "$found" ] || { STATUS=1; echo "--- unexpected lines in $log.log"; echo "$found"; }; done
echo "RESULT $MODE $BACKEND $([ $STATUS = 0 ] && echo passed || echo FAILED)"; exit $STATUS
