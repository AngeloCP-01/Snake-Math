"""Separate app drawing from render/presentation cost in the bounded raw frame buffer."""
import csv
import json
from pathlib import Path
import sys


def percentile(values, fraction):
    ordered = sorted(values)
    return ordered[min(len(ordered) - 1, round((len(ordered) - 1) * fraction))]


for argument in sys.argv[1:]:
    path = Path(argument)
    lines = [line.strip() for line in path.read_text(encoding='utf-8').splitlines() if line.strip()]
    rows = []
    header = None
    for line in lines:
        if line.startswith('Flags,') and 'IntendedVsync' in line:
            header = next(csv.reader([line.rstrip(',')]))
        elif header and line[0].isdigit() and ',' in line:
            values = next(csv.reader([line.rstrip(',')]))
            if len(values) >= len(header):
                record = dict(zip(header, map(int, values)))
                if record['Flags'] == 0 and 0 < record['FrameCompleted'] - record['IntendedVsync'] < 5_000_000_000:
                    rows.append(record)
    metrics = {}
    for name, start, end in [('app_draw_ms', 'DrawStart', 'SyncQueued'),
                             ('render_issue_ms', 'IssueDrawCommandsStart', 'SwapBuffers'),
                             ('end_to_end_ms', 'IntendedVsync', 'FrameCompleted')]:
        values = [(row[end] - row[start]) / 1e6 for row in rows if row[end] >= row[start] > 0]
        if values:
            metrics[name] = {f'p{int(p * 100)}': round(percentile(values, p), 2) for p in [.5, .9, .95, .99]}
    output = dict(raw_buffer_samples=len(rows), metrics=metrics,
                  limitation='Raw framestats is a bounded recent buffer; gfxinfo histogram/counters cover the reset window.')
    path.with_suffix('.analysis.json').write_text(json.dumps(output, indent=2), encoding='utf-8')
    print(path.name, json.dumps(output))
