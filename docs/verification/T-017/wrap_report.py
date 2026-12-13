"""Exploratory wrap timing from the existing parse-clean presentation audits."""
import csv
import json
from collections import defaultdict
from itertools import pairwise
from pathlib import Path

from analyze import distribution, number
from compare import selected_rows


def phase(history, head, length):
    if history.get(head) is None:
        return 'unknown'
    if history[head]:
        return 'crossing'
    if history.get(head - 1):
        return 'after'
    if history.get(head + 1):
        return 'before'
    # For n cells, the n-1 previous moves connect the committed tail to the head.
    body = [history.get(i) for i in range(head - length + 1, head)]
    if any(body):
        return 'body'
    if None in body or history.get(head + 1) is None:
        return 'unknown'
    return 'clear'


def summarize(rows, metrics):
    histories = defaultdict(dict)
    chunks = defaultdict(list)
    def key(r):
        return r['chunk'], r['upid'], r['session'], r['epoch']

    for row in rows:
        if row['selectedPresentation'] == '1':
            chunks[row['chunk']].append(row)
        crossing = number(row, 'crossing')
        if row['qualifyingDraw'] == '1' and crossing is not None:
            if histories[key(row)].setdefault(int(row['head']), crossing) != crossing:
                raise ValueError('Conflicting crossing markers')

    groups = defaultdict(list)
    for chunk in chunks.values():
        for a,b in pairwise(sorted(chunk, key=lambda r: int(r['presented']))):
            if key(a) != key(b) or a['qualifyingPresentation'] != '1' or b['qualifyingPresentation'] != '1':
                continue
            start = int(a['presented'])
            prior = number(b,'prior_app_presentation') or start
            gap = int(b['presented']) - max(start, prior)
            if gap <= 0:
                continue
            length = int(a['length'])
            label = ('unknown' if prior > start or number(a,'crossing') is None else
                     phase(histories[key(a)],int(a['head']),length))
            groups['all'].append(gap)
            if length >= 19:
                groups[label].append(gap)
                copies = 'unknown' if prior > start else a['copies']
                groups['copies-'+copies].append(gap)
                groups['19+'].append(gap)
    if (len(groups['all']) != metrics['gaps']['count'] or
            sum(groups['all']) != round(metrics['eligibleSeconds']*1e9) or
            sum(g > 100_000_000 for g in groups['all']) != metrics['gaps']['over100']):
        raise ValueError('Presentation coverage differs from the registered analysis')
    result = {}
    for name, gaps in sorted(groups.items()):
        seconds = sum(gaps)/1e9
        long = sum(g > 100_000_000 for g in gaps)
        result[name] = dict(distribution(gaps),seconds=seconds,over100=long,perMinute=60*long/seconds)
    return result


if __name__ == '__main__':
    root = Path(__file__).resolve().parent
    register = root/'samsung-attempts.json'
    results = {}
    for entry in selected_rows(register, json.loads(register.read_bytes())):
        run = entry['runId']
        metrics = json.loads((root/'receipts'/run/'metrics-parse-clean.json').read_bytes())
        with (root/'local'/run/'eligibility-parse-clean.csv').open(encoding='utf-8-sig',newline='') as f:
            results[run] = summarize(csv.DictReader(f), metrics)
    print(json.dumps(results,indent=2))
