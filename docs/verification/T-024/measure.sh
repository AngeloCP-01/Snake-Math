#!/bin/bash
# usage: measure.sh <debug|pacing> <reference|mesh_bounded|canvas_mesh|default> <interior|wrap> <cells> <repeat>
#
# Plays Classic at <cells> cells on a course with ClassicLengthPlaybackTest, samples SurfaceFlinger
# --timestats for 25 s and appends one row to receipts/$CSV (default baseline.csv). The raw dump is kept in
# receipts/raw/ so summarize.sh can be rerun offline. Install the matching APK pair first.
# FIXTURE=<class#method> times another playback fixture with the same arguments and log lines (default:
# ClassicLengthPlaybackTest). RECEIPTS=<folder> writes the CSV and raw/ there instead of receipts/.
# AUDIO=1 plays the real effects and music with the round (T-029) and marks the dump "# audio=on".
# COIN=1 keeps a gold coin on the Classic board (T-040) and marks the dump "# coin=on". A test APK from before
# T-040 ignores it.
# SKIN=<id> plays in that snake (T-041) and marks the dump "# skin=<id>". A test APK from before T-041 ignores it.
# BOARD=<id> plays on that board (T-042) and marks the dump "# board=<id>". A test APK from before T-042 ignores it.
# CRITTERS=2 adds two moving critters and marks the dump "# critters=2". The default is 0.
# Uses emulator-5554 only. Run one measurement at a time, with no build running.
set -u
export MSYS_NO_PATHCONV=1

[ $# -eq 5 ] || { echo "usage: measure.sh <debug|pacing> <mode> <interior|wrap> <cells> <repeat>" >&2; exit 2; }
build=$1 mode=$2 course=$3 cells=$4 repeat=$5
case $build in
    pacing) package=com.acp.snakemath.pacing ;;
    debug) package=com.acp.snakemath ;;
    *) echo "unknown build: $build" >&2; exit 2 ;;
esac
case $mode in reference|mesh_bounded|canvas_mesh|default) ;; *) echo "unknown mode: $mode" >&2; exit 2 ;; esac
case $course in interior|wrap) ;; *) echo "unknown course: $course" >&2; exit 2 ;; esac
# Only the pacing build has the launch switch for the bounded mesh.
[ $mode != mesh_bounded ] || [ $build = pacing ] || { echo "mesh_bounded needs the pacing build" >&2; exit 2; }

