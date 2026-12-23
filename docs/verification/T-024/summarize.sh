#!/bin/bash
# usage: summarize.sh <saved-dump>...
# Prints one CSV row per file saved by measure.sh:
#   build,mode,course,cells,repeat,fps,gaps,over100,over250,longest_ms,moves,expected_moves,result
#
# Reads the app layer's present-to-present histogram from a SurfaceFlinger --timestats dump
# ("present2present" inside the layer section; the global "presentToPresent" one is ignored).
# A bucket label is the upper bound of its bucket, so over250 is exact, while the 102 ms bucket
# also holds 99-100 ms gaps. They are counted in over100, which errs against passing.
# Gaps above 1000 ms are counted in the 1000 ms bucket.
# A wrap-course sample that committed no side-edge or no top/bottom crossing cannot pass.
set -u

[ $# -ge 1 ] || { echo "usage: summarize.sh <saved-dump>..." >&2; exit 2; }

status=0
for file in "$@"; do
    awk -v file="$file" '
    function fail(message) { printf "%s: %s\n", file, message > "/dev/stderr"; failed = 1; exit 1 }
    { sub(/\r$/, "") }
    /^# build=/ { for (i = 2; i <= NF; i++) { split($i, kv, "="); meta[kv[1]] = kv[2] } next }
    /^# sampled_seconds=/ { split($0, kv, "="); seconds = kv[2] + 0; next }
    /^# sample_wraps_x=/ { for (i = 2; i <= NF; i++) { split($i, kv, "="); meta[kv[1]] = kv[2] } next }
    /^# fixture=/ {
        if (match($0, /"elapsedMs":[0-9]+/)) elapsed = substr($0, RSTART + 12, RLENGTH - 12) + 0
        if (match($0, /"moves":[0-9]+/)) moves = substr($0, RSTART + 8, RLENGTH - 8) + 0
        next
    }
    /^uid = / { inside = 0; next }
    /^layerName = / {
        app = meta["build"] == "pacing" ? "com.acp.snakemath.pacing" : "com.acp.snakemath"
        inside = index($3, app "/com.acp.snakemath.app.MainActivity#") == 1
        next
    }
    inside && /^present2present histogram is as below:/ {
        if ((getline) <= 0) fail("app layer histogram is cut off")
        layers++
        for (i = 1; i <= NF; i++) {
            split($i, kv, "=")
            label = kv[1] + 0; count = kv[2] + 0
            if (count == 0) continue
            gaps += count
            if (label > 100) over100 += count
            if (label > 250) over250 += count
            if (label > longest) longest = label
        }
    }
    END {
        if (failed) exit 1
        if (meta["build"] == "" || meta["course"] == "") fail("missing build or course header")
        if (seconds <= 0) fail("missing sampled_seconds header")
        if (elapsed <= 0 || moves == "") fail("missing fixture header")
        if (layers != 1) fail("expected one app layer histogram, found " layers + 0)
        if (gaps <= 0) fail("app layer histogram has no gaps")
        fps = gaps / seconds
        expected = elapsed / 240
        miss = ""
        if (fps < 30) miss = miss "+fps"
        if (over100 > gaps * 0.01) miss = miss "+over100"
        if (over250 > 0) miss = miss "+over250"
        if (moves < expected * 0.95) miss = miss "+moves"
        if (meta["course"] == "wrap") {
            if (meta["sample_wraps_x"] + 0 == 0) miss = miss "+no_x_crossing"
            if (meta["sample_wraps_y"] + 0 == 0) miss = miss "+no_y_crossing"
        }
        result = miss == "" ? "pass" : "fail:" substr(miss, 2)
        printf "%s,%s,%s,%d,%d,%.1f,%d,%d,%d,%d,%d,%.1f,%s\n", meta["build"], meta["mode"], meta["course"], meta["cells"], \
            meta["repeat"], fps, gaps, over100, over250, longest, moves, expected, result
    }' "$file" || status=1
done
exit $status
