"""Single writer for the T-016 Y04 allowance. Run from the project root after API 34 qualification."""
from contextlib import nullcontext
from datetime import datetime, timezone
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import time
import uuid

import verify_run

ROOT = Path(__file__).resolve().parent
OUT = ROOT / 'receipts'
LEDGER = OUT / 'vivo-ledger.json'
SERIAL = 'VIVO_Y04_SERIAL'
APP = 'com.acp.snakemath'
PACKAGES = {'debug': APP, 'companion': APP + '.test'}
OLD = 'visibleShadingMatchesReferenceAcrossSeams'
DIAG = 'diagnoseVisibleShadingParity'


def remaining(elapsed, reserve, restoring):
    return 900 - elapsed - (0 if restoring else reserve)


def status(log, method):
    codes = re.findall(r'test=(\w+)\nINSTRUMENTATION_STATUS_CODE: (-?\d+)', log)
    if 'numtests=1\n' not in log or 'INSTRUMENTATION_CODE: -1' not in log:
        return 'invalid'
    if codes == [(method, '1'), (method, '0')] and 'OK (1 test)' in log:
        return 'passed'
    if (method == OLD and codes == [(method, '1'), (method, '-2')] and
            'Tests run: 1,  Failures: 1' in log and 'AssertionError: Pixel mismatch at width=' in log):
        return 'pixel mismatch'
    return 'invalid'


def read(file):
    return json.loads(file.read_bytes())


