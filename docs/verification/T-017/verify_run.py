"""Verify the exact T-017 course independently of the instrumentation result."""
import hashlib
import json
from pathlib import Path
import re
import struct
import sys
import tarfile

HERE = Path(__file__).resolve().parent
COURSE = HERE.parent / 'T-016/receipts/ApiParity02/boards/manifest.json'
COURSE_HASH = 'f069167c466179a8ed88355ea3b027c263dee6d6ec11979e2aa54651e7e5fc49'


def require(ok, detail):
    if not ok:
        raise ValueError(detail)


def require_clean(summary):
    require(not summary['differences'], summary['differences'])
    require(not summary['invalid'] and not summary['outcomes'], 'invalid or intervention')
    require([summary[k] for k in ('samples', 'draws', 'comparisons', 'targets', 'pngs')] ==
            [392, 392, 224, 16, 616], 'incomplete evidence')


def validate(m):
    # Pin only the ordered fixture poses and comparison graph. Never compare pixels across devices.
    data = COURSE.read_bytes()
    require(hashlib.sha256(data).hexdigest() == COURSE_HASH, 'course changed')
    course = json.loads(data)
    ids, samples, files = set(), {}, set()
    hashes = m['sha256']
    require(not m['outcomes'], 'investigation entered')
    require(len(m['samples']) == 392 and len(m['comparisons']) == 224, 'incomplete course')
    targets = 0
    for s, expected in zip(m['samples'], course['samples']):
        name = s['name']
        require(all(s[k] == expected[k] for k in ('name', 'mode', 'ordinal', 'widthDp', 'phase',
                                                  'previous', 'png')), name)
        require(s['valid'] and not s['repeatedPrevious'] and s['restore'] is None and
                s['config'] == 'ARGB_8888' and s['colorSpace'].startswith('sRGB ') and
                len(s['draws']) == 1 and name not in samples, name)
        d, = s['draws']
        pose = expected['draws'][0]
        require(all(d[k] == pose[k] for k in ('sample', 'identity', 'phase', 'grid', 'head', 'tail',
                                              'visits', 'heading', 'move', 'firstInterval', 'apples',
                                              'translations')), name)
        require(d['id'] > 0 and d['id'] not in ids and d['countsMatch'] and d['size'] == s['size'], name)
        ids.add(d['id'])
        samples[name] = s
        files.add(s['png'])
        copies = d['copies']
        require([c['offset'] for c in copies] == d['translations'] and copies, name)
        masks = [c['original'] for c in copies]
        ref = s['mode'] == 'reference'
        require(all(c['original'] == c['returned'] and c['original'] in ((3,) if ref else (1, 2, 3))
                    for c in copies), name)
        require(d['observed'] == [len(copies)] + [28 * sum(bool(mask & bit) for mask in masks)
                                                   for bit in (1, 2)], name)
        if not name.startswith('lead'):
            targets += 1
            require(masks == ([3]*4 if ref else [2, 2, 3, 3]), name)
            require(d['observed'] == [4, 112 if ref else 56, 112], name)
            for k in 'RC':
                prior = samples[s['previous'][:-1] + k]
                require(prior['ordinal'] == 41 and prior['phase'] == 1 and
                        hashes[prior['png']] != hashes[s['png']], 'stale ' + name)
    differences = []
    for c, expected in zip(m['comparisons'], course['comparisons']):
        a, b = c['a'], c['b']
        require(all(c[k] == expected[k] for k in ('a', 'b', 'mask')), (a, b))
        files.add(c['mask'])
        same_pose = samples[b]['previous'] != a
        require(c['comparable'] and c['problem'] is None and c['count'] >= 0 and
                c['sameAs'] == (c['count'] == 0), (a, b))
        if c['sameAs'] != same_pose or (hashes[a+'.png'] == hashes[b+'.png']) != same_pose:
            differences.append([a, b, c['count']])
    require(set(hashes) == files, 'file inventory')
    result = dict(run=m['runId'], samples=len(samples), draws=len(ids), comparisons=len(m['comparisons']),
                  targets=targets, pngs=len(files), differences=differences, invalid=[], outcomes=m['outcomes'])
    require_clean(result)
    return result


def verify(run):
    out = HERE / 'receipts' / run
    folder = out / 'boards'
    data = (folder / 'manifest.json').read_bytes()
    m = json.loads(data)
    require(m['runId'] == run, 'wrong run')
    result = validate(m)
    sizes = {s['png']: s['size'] for s in m['samples']}
    sizes.update({p['mask']: sizes[p['a']+'.png'] for p in m['comparisons']})
    require({p.name for p in folder.iterdir()} == set(sizes) | {'manifest.json'}, 'unexpected files')
    for filename, size in sizes.items():
        png = (folder / filename).read_bytes()
        require(png.startswith(b'\x89PNG\r\n\x1a\n') and list(struct.unpack('>II', png[16:24])) == size
                and hashlib.sha256(png).hexdigest() == m['sha256'][filename], filename)
    result.update(manifestSHA256=hashlib.sha256(data).hexdigest(), reference=[112,112], candidate=[56,112])
    (out / 'verified.json').write_text(json.dumps(result, indent=2)+'\n')
    return result


def unpack(run, archive):
    require(re.fullmatch('[A-Za-z0-9]{1,32}', run), run)
    out = HERE / 'receipts' / run / 'boards'
    out.mkdir()
    with tarfile.open(archive, 'r:') as tar:
        for item in tar:
            if item.isdir() and item.name.rstrip('/') == run:
                continue
            require(item.isfile() and re.fullmatch(run + r'/(manifest\.json|[a-zA-Z0-9]+\.png)', item.name),
                    item.name)
            with (out / Path(item.name).name).open('xb') as dest:
                dest.write(tar.extractfile(item).read())
    return verify(run)


if __name__ == '__main__':
    print(unpack(*sys.argv[1:]) if len(sys.argv) == 3 else verify(sys.argv[1]))
