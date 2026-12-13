"""T-017 phone writer. Run from the project root after Studio API 34 qualification."""
import argparse
from contextlib import nullcontext
from datetime import datetime, timezone, timedelta
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import time
import uuid

import verify_run
from capture import capture, save, sixty_hz
from compare import ROLES, SERIAL, SAMSUNG, registered_serial, validate_series

ROOT = Path(__file__).resolve().parent
OUT = ROOT / 'receipts'
LEDGER = OUT / 'vivo-ledger.json'
PHONES = {SERIAL: ('vivo', 'V2430'), SAMSUNG: ('samsung', 'SM-A366U')}
APP = 'com.acp.snakemath'
PACKAGES = {'debug': APP, 'companion': APP + '.test'}
OLD = 'visibleShadingMatchesReferenceAcrossSeams'
COUNT = 'fourCopyDownSkipsAtLeastOneGroup'
DIAG = 'verifyCorrectedShadingParity'
EXP = APP+'.feature.classic.ClassicRendererExperimentTest'
RUNNER = APP+'.test/androidx.test.runner.AndroidJUnitRunner'


def remaining(elapsed, reserve, restoring, play=False):
    return 2700 - elapsed - (0 if restoring else max(180,reserve) + (0 if play else 720))


def status(log, method):
    codes = re.findall(r'test=(\w+)\nINSTRUMENTATION_STATUS_CODE: (-?\d+)', log)
    if (re.findall(r'numtests=(\d+)', log) == ['1','1'] and
            log.strip().endswith('INSTRUMENTATION_CODE: -1') and 'OK (1 test)' in log and
            codes == [(method,'1'),(method,'0')]):
        return 'passed'
    return 'invalid'


def read(file):
    return json.loads(file.read_bytes())


def sha(file):
    with Path(file).open('rb') as stream:
        return hashlib.file_digest(stream,'sha256').hexdigest()


def checked_pair():
    identity = read(OUT/'apk-identities.json')
    pair = identity['variants']
    if (sha(identity['inputs']) != identity['inputsSha256'] or
            any(sha(a['path']) != a['sha256'] for a in pair.values()) or
            any(sha(p) != h for h,p in (line.split('  ',1) for line in Path(identity['inputs']).read_text().splitlines()))
            or identity['jvm']['tests'] < 111 or any(identity['jvm'][k] for k in ('skipped','errors','failures'))
            or identity['lint']['Error'] or identity['lint']['Fatal']):
        raise ValueError('Unverified build or changed inputs')
    isolation = read(OUT/'release-isolation.json')
    if any(isolation[k]['path'] != item['path'] for k,item in pair.items()):
        raise ValueError('Wrong release inspection')
    return pair