adb=${ADB:-$HOME/AppData/Local/Android/Sdk/platform-tools/adb}
here=$(cd "$(dirname "$0")" && pwd)
fixture=${FIXTURE:-com.acp.snakemath.feature.classic.ClassicLengthPlaybackTest#playAtFixedLength}
receipts=${RECEIPTS:-$here/receipts}
csv="$receipts/${CSV:-baseline.csv}"
raw="$receipts/raw"
mkdir -p "$raw"
[ -f "$csv" ] || echo "build,mode,course,cells,repeat,fps,gaps,over100,over250,longest_ms,moves,expected_moves,result" > "$csv"
stamp="$build-$mode-$course-$cells-r$repeat-$(date +%Y%m%d-%H%M%S)"
instr="$raw/$stamp-instr.txt"
dump="$raw/$stamp.txt"

a() { "$adb" -s emulator-5554 "$@"; }
runner="$package.test/androidx.test.runner.AndroidJUnitRunner"
instrumentation=
started=

# Keep the failed attempt in the CSV with its reason.
die() {
    echo "measure.sh: $*" >&2
    echo "$build,$mode,$course,$cells,$repeat,,,,,,,,error:$(echo "$*" | tr ',\r\n' ';  ')" >> "$csv"
    if [ -n "$instrumentation" ]; then
        a shell dumpsys SurfaceFlinger --timestats -disable > /dev/null
        a shell am force-stop "$package"
        wait "$instrumentation"
    fi
    exit 1
}

# Top PC processes over 3 s, as a share of all cores. Taken before the run so it does not load it.
pc_load() {
    command -v powershell > /dev/null || { echo unknown; return; }
    powershell -NoProfile -Command '$a=@{}; Get-Process | ForEach-Object { $a[$_.Id]=$_.CPU }; Start-Sleep 3
        $n=[Environment]::ProcessorCount
        $top = Get-Process | Where-Object { $a.ContainsKey($_.Id) -and $_.ProcessName -ne "Idle" } |
            ForEach-Object { New-Object psobject -Property @{N=$_.ProcessName; P=($_.CPU-$a[$_.Id])/3/$n*100} } |
            Sort-Object P -Descending | Select-Object -First 6 |
            ForEach-Object { $_.N + [char]32 + [math]::Round($_.P,1) + [char]37 }
        $roblox = @(Get-Process -Name RobloxPlayerBeta -ErrorAction SilentlyContinue)
        ($top -join "; ") + " | RobloxPlayerBeta processes=" + $roblox.Count +
            " withWindow=" + @($roblox | Where-Object { $_.MainWindowHandle -ne 0 }).Count' | tr -d '\r'
}

# Roblox window state and CPU seconds, free memory (GB), a clock (ms) and the core count. Read outside
# the sample, so that reading does not load it.
roblox_probe() {
    command -v powershell > /dev/null || { echo "unknown 0 0 0 1"; return; }
    powershell -NoProfile -Command "$(cat <<'EOF'
$sig = '[DllImport("user32.dll")] public static extern bool IsIconic(System.IntPtr w);'
Add-Type -Name Win -Namespace T024 -MemberDefinition $sig
$state = "none"; $cpu = 0
foreach ($p in @(Get-Process -Name RobloxPlayerBeta -ErrorAction SilentlyContinue)) {
    $cpu += $p.CPU
    if ($p.MainWindowHandle -eq 0) { if ($state -eq "none") { $state = "windowless" } }
    elseif (-not [T024.Win]::IsIconic($p.MainWindowHandle)) { $state = "visible" }
    elseif ($state -ne "visible") { $state = "minimized" }
}
$free = (Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory / 1MB
"{0} {1:F2} {2:F2} {3} {4}" -f $state, $cpu, $free, [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds(), [Environment]::ProcessorCount
EOF
)" | tr -d '\r'
}

a shell dumpsys power | grep -q "mWakefulness=Awake" || die "emulator screen is not awake"
a shell pm list instrumentation | tr -d '\r' | grep -q "instrumentation:$runner " || die "pacing or debug test APK is not installed"
pc=$(pc_load)

since=$(a shell date +%s | tr -d '\r').000
audio=
[ "${AUDIO:-}" = 1 ] && audio="-e smLengthAudio true"
coin=
[ "${COIN:-}" = 1 ] && coin="-e smLengthCoin true"
skin=
[ -n "${SKIN:-}" ] && skin="-e smLengthSkin $SKIN"
board=
[ -n "${BOARD:-}" ] && board="-e smLengthBoard $BOARD"
critters=
[ -n "${CRITTERS:-}" ] && critters="-e smLengthCritters $CRITTERS"
# The optional arguments each split into three words, or into none.
timeout 150 "$adb" -s emulator-5554 shell am instrument -w -e smLengthCells "$cells" -e smLengthMode "$mode" -e smLengthCourse "$course" $audio $coin $skin $board $critters \
    -e class "$fixture" "$runner" > "$instr" 2>&1 &
instrumentation=$!

fixture_log() { a logcat -t "$since" -v raw -s SM.length | tr -d '\r'; }
for _ in $(seq 120); do
    fixture_log | grep -q "^start cells=$cells mode=$mode course=$course$" && { started=yes; break; }
    kill -0 "$instrumentation" 2> /dev/null || break
    sleep 0.5
done
[ -n "$started" ] || die "fixture did not start: $(grep -m1 -E 'Exception|Error|FAIL|INSTRUMENTATION' "$instr")"

before=$(roblox_probe)
# Settle for 3 s, then sample 25 s. The uptimes are subtracted on the PC to get the exact window.
times=$(a shell 'sleep 3; dumpsys SurfaceFlinger --timestats -clear -enable > /dev/null; cat /proc/uptime
    sleep 25; cat /proc/uptime; dumpsys SurfaceFlinger --timestats -dump > /data/local/tmp/t024-ts.txt
    dumpsys SurfaceFlinger --timestats -disable > /dev/null' | tr -d '\r')
seconds=$(echo "$times" | awk 'NR==1 {s=$1} NR==2 {printf "%.2f", $1-s}')
[ -n "$seconds" ] || die "could not time the sample"
# Roblox CPU is its share of all cores between the two probes, which enclose the settle and the sample.
conditions=$(echo "$before $(roblox_probe)" | awk '{ span = ($9 - $4) / 1000
    printf "roblox_before=%s roblox_after=%s roblox_cpu_pct=%.1f free_gb_before=%.2f free_gb_after=%.2f span_s=%.0f",
        $1, $6, (span > 0 ? ($7 - $2) / span / $10 * 100 : 0), $3, $8, span }')
fixture_log | grep -q '^{' && die "fixture ended during the sample"

wait "$instrumentation"
code=$?
instrumentation=
result=$(fixture_log | grep '^{' | tail -1)
# A renderer too slow to reach an edge must still be recorded: when the crossing check is the only
# failure, keep the figures and let the result say which crossing is missing.
[ $code -eq 0 ] && [ -n "$result" ] || die "fixture failed: $(grep -m1 -E 'Error|Exception|shortMsg' "$instr")"
if [ -n "$critters" ] && [ "$CRITTERS" != 0 ]; then
    echo "$result" | grep -Fq "\"critters\":$CRITTERS" || die "fixture did not report $CRITTERS critters"
fi
if ! grep -q "^OK (1 test)" "$instr" || grep -q "FAILURES" "$instr"; then
    grep -q "java.lang.AssertionError: No crossing of" "$instr" ||
        die "fixture failed: $(grep -m1 -E 'Error:|Exception|shortMsg' "$instr")"
fi
renderer=$(fixture_log | grep '^renderer ' | tail -1)
# Edge crossings committed inside the sample window (device uptime is the fixture's clock).
window=$(echo "$times" | awk 'NR<=2 {printf "%d ", $1*1000}')
count_wraps() { fixture_log | awk -v axis="$1" -v window="$window" 'BEGIN { split(window, w, " ") }
    $1 == "wrap" && $2 == axis { split($3, t, "="); if (t[2] >= w[1] && t[2] <= w[2]) n++ } END { print n + 0 }'; }
wraps_x=$(count_wraps x) wraps_y=$(count_wraps y)
# The interior course must stay inside; summarize.sh fails a wrap sample that missed an edge.
if [ $course = interior ]; then
    [ $wraps_x -eq 0 ] && [ $wraps_y -eq 0 ] || die "interior sample crossed an edge: x=$wraps_x y=$wraps_y"
fi

{
    echo "# build=$build mode=$mode course=$course cells=$cells repeat=$repeat"
    echo "# sampled_seconds=$seconds"
    echo "# fixture=$result"
    echo "# sample_wraps_x=$wraps_x sample_wraps_y=$wraps_y"
    echo "# $renderer"
    echo "# pc_top=$pc"
    echo "# conditions $conditions"
    [ -z "$audio" ] || echo "# audio=on"
    [ -z "$coin" ] || echo "# coin=on"
    [ -z "$skin" ] || echo "# skin=$SKIN"
    [ -z "$board" ] || echo "# board=$BOARD"
    [ -z "$critters" ] || echo "# critters=$CRITTERS"
    fixture_log | grep '^pace ' | sed 's/^/# /'
    a shell cat /data/local/tmp/t024-ts.txt | tr -d '\r'
} > "$dump"
row=$(bash "$here/summarize.sh" "$dump" 2>&1) || die "$row"
case $row in *no_x_crossing* | *no_y_crossing*) ;; *) rm -f "$instr" ;; esac
echo "$row" >> "$csv"
echo "$row"
echo "sampled=${seconds}s wraps_in_sample=$wraps_x,$wraps_y $result"
echo "$renderer"
echo "pc: $pc"
echo "conditions: $conditions"
