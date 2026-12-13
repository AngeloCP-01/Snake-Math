"""Apply the pre-registered T-017 exposure and comparison gates."""

import argparse
from datetime import datetime
import json
import re
from math import ceil
from pathlib import Path


DOWN = "DOWN:straight:4_copy"
SERIAL = 'VIVO_Y04_SERIAL'
SAMSUNG = 'SAMSUNG_SERIAL'


def registered_serial(path):
    return SAMSUNG if path.name == 'samsung-attempts.json' else SERIAL


def upload_signature(gap_ns, overlap_ns, render_associations):
    return gap_ns > 500_000_000 and 2 * overlap_ns > gap_ns and render_associations == 1


def matched_down(gaps):
    elapsed = uploads = over100 = over500 = 0
    durations = []
    for duration, upload in gaps:
        durations.append(duration)
        elapsed += duration
        uploads += int(upload)
        over100 += duration > 100_000_000
        over500 += duration > 500_000_000
        if elapsed >= 25_000_000_000:
            break
    seconds = elapsed / 1e9
    durations.sort()
    timing = {f"p{p}Ms": durations[ceil(len(durations) * p / 100) - 1] / 1e6 if durations else None
              for p in (50, 95, 99)}
    return dict(seconds=seconds, qualified=seconds >= 25, uploadCount=uploads,
                count=len(durations), **timing, maxMs=durations[-1] / 1e6 if durations else None,
                over100=over100, over500=over500,
                over100PerMinute=60 * over100 / seconds if seconds else None,
                over500PerMinute=60 * over500 / seconds if seconds else None,
                uploadPerMinute=60 * uploads / seconds if seconds else None)


def evaluate_candidate(first, candidates, restored):
    arms = [first, *candidates, restored]
    if len(candidates) != 2 or not all(arm and arm["qualified"] for arm in arms):
        return dict(pacing="inconclusive", upload="inconclusive")
    pacing = all(run["gaps"]["p95Ms"] <= 50 and run["gaps"]["p99Ms"] <= 83.4
                 and run["gaps"]["over500"] == 0
                 and all(run["gaps"]["over100PerMinute"] < control["gaps"]["over100PerMinute"]
                         for control in (first, restored)) for run in candidates)
    uploads = [run.get("uploadSignatureCount", run["matchedDown"]["uploadCount"]) for run in candidates]
    control_uploads = [run["matchedDown"]["uploadCount"] for run in (first, restored)]
    ambiguous_freeze = any(gap["gapNs"] > 500_000_000 and
                           str(gap["nextDraw"].get("render_associations")) != "1"
                           for run in candidates for gap in run.get("longGaps", []))
    clean_controls = all(control_uploads) and not ambiguous_freeze
    return dict(pacing="pass" if pacing else "fail",
                upload="fail" if any(uploads) else "pass" if clean_controls else "inconclusive")


ROLES = [('candidate-reference','reference'), ('candidate-first','visible_shading'),
         ('candidate-repeat','visible_shading'), ('candidate-restored','reference'),
         ('play-reference','reference'), ('play-corrected','visible_shading')]


def validate_series(rows):
    if ([(r['role'], r['mode']) for r in rows] != ROLES or
            len({r['series'] for r in rows}) != 1 or not re.fullmatch('[a-f0-9]{12}',rows[0]['series']) or
            any(r['pair'] != 't017' or r['runId'] != f"t017-{r['series']}-{i}"
                for i,r in enumerate(rows,1))):
        raise ValueError('Expected a single fresh series in registered order')


def check_build(manifest, hashes):
    if manifest.get('pair') != 't017' or any(manifest.get(k) != v for k,v in hashes.items()):
        raise ValueError('Unqualified APK hashes or pair')


def savings(metrics):
    counts = metrics.get('shading', {})
    if not counts.get('draws') or counts['missingDraws']:
        return False
    skipped = counts['fs'] + counts['ms']
    return (counts['a'] > 0 and counts['f'] + counts['fs'] == counts['a']
            and counts['m'] + counts['ms'] == counts['a']
            and (skipped == 0 if metrics['mode'] == 'reference' else 0 < skipped <= counts['a']))


def has_motion(metrics):
    strata = [k for k,v in metrics.get('exposureByStratumSeconds', {}).items() if v > 0]
    crossings = {name.split(':')[0] for name in strata if name.endswith(':head_crossing')}
    return (any(':turn:' in name for name in strata) and bool(crossings & {'LEFT','RIGHT'})
            and bool(crossings & {'UP','DOWN'}))


def qualify(metrics):
    return (metrics.get('eligibleSeconds', 0) >= 100 and metrics['matchedDown']['qualified']
            and metrics['matchedDown']['seconds'] >= 25 and has_motion(metrics) and savings(metrics))


