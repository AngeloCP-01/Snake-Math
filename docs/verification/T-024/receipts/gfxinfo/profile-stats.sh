#!/bin/bash
# median / p90 of per-phase times (ms) from a framestats dump: bash profile-stats.sh <dump>
tmp=$(mktemp)
grep -E "^(Total frames rendered|Janky frames:|50th|90th|Number |50th gpu|90th gpu)" "$1" | head -20
awk -F, '
/^---PROFILEDATA---/ { inside = !inside; header = 0; next }
inside && /^Flags/ { for (i=1;i<=NF;i++) col[$i]=i; next }
inside && $1 == 0 {
  ui = ($col["SyncQueued"] - $col["DrawStart"])/1e6
  sync = ($col["IssueDrawCommandsStart"] - $col["SyncStart"])/1e6
  issue = ($col["SwapBuffers"] - $col["IssueDrawCommandsStart"])/1e6
  swap = ($col["FrameCompleted"] - $col["SwapBuffers"])/1e6
  gpu = ($col["GpuCompleted"] - $col["SwapBuffers"])/1e6
  total = ($col["FrameCompleted"] - $col["IntendedVsync"])/1e6
  print ui, sync, issue, swap, gpu, total
}' "$1" > "$tmp"
n=$(wc -l < "$tmp"); echo "frames=$n"
i=1; for name in ui_record_draw sync issue_draw_commands swap_to_complete swap_to_gpu_done total; do
  cut -d' ' -f$i "$tmp" | sort -g | awk -v n=$n -v name=$name '{v[NR]=$1; s+=$1} END {printf "%-22s p50=%.2f p90=%.2f mean=%.2f\n", name, v[int(NR*.5)+1], v[int(NR*.9)], s/NR}'; i=$((i+1)); done
rm "$tmp"
