#!/usr/bin/env bash
# Proves heraldry on a real 26.3 server with the arbor agent and arbor's scripted client (join_bot.py).
# NOT YET RUN when it was written (a release check had the test locks).
#
#   JAVA_HOME=<jdk 25> MC_SERVER_JAR=<official server.jar> ARBOR_REPO=<arbor checkout, 0.9.0> \
#     ARBOR_SERVER_DIR=<empty folder with the accepted eula.txt> scripts/run-heraldry-test.sh
#
# Run 1: HeraldBot joins and designs simple arms with /heraldry simple, issues a map (3 allowed, the 4th limited), the
#   console sets arms from a PNG in the import folder (bad names, a link and a header over the size limit are refused),
#   and the map of the world is saved (data/minecraft/maps/<id>.dat).
# Run 2 (same world and data): HeraldBot's arms and map id are still there; changing the arms redraws the same id.
# Loopback only (127.0.0.1), offline mode; the server is stopped by its own PID every time. Default port 25744.
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
: "${JAVA_HOME:?set JAVA_HOME to a JDK 25}"
: "${MC_SERVER_JAR:?set MC_SERVER_JAR to the official server jar}"
: "${ARBOR_SERVER_DIR:?set ARBOR_SERVER_DIR to the test server folder}"
if [ -z "${ARBOR_REPO:-}" ]; then ARBOR_REPO="$HERE/../arbor"; [ -d "$ARBOR_REPO" ] || ARBOR_REPO="$HERE/../mc-arbor"; fi
ARBOR_REPO="$(cd "$ARBOR_REPO" && pwd)"
DIR="$ARBOR_SERVER_DIR"
PORT="${ARBOR_PORT:-25744}"
source "$ARBOR_REPO/scripts/test-server-lib.sh"

arbor_port_free "$PORT" || { echo "port $PORT is in use; set ARBOR_PORT" >&2; exit 1; }
arbor_prepare_dir "$DIR" "$PORT" 1
rm -f "$DIR"/mods/*.jar
cp "$HERE/build/libs/heraldry.jar" "$DIR/mods/"
mkdir -p "$DIR/arbor-data/heraldry/import"
python3 -I - "$DIR/arbor-data/heraldry/import" <<'PY'
import struct, sys, zlib
def png(path, w, h, rgb):
    raw = b"".join(b"\x00" + bytes(rgb) * w for _ in range(h))
    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
                           + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))
d = sys.argv[1]
png(d + "/arms.png", 300, 200, (200, 30, 40))
png(d + "/huge.png", 5000, 10, (0, 0, 0))
open(d + "/text.png", "w").write("not a png, just text that is long enough to pass the length check")
PY
ln -s /etc/passwd "$DIR/arbor-data/heraldry/import/link.png"

export ARBOR_AGENT="$ARBOR_REPO/build/jars/arbor-agent.jar"
bot() { # name seconds "command": the bot joins, runs one command, leaves (output printed and kept)
  python3 -I "$ARBOR_REPO/scripts/join_bot.py" "$PORT" "$1" "$2" "--run=$3" > "bot-$1.log" 2>&1 || true
  echo "## $1: /$3"; cat "bot-$1.log"; sleep 5
}
cd "$DIR"
trap arbor_cleanup EXIT

echo "---- run 1: simple arms, issue, limit, PNG import"
start_server console.log
wait_for 'loaded: /heraldry' 60
wait_for 'Done (' 240
bot HeraldBot 9 "heraldry view"
expect 'got reply: .*has no arms' bot-HeraldBot.log "no arms at first"
wait_for 'HeraldBot left the game' 40
bot HeraldBot 9 "heraldry simple pale azure argent cross or"
expect 'got reply: .*Arms set' bot-HeraldBot.log "simple arms set"
wait_for 'HeraldBot set simple arms simple:pale:azure:argent:cross:or' 10
wait_for 'HeraldBot left the game' 40
bot HeraldBot 9 "heraldry simple pale azure azure bogus or"
expect 'got reply: .*Say: /heraldry simple' bot-HeraldBot.log "a bad word is refused"
wait_for 'HeraldBot left the game' 40
bot HeraldBot 9 "heraldry set arms.png"
if grep -q 'got reply:.*Arms set' bot-HeraldBot.log; then echo "a player could import a file" >&2; exit 1; fi
wait_for 'HeraldBot left the game' 40
bot HeraldBot 9 "heraldry issue"
expect 'got reply: .*A map of the arms of HeraldBot was given' bot-HeraldBot.log "a map is issued"
wait_for 'map of the arms of HeraldBot issued' 10
wait_for 'HeraldBot left the game' 40
# the console names the player as the target, and the game's player argument only finds players who are online: keep the bot in
python3 -I "$ARBOR_REPO/scripts/join_bot.py" "$PORT" HeraldBot 60 > bot-HeraldBot-idle.log 2>&1 &
IDLE_BOT=$!
for _ in $(seq 1 30); do grep -q 'spawned at' bot-HeraldBot-idle.log && break; sleep 1; done
grep -q 'spawned at' bot-HeraldBot-idle.log || { echo 'FAIL: the idle bot did not join' >&2; exit 1; }
# a name with a slash cannot even be typed (the game parser stops it at the argument); a leading dot is refused by the name check
echo "heraldry set ..x.png HeraldBot" >&3
wait_for "import of '..x.png' refused" 20
for f in text.png huge.png link.png missing.png; do
  echo "heraldry set $f HeraldBot" >&3
  wait_for "import of '$f' refused" 20
done
echo "heraldry set arms.png HeraldBot" >&3
wait_for 'arms of HeraldBot set from arms.png' 20
echo "save-all flush" >&3
wait_for 'Saved the game' 60
kill "$IDLE_BOT" 2>/dev/null || true; wait "$IDLE_BOT" 2>/dev/null || true
ls world/data/minecraft/maps/ | grep -q '^[0-9][0-9]*\.dat$' || { echo "FAIL: no maps/<id>.dat saved (26.3 saves maps in data/minecraft/maps)" >&2; exit 1; }
stop_server

echo "---- run 2: same world, state kept; the same map id is redrawn"
start_server console2.log
wait_for 'Done (' 240
bot HeraldBot 9 "heraldry view"
expect 'got reply: .*has arms: an imported image' bot-HeraldBot.log "the imported arms survived the restart"
wait_for 'HeraldBot left the game' 40
bot HeraldBot 9 "heraldry simple fess gules argent star or"
expect 'got reply: .*Arms set; the issued map was redrawn' bot-HeraldBot.log "the issued map is redrawn after a restart"
wait_for 'HeraldBot left the game' 40
# the limit is 3 per window and in memory, so after the restart three are given and the fourth is refused
for n in 1 2 3; do
  bot HeraldBot 9 "heraldry issue"
  expect 'got reply: .*A map of the arms of HeraldBot was given' bot-HeraldBot.log "issue $n after the restart"
  wait_for 'HeraldBot left the game' 40
done
bot HeraldBot 9 "heraldry issue"
expect 'got reply: .*try again in' bot-HeraldBot.log "the fourth issue in the window is refused"
test "$(ls world/data/minecraft/maps | grep -c '^[0-9][0-9]*\.dat$')" = 1 || { echo "FAIL: more than one picture map in the world" >&2; exit 1; }
stop_server
trap - EXIT
echo "proof: heraldry on a real server (see the log lines above)"