class Device:
    def __init__(self, serial, left, event=lambda *a, **kw: None):
        self.serial, self.left, self.event = serial, left, event
        self.reserve = 180
        self.mutated = False
        self.peak_before = None
        self.timeout_before = None
        self.extend_timeout = False

    def set_timeout(self,value):
        if self.serial != SAMSUNG or not value.isdecimal():
            raise ValueError('Invalid display timeout')
        self.adb('shell','settings','put','system','screen_off_timeout',value)
        if self.adb('shell','settings','get','system','screen_off_timeout') != value:
            raise RuntimeError('Display timeout readback mismatch')
        self.event('timeout verified',value=value)

    def peak(self):
        value = self.adb('shell','settings','get','system','peak_refresh_rate')
        if self.serial != SAMSUNG or not re.fullmatch(r'null|\d+(?:\.\d+)?',value):
            raise ValueError('Unverified Samsung refresh setting')
        return value

    def set_peak(self, value):
        if self.serial != SAMSUNG or not re.fullmatch(r'null|\d+(?:\.\d+)?',value):
            raise ValueError('Unexpected device or refresh setting')
        if value == 'null':
            self.adb('shell','settings','delete','system','peak_refresh_rate')
        else:
            self.adb('shell','settings','put','system','peak_refresh_rate',value)
        if self.peak() != value:
            raise RuntimeError('Refresh setting readback mismatch')
        self.event('peak verified',value=value)

    def adb(self, *args, limit=8, dest=None):
        self.event('command', args=args, limit=limit)
        if self.left() < limit + 2:
            raise TimeoutError(f'{self.left():.1f}s remaining, cannot fit {limit}s')
        with (dest.open('xb') if dest else nullcontext(subprocess.PIPE)) as output:
            result = subprocess.run(['adb','-s',self.serial,*args],stdout=output,
                                    stderr=subprocess.PIPE,timeout=limit)
        if result.returncode:
            raise RuntimeError(result.stderr.decode(errors='replace')[:250])
        return '' if dest else result.stdout.decode(errors='replace').replace('\r','').strip()

    def installed(self):
        result = {}
        packages = None
        if self.serial == SAMSUNG:
            packages = self.adb('shell','pm','list','packages',APP).splitlines()
            if any(not line.startswith('package:') for line in packages):
                raise ValueError('Invalid package inventory')
        for key, package in PACKAGES.items():
            if packages is not None and 'package:'+package not in packages:
                result[key] = dict(path=None,sha256=None)
                continue
            path = self.adb('shell','pm','path',package)
            if not re.fullmatch(r'package:/data/app/[^\s]+/base\.apk',path):
                raise ValueError('No unique base APK for ' + package)
            path = path[8:]
            digest = self.adb('shell','sha256sum',path).split()[0]
            if not re.fullmatch('[a-f0-9]{64}',digest):
                raise ValueError(digest)
            result[key] = dict(path=path,sha256=digest)
        return result

    def switch(self, pair, current):
        for key in PACKAGES:
            if current[key]['sha256'] == pair[key]['sha256']:
                continue
            if sha(pair[key]['path']) != pair[key]['sha256']:
                raise ValueError('Local package changed')
            before = time.monotonic()
            self.mutated = True
            if 'Success' not in self.adb('install','-r',pair[key]['path'],limit=55):
                raise RuntimeError('Install failed for ' + key)
            self.reserve = max(self.reserve, math.ceil(4*(time.monotonic()-before)+50))
        actual = self.installed()
        self.event('installed', installed=actual, reserve=self.reserve)
        if any(actual[k]['sha256'] != pair[k]['sha256'] for k in PACKAGES):
            raise ValueError('Installed pair mismatch')
        return actual

    def restore(self, original):
        while True:
            try:
                if (self.adb('get-serialno') != self.serial or
                        self.adb('shell','getprop','ro.product.model') != PHONES[self.serial][1]):
                    raise ValueError('Recovery identity mismatch')
                if self.timeout_before is not None:
                    self.set_timeout(self.timeout_before)
                    self.timeout_before = None
                if self.peak_before is not None:
                    self.set_peak(self.peak_before)
                    self.peak_before = None
                return self.switch(original,self.installed())
            except (RuntimeError,subprocess.TimeoutExpired,OSError,IndexError) as exc:
                self.event('restoration interrupted',error=repr(exc))
                if self.left() < 25:
                    raise
                time.sleep(4)

    def instrument(self, folder, method, seconds):
        args = ['shell','am','instrument','-w','-r','-e','class', EXP+'#'+method]
        if method == DIAG:
            args += ['-e','parityRunId',folder.name]
        log = self.adb(*args, RUNNER, limit=seconds)
        (folder/(method+'.log')).write_text(log, encoding='utf8')
        verdict = status(log, method)
        self.event(method, verdict=verdict, summary=log[-700:])
        if verdict != 'passed':
            raise ValueError('Runner failed: ' + method)

    def parity(self, folder, seconds):
        run = folder.name
        archive = ROOT/'local'/(run+'.tar')
        try:
            self.instrument(folder, DIAG, seconds)
        finally:
            self.adb('exec-out','run-as',APP,'tar','-cf','-','-C','files/t017',run,limit=60,dest=archive)
        return verify_run.unpack(run,archive)



def smoke_id(report, suffix):
    ids = report['smokes']
    matches = [name for name in ids if re.fullmatch(re.escape(report['run']+suffix) + r'[0-9]*', name)]
    if len(ids) != 3 or len(matches) != 1:
        raise ValueError('Missing or ambiguous trace smoke for ' + suffix)
    return matches[0]


