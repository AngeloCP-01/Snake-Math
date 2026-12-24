#!/bin/bash
# usage: pace.sh <dump>...
# One CSV row per dump saved by measure.sh. Times are ms per move:
#   late = waiting to wake up, tick = game rules, rest = history until the commit, delay = all three.
# pace_pct is what happened. carried_pct is what the same delays give when delays up to 60 ms are absorbed.
set -u
echo "file,moves,late,tick,rest,delay,delay_p95,delay_max,over60,shortest_gap,pace_pct,carried_pct"
for file in "$@"; do
    awk -v file="$(basename "$file")" '
    /^# pace / {
        for (i = 3; i <= NF; i++) { split($i, kv, "="); v[kv[1]] = kv[2] + 0 }
        n++
        late += v["woke"] - v["due"]; tick += v["ticked"] - v["woke"]; rest += v["committed"] - v["ticked"]
        d = v["committed"] - v["due"]
        if (d > 60) { over++; lost += d }
        for (j = n; j > 1 && sorted[j - 1] > d; j--) sorted[j] = sorted[j - 1]
        sorted[j] = d
        if (n == 1) first = v["committed"]
        else { gap = v["committed"] - last; if (n == 2 || gap < shortest) shortest = gap }
        last = v["committed"]
    }
    END {
        if (n < 2) { print file ": no pace rows" > "/dev/stderr"; exit 1 }
        p95 = int(n * 0.95); if (p95 < n * 0.95) p95++
        printf "%s,%d,%.1f,%.1f,%.1f,%.1f,%d,%d,%d,%d,%.1f,%.1f\n", file, n, late / n, tick / n, rest / n,
            (late + tick + rest) / n, sorted[p95], sorted[n], over, shortest,
            24000 * (n - 1) / (last - first), 24000 * n / (240 * n + lost)
    }' "$file" || exit 1
done