def match_turns(reference, corrected):
    from analyze import distribution

    def bands(samples):
        grouped = {}
        for s in sorted(samples, key=lambda row: row['recognitionNs']):
            n = s['length']
            if n < 19:
                continue
            key = (19 if n < 25 else 25 if n < 32 else 32, s['queueDepth'])
            grouped.setdefault(key, []).append(dict(s, recognitionToPlan=
                s['recognitionToAcceptance'] + s['acceptanceToPlan']))
        return grouped

    a, b = bands(reference), bands(corrected)
    sizes = {key: min(len(a[key]),len(b[key])) for key in a.keys() & b.keys()}

    def summarize(groups):
        eligible = [s for group in groups.values() for s in group]
        matched = [s for k in sorted(sizes) for s in groups[k][:sizes[k]]]
        timing = {k: distribution([s[k] for s in matched]) for k in
                  ('recognitionToAcceptance','recognitionToPlan','recognitionToDisplay')}
        return dict(eligible=eligible, matched=matched, timing=timing)

    return dict(qualified=sum(sizes.values()) >= 10, perBand={str(k):v for k,v in sizes.items()},
                reference=summarize(a), corrected=summarize(b))


def selected_rows(register, reg):
    rows = [r for r in reg['attempts'] if r['series'] == reg['selectedSeries']]
    validate_series(rows)
    for index,retry in enumerate(reg.get('retries', []),2):
        prior = rows[3]
        expected = dict(rows[3], runId=f"t017-{reg['selectedSeries']}-4-r{index}", replaces=prior['runId'])
        if reg['serial'] != SAMSUNG or retry != expected:
            raise ValueError('Invalid reference retry')
        failed = json.loads((register.parent/'receipts'/prior['runId']/'attempt.json').read_bytes())
        if (failed['runId'],failed['mode'],failed['serial'],failed['status']) != (
                prior['runId'],'reference',SAMSUNG,'failed'):
            raise ValueError('Cannot replace a completed or unrelated reference')
        rows[3] = retry
    if 'playRetries' in reg:
        from capture import pair_hashes, sha256
        expected = [dict(r, runId=r['runId']+'-r2', replaces=r['runId']) for r in rows[4:]]
        if reg['serial'] != SAMSUNG or reg['playRetries'] != expected:
            raise ValueError('Invalid Samsung play restart')
        for row in rows[4:]:
            folder = register.parent/'receipts'/row['runId']
            failure = json.loads((folder/'qualification-failure.json').read_bytes())
            manifest = json.loads((folder/'manifest.json').read_bytes())
            attempt = json.loads((folder/'attempt.json').read_bytes())
            check_build(manifest, pair_hashes('t017'))
            if (failure != dict(status='failed', error='zero eligible exposure')
                    or (folder/'metrics-parse-clean.json').exists()
                    or attempt['status'] != 'captured'
                    or attempt['manifestSha256'] != sha256(folder/'manifest.json')
                    or manifest['role'] != row['role']
                    or any((m['runId'],m['mode'],m['scenario'],m['serial']) !=
                           (row['runId'],row['mode'],'ordinary',SAMSUNG) for m in (manifest,attempt))):
                raise ValueError('Only empty ordinary runs may be replaced')
        rows[4:] = expected
    return rows


def compare(register):
    from capture import pair_hashes, sha256
    reg = json.loads(register.read_bytes())
    if reg['serial'] != registered_serial(register) or len({r['runId'] for r in reg['attempts']}) != len(reg['attempts']):
        raise ValueError('Different phone or duplicate run ID')
    if not reg['attempts'] and 'selectedSeries' not in reg:
        return dict(pacing='inconclusive', upload='inconclusive', turns=match_turns([], []),
                    arms=[], reason='No qualified device series registered')
    rows = selected_rows(register,reg)
    hashes = pair_hashes('t017')
    arms, last = [], None
    for i, entry in enumerate(rows):
        run = entry['runId']
        folder = register.parent / 'receipts' / run
        if not (folder/'metrics-parse-clean.json').exists() or (folder/'qualification-failure.json').exists():
            arms.append(None)
            continue
        manifest = json.loads((folder/'manifest.json').read_bytes())
        attempt = json.loads((folder/'attempt.json').read_bytes())
        metrics = json.loads((folder/'metrics-parse-clean.json').read_bytes())
        check_build(manifest, hashes)
        start = datetime.fromisoformat(manifest['startedUtc'])
        if last and start <= last:
            raise ValueError('Out-of-order capture')
        last = start
        if (attempt['status'] != 'captured' or sha256(folder/'manifest.json') != attempt['manifestSha256']
                or manifest['serial'] != reg['serial'] or manifest['chunkSeconds'] != 7
                or any(manifest[k] != entry[k] for k in ('role','mode','runId'))
                or any(metrics[k] != manifest[k] for k in ('mode','runId','scenario'))
                or metrics['manifestSha256'] != attempt['manifestSha256']
                or (i < 4 and (manifest['scenario'],manifest['replayRoute'],manifest['seconds']) !=
                    ('replay','two_axis_wrap',215))
                or (i >= 4 and (manifest['scenario'] != 'ordinary' or not 0 < manifest['seconds'] <= 300))):
            raise ValueError('Wrong identity, route or duration for ' + run)
        arms.append(dict(metrics, qualified=qualify(metrics) if i < 4 else True))
    verdict = evaluate_candidate(arms[0], arms[1:3], arms[3])
    turns = match_turns(*(arm['response19Plus']['queuedSamples'] if arm else [] for arm in arms[4:]))
    return dict(**verdict, turns=turns, arms=arms)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('register', type=Path)
    print(json.dumps(compare(parser.parse_args().register), indent=2))