def qualified(report, pair):
    from compare import has_motion, savings
    from qualify import suite_result
    if (report.get('status') != 'passed' or report.get('api') != 34 or
            not report.get('studioVisibleConfirmedBy') or report.get('variants') != pair or
            report.get('identitySHA256') != sha(OUT/'apk-identities.json') or
            report.get('releaseSHA256') != sha(OUT/'release-isolation.json')):
        raise ValueError('Missing API 34 qualification')
    run = report['run']
    folder = OUT/run
    if (suite_result((folder/'runner.log').read_text(encoding='utf8')) != report['native'] or
            status((folder/(DIAG+'.log')).read_text(encoding='utf8'),DIAG) != 'passed' or
            verify_run.verify(run) != report['verified']):
        raise ValueError('Invalid API 34 native qualification')
    for suffix,mode in [('Ref','reference'),('Cull','visible_shading'),('Input','visible_shading')]:
        smoke = OUT/smoke_id(report,suffix)
        metrics = read(smoke/'metrics-parse-clean.json')
        manifest = read(smoke/'manifest.json')
        if (metrics['mode'] != mode or metrics['runId'] != smoke.name or
                manifest['runId'] != smoke.name or manifest['mode'] != mode or
                manifest['scenario'] != ('ordinary' if suffix == 'Input' else 'replay') or
                metrics['manifestSha256'] != sha(smoke/'manifest.json') or
                manifest['appSha256'] != pair['debug']['sha256'] or
                manifest['companionSha256'] != pair['companion']['sha256'] or
                manifest['serial'] != report['serial'] or manifest['pair'] != 't017' or
                manifest['chunkSeconds'] != 7 or read(smoke/'attempt.json')['status'] != 'captured'):
            raise ValueError('Invalid API 34 trace identity')
        if suffix == 'Input':
            if not metrics['response']['matchedQueued'] or not metrics['response']['rejected']:
                raise ValueError('Incomplete ordinary input smoke')
        elif not (manifest['seconds'] == 30 and has_motion(metrics) and savings(metrics)
                  and status((smoke/'instrument.log').read_text(encoding='utf8'),
                             'productionRendererTraceFixture') == 'passed'):
            raise ValueError('Incomplete replay smoke')


def register_series(path):
    serial = registered_serial(path)
    reg = read(path) if path.exists() else dict(serial=serial,attempts=[])
    if reg['serial'] != serial:
        raise ValueError('Different device register')
    series = uuid.uuid4().hex[:12]
    rows = [dict(series=series,runId=f't017-{series}-{i}',role=role,mode=mode,pair='t017')
            for i,(role,mode) in enumerate(ROLES,1)]
    validate_series(rows)
    reg['attempts'].extend(rows)
    reg['selectedSeries'] = series
    if len({r['runId'] for r in reg['attempts']}) != len(reg['attempts']):
        raise ValueError('Duplicate registration')
    save(path,reg)
    return rows


def register_reference_retry(path):
    from compare import selected_rows
    reg = read(path)
    rows = selected_rows(path, reg)
    if registered_serial(path) != SAMSUNG or any((path.parent/'receipts'/row['runId']).exists()
                                                for row in rows[4:]):
        raise ValueError('Invalid device or play already started')
    retries = reg.setdefault('retries',[])
    retries.append(dict(rows[3],runId=f"t017-{reg['selectedSeries']}-4-r{len(retries)+2}",
                        replaces=rows[3]['runId']))
    rows = selected_rows(path,reg)
    save(path,reg)
    return rows


def originals(device, initial, folder):
    archived = read(ROOT.parent/'T-015/receipts/apk-identities.json')['variants']
    original = {}
    for key in PACKAGES:
        digest = initial[key]['sha256']
        if digest == archived[key]['sha256']:
            path = Path(archived[key]['path'])
        else:
            path = ROOT/'local'/(folder.name+key+'.apk')
            device.adb('pull',initial[key]['path'],str(path),limit=35)
        if sha(path) != digest:
            raise ValueError('Unverified restoration input')
        original[key] = dict(path=path.as_posix(),sha256=digest)
    return original