def sha(file):
    with Path(file).open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def main():
    qualification = read(OUT / 'api34-qualification.json')
    new = read(OUT / 'apk-identities.json')['variants']
    old = read(ROOT.parent / 'T-015/receipts/apk-identities.json')['variants']
    if qualification['variants'] != new or qualification['verified']['invalid']:
        raise ValueError('Unqualified pair')
    for artifacts in (new, old):
        for item in artifacts.values():
            if sha(item['path']) != item['sha256']:
                raise ValueError(item)
    ledger = read(LEDGER) if LEDGER.exists() else dict(serial=SERIAL, activeSeconds=0, attempts=[])
    if ledger['serial'] != SERIAL or any('endUtc' not in a for a in ledger['attempts']):
        raise ValueError('Resolve previous ledger interruption before resuming')
    if ledger['attempts'] and ledger['attempts'][-1].get('mutated') and not ledger['attempts'][-1].get('restored'):
        raise ValueError('Outstanding restoration')
    prior = ledger['activeSeconds']
    run = 'Vivo' + uuid.uuid4().hex[:12]
    folder = OUT / run
    folder.mkdir()
    attempt = dict(run=run, reserve=180, events=[], mutated=False)
    ledger['attempts'].append(attempt)
    start = time.monotonic()
    restoring = False

    def elapsed():
        return prior + time.monotonic() - start

    def event(action, **data):
        now = datetime.now(timezone.utc).isoformat()
        ledger['activeSeconds'] = math.ceil(elapsed()*1000)/1000
        attempt['events'].append(dict(utc=now, elapsed=ledger['activeSeconds'], action=action, **data))
        temp = LEDGER.with_suffix('.tmp')
        temp.write_text(json.dumps(ledger, indent=2)+'\n')
        temp.replace(LEDGER)
        print(ledger['activeSeconds'], action, str(data)[:120], flush=True)

    def adb(*args, limit=8, dest=None):
        event('command', args=args, restoring=restoring)
        left = remaining(elapsed(), attempt['reserve'], restoring)
        if left < limit + 2:
            raise TimeoutError(f'{left:.2f}s left, cannot fit {limit}s')
        with (dest.open('xb') if dest else nullcontext(subprocess.PIPE)) as output:
            result = subprocess.run(['adb','-s',SERIAL,*args],stdout=output,stderr=subprocess.PIPE,timeout=limit)
        if result.returncode:
            raise RuntimeError(result.stderr.decode(errors='replace')[:250])
        return '' if dest else result.stdout.decode(errors='replace').replace('\r','').strip()

    def installed():
        result = {}
        for k, package in PACKAGES.items():
            path = adb('shell','pm','path',package)
            if not re.fullmatch(r'package:/data/app/[^\s]+/base\.apk',path):
                raise ValueError(f'No unique base APK for {package}')
            path = path[8:]
            digest = adb('shell','sha256sum',path).split()[0]
            if not re.fullmatch('[a-f0-9]{64}',digest):
                raise ValueError(digest)
            result[k] = dict(path=path,sha256=digest)
        return result

    def matches(actual, expected):
        return all(actual[k]['sha256']==expected[k]['sha256'] for k in PACKAGES)

    def switch(pair, label, current=None):
        for k in PACKAGES:
            if current and current[k]['sha256'] == pair[k]['sha256']:
                continue
            before = time.monotonic()
            attempt['mutated'] = True
            if sha(pair[k]['path']) != pair[k]['sha256']:
                raise ValueError('Local package changed')
            if 'Success' not in adb('install','-r',pair[k]['path'],limit=55):
                raise RuntimeError(f'Install failed for {label} {k}')
            attempt['reserve'] = max(attempt['reserve'], math.ceil(4*(time.monotonic()-before)+50))
        actual = installed()
        event(label, installed=actual)
        if not matches(actual,pair):
            raise ValueError('Installed pair mismatch')

    def instrument(method, seconds):
        args = ['shell','am','instrument','-w','-r','-e','class',
                APP+'.feature.classic.ClassicRendererExperimentTest#'+method]
        if method == DIAG:
            args += ['-e','parityRunId',run]
        args += [APP+'.test/androidx.test.runner.AndroidJUnitRunner']
        log = adb(*args, limit=seconds)
        (folder/(method+'.log')).write_text(log, encoding='utf-8')
        verdict = status(log,method)
        event(method, verdict=verdict,summary=log[-800:])
        return verdict

    def restore():
        for retry in range(4):
            try:
                current = None
                if retry:
                    if (adb('get-serialno') != SERIAL or adb('shell','getprop','ro.product.model') != model):
                        raise ValueError('Different device during recovery')
                    current = installed()
                switch(original,'restored',current)
                attempt['restored'] = True
                return
            except (RuntimeError,subprocess.TimeoutExpired,OSError,IndexError) as exc:
                event('restoration interrupted',error=repr(exc))
                if retry == 3 or remaining(elapsed(),0,True) < 25:
                    raise
                time.sleep(5)

    event('start', priorSeconds=prior,serial=SERIAL)
    try:
        if adb('get-state') != 'device':
            raise ValueError('Unavailable')
        model = adb('shell','getprop','ro.product.model')
        device = dict(model=model, manufacturer=adb('shell','getprop','ro.product.manufacturer'),
                      sdk=adb('shell','getprop','ro.build.version.sdk'),serial=adb('get-serialno'))
        event('identity',device=device)
        if model != 'V2430' or device['manufacturer'].lower() != 'vivo' or device['serial'] != SERIAL:
            raise ValueError(device)
        initial = installed()
        event('initial',installed=initial)
        original = old
        if not matches(initial,old):
            original = {}
            for k in PACKAGES:
                path = ROOT/'local'/(run+k+'.apk')
                adb('pull', initial[k]['path'], str(path),limit=30)
                if sha(path) != initial[k]['sha256']:
                    raise ValueError('Backup hash mismatch')
                original[k] = dict(path=path.as_posix(),sha256=sha(path))
            event('verified backup',artifacts=original)
            switch(old,'archived')
        if instrument(OLD,115) == 'invalid':
            raise ValueError('Archived runner failed outside pixel assertion')
        if remaining(elapsed(),attempt['reserve'],False) < 495:
            raise TimeoutError('Insufficient time to switch and collect')
        switch(new,'diagnostic')
        available = int(remaining(elapsed(),attempt['reserve'],False))-85
        if available < 360:
            raise TimeoutError('Insufficient diagnostic allowance')
        verdict = instrument(DIAG,min(530,available))
        archive = ROOT/'local'/(run+'.tar')
        adb('exec-out','run-as',APP,'tar','-cf','-','-C','files/t016',run,limit=50,dest=archive)
        event('transfer complete',size=archive.stat().st_size)
    except BaseException as exc:
        event('interruption',error=repr(exc))
        raise
    finally:
        restoring = True
        try:
            if attempt['mutated']:
                event('restoration started')
                restore()
            elif 'initial' in locals():
                final = installed()
                event('unchanged',installed=final)
                attempt['restored'] = matches(final,initial)
                if not attempt['restored']:
                    raise ValueError('Initial package hashes changed')
        except BaseException as exc:
            event('restoration unverified',error=repr(exc))
            raise
        finally:
            attempt['endUtc'] = datetime.now(timezone.utc).isoformat()
            event('end',restored=attempt.get('restored'))

    # Device access has ended. Hash and inspect the local archive independently.
    verify_run.unpack(run,archive)
    if verdict != 'passed':
        raise ValueError('Diagnostic runner failed')


if __name__ == '__main__':
    import msvcrt
    with (ROOT/'local/vivo.lock').open('a+b') as lock:
        lock.seek(0)
        msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
        main()