def context(device, folder):
    adb = device.adb
    identity = dict(serial=adb('get-serialno'), model=adb('shell','getprop','ro.product.model'),
                    manufacturer=adb('shell','getprop','ro.product.manufacturer'),
                    api=adb('shell','getprop','ro.build.version.sdk'))
    if (identity['serial'] != device.serial or
            (identity['manufacturer'].lower(),identity['model']) != PHONES[device.serial]):
        raise ValueError('Unexpected device')
    if device.serial == SAMSUNG:
        if 'mWakefulness=Awake' not in adb('shell','dumpsys','power'):
            raise ValueError('Samsung screen is asleep')
        if device.extend_timeout:
            old = adb('shell','settings','get','system','screen_off_timeout')
            if not old.isdecimal():
                raise ValueError('Unknown screen timeout')
            device.timeout_before = old
            device.event('before timeout extension',timeout=old)
            device.set_timeout('1800000')
        device.peak_before = device.peak()
        device.event('before refresh cap',peak=device.peak_before)
        device.set_peak('60.0')
        time.sleep(2)
    modes = [s.strip() for s in adb('shell','dumpsys','display').splitlines() if 'mActiveSfDisplayMode=' in s]
    identity.update(modes=modes,battery=adb('shell','dumpsys','battery'),
                    thermal=adb('shell','dumpsys','thermalservice'))
    save(folder/'device.json',identity)
    if not sixty_hz(modes):
        raise ValueError('60 Hz not confirmed')


def now():
    return datetime.now(timezone.utc)


def main(serial, register, extend_timeout=False, retry_reference=False):
    samsung = serial == SAMSUNG
    filename = 'samsung-attempts.json' if samsung else 'attempts.json'
    if serial not in PHONES or register.resolve() != OUT.parent/filename:
        raise ValueError('Use the approved serial and register')
    log_path = OUT/'samsung-ledger.json' if samsung else LEDGER
    if samsung and not log_path.exists():
        raise ValueError('Missing Samsung discovery and budget ledger')
    ledger = read(log_path) if log_path.exists() else dict(serial=serial,activeSeconds=0,attempts=[])
    if ledger['serial'] != serial:
        raise ValueError('Wrong ledger')
    prior = ledger['activeSeconds']
    last = ledger['attempts'][-1] if ledger['attempts'] else {}
    exit_key = 'retainQualified' if samsung else 'original'
    verified_key = 'retained' if samsung else 'restored'
    recovery = bool(last.get(exit_key) and not last.get(verified_key))
    if last and 'endUtc' not in last:
        prior += max(0,(now()-datetime.fromisoformat(last['events'][-1]['utc'])).total_seconds())
    if not recovery:
        if not samsung and (OUT/'samsung-ledger.json').exists():
            raise TimeoutError('Device allowance transferred to the Samsung ledger')
        pair = checked_pair()
        qualified(read(OUT/'api34-qualification.json'),pair)
        if remaining(prior,180,False) < 400:
            raise TimeoutError('Insufficient pre-play allowance')
    folder = OUT/(('Samsung' if samsung else 'Vivo')+uuid.uuid4().hex[:12])
    folder.mkdir()
    started = time.monotonic()
    attempt = dict(run=folder.name,events=[],priorSeconds=prior,reserve=180,recovery=recovery)
    ledger['attempts'].append(attempt)
    play = restoring = False
    exit_pair = last.get(exit_key) if recovery else None
    if recovery:
        attempt[exit_key] = exit_pair

    def elapsed():
        return prior + time.monotonic() - started

    def left():
        return remaining(elapsed(),device.reserve,restoring,play)

    def event(action,*values,**fields):
        seconds = math.ceil(elapsed()*1000)/1000
        if action == 'before refresh cap':
            attempt['peakBefore'] = fields['peak']
        if action == 'before timeout extension':
            attempt['timeoutBefore'] = fields['timeout']
        ledger['activeSeconds'] = seconds
        attempt['events'].append(dict(utc=now().isoformat(),elapsed=seconds,action=action,values=values,**fields))
        try:
            save(log_path,ledger)
        except OSError:
            # The original pair was persisted before replacement. Never gate recovery on logging.
            if not restoring:
                raise
        try:
            print(seconds,action,values,str(fields)[:140],flush=True)
        except (OSError, ValueError):
            pass

    device = Device(serial,left,event)
    device.extend_timeout = samsung and extend_timeout
    if samsung and recovery:
        device.timeout_before = last.get('timeoutBefore')
        attempt['timeoutBefore'] = device.timeout_before
        device.peak_before = last.get('peakBefore')
        attempt['peakBefore'] = device.peak_before

    def measure(row, seconds, allowance):
        if allowance < seconds + 65 or left() < allowance:
            raise TimeoutError('Insufficient time for ' + row['role'])
        deadline = (now()+timedelta(seconds=allowance-3)).isoformat()
        event('capture',entry=row,deadline=deadline,seconds=seconds)
        if not capture(serial,row['runId'],row['mode'],'ordinary' if play else 'replay',
                       seconds,role=row['role'],budget_end=deadline,event=event):
            raise RuntimeError('Capture failed: ' + row['runId'])

    def wait_for_player(label, seconds):
        signal = ROOT/'local'/(folder.name+'-'+label)
        event('waiting for player',label=label,maximumSeconds=seconds)
        until = time.monotonic()+seconds
        while time.monotonic() < until:
            if signal.exists():
                answer = signal.read_text(encoding='utf-8-sig').strip()
                event('player response',label=label,answer=answer)
                return answer == 'ready'
            time.sleep(.5)
        return False

    restoring = recovery
    try:
        event('start',serial=serial)
        if recovery:
            return
        if samsung:
            # The retained pair is already installed. Persist the recovery target before the cap.
            exit_pair = pair
            attempt[exit_key] = pair
        context(device,folder)
        initial = device.installed()
        event('initial',installed=initial)
        # Dev requested leaving both Samsung APKs installed for manual testing.
        exit_pair = pair if samsung else originals(device,initial,folder)
        attempt[exit_key] = exit_pair
        event('retain qualified pair on exit' if samsung else 'verified originals')
        if left() < 385:
            raise TimeoutError('Insufficient qualification allowance')
        device.switch(pair,initial)
        device.instrument(folder,OLD,150)
        device.instrument(folder,COUNT,70)
        if left() < 430:
            raise TimeoutError('Insufficient parity allowance')
        verified = device.parity(folder,min(490,int(left())-90))
        event('visual gate passed',verified=verified)
        if retry_reference:
            if not samsung:
                raise ValueError('Only the Samsung final reference was interrupted')
            rows = register_reference_retry(register)
        else:
            rows = register_series(register)
        event('registered',series=rows[0]['series'])
        for row in rows[3 if retry_reference else 0:4]:
            measure(row,215,min(360,int(left())-3))
        if not wait_for_player('reference',min(240,max(0,int(left())-3))):
            event('player unavailable')
            return
        play = True
        play_end = time.monotonic()+720
        for i,row in enumerate(rows[4:]):
            if i and not wait_for_player('corrected',min(45,max(0,int(play_end-time.monotonic())-100))):
                event('second launch unavailable')
                break
            allowance = min(360 if i else 350,int(play_end-time.monotonic())-2,int(left())-3)
            measure(row,min(300,allowance-65),allowance)
    except BaseException as error:
        event('interruption',error=repr(error))
        raise
    finally:
        restoring = True
        try:
            if exit_pair:
                event('verify retained pair' if samsung else 'restoration started')
                final = device.restore(exit_pair)
                attempt[verified_key] = elapsed() < 2700
                event(verified_key,installed=final)
        except BaseException as error:
            event('restoration unverified',error=repr(error))
            raise
        finally:
            attempt['endUtc'] = now().isoformat()
            event('end',**{verified_key:attempt.get(verified_key)})


if __name__ == '__main__':
    import msvcrt
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial',required=True)
    parser.add_argument('--register',required=True,type=Path)
    parser.add_argument('--extend-timeout',action='store_true')
    parser.add_argument('--retry-reference',action='store_true')
    args = parser.parse_args()
    with (ROOT/'local'/('samsung.lock' if args.serial == SAMSUNG else 'vivo.lock')).open('a+b') as lock:
        lock.seek(0)
        msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
        main(args.serial,args.register,args.extend_timeout,args.retry_reference)
