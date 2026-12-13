"""Studio API 34 qualification. Only the emulator may receive generated gestures."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import re
import time
import xml.etree.ElementTree as ET

from analyze import analyze
from capture import save, capture
from compare import has_motion, savings
from vivo import APP, DIAG, EXP, OUT, ROOT, RUNNER, Device, checked_pair, read, sha
from verify_run import require

CLASSES = [APP+'.feature.classic.ShadingParityEvidenceTest', APP+'.core.ui.drawing.GameBoardTest',
           EXP, APP+'.feature.classic.ClassicGestureTest']
SKIPS = {DIAG, 'diagnoseVisibleShadingParity'}


def suite_result(log):
    source = ROOT.parents[2]/'app/src/androidTest/java'
    expected = {}
    for name in CLASSES:
        text = (source/(name.replace('.', '/')+'.kt')).read_text(encoding='utf8')
        for method in re.findall(r'@Test\s+fun (\w+)\(', text):
            expected[(name,method)] = [1,-4 if method in SKIPS else 0]
    actual = {}
    blocks = re.split(r'INSTRUMENTATION_STATUS: class=', log)[1:]
    for block in blocks:
        name = block.splitlines()[0]
        method, code = re.findall(r'test=(\w+)\nINSTRUMENTATION_STATUS_CODE: (-?\d+)', block)[0]
        actual.setdefault((name,method),[]).append(int(code))
    require(len(expected) == 24 and actual == expected and 'OK (24 tests)' in log and
            log.endswith('INSTRUMENTATION_CODE: -1') and
            re.findall(r'numtests=(\d+)', log) == ['24']*48, 'Unexpected suite methods or results')
    return dict(active=22, skipped=sorted(SKIPS), failures=0)


def gestures(device, folder):
    require(device.serial.startswith('emulator-'), 'Emulator only')
    end = time.monotonic() + 45
    while not (folder/'launch.log').is_file() and time.monotonic() < end:
        time.sleep(.2)
    require('Status: ok' in (folder/'launch.log').read_text(), 'Launch failed')

    def bounds(label):
        for _ in range(4):
            raw = device.adb('exec-out','uiautomator','dump','/dev/tty',limit=15)
            if '<?xml' in raw and '</hierarchy>' in raw:
                xml = raw[raw.index('<?xml'):raw.index('</hierarchy>')+len('</hierarchy>')]
                for node in ET.fromstring(xml).iter('node'):
                    if label in (node.get('text'),node.get('content-desc')):
                        return tuple(map(int,re.findall(r'\d+',node.get('bounds'))))
            time.sleep(.3)
        raise RuntimeError('Missing '+label)

    for label in ('PLAY','CLASSIC'):
        l,t,r,b = bounds(label)
        device.adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
    l,t,r,b = bounds('Snake game board')
    x,y,step = (l+r)//2,(t+b)//2,min(r-l,b-t)//5
    for dx,dy in [(0,1),(0,-1),(1,0),(0,-1),(-1,0),(0,1),(1,0),(0,-1)]*3:
        device.adb('shell','input','swipe',str(x),str(y),str(x+dx*step),str(y+dy*step),'90')
        time.sleep(.43)


def smoke(device, run, mode, ordinary=False):
    path = ROOT/'local'/run
    with ThreadPoolExecutor(max_workers=1) as pool:
        if ordinary:
            inputs = pool.submit(gestures,device,path)
        ok = capture(device.serial, run, mode, 'ordinary' if ordinary else 'replay', 50 if ordinary else 30)
        if ordinary:
            inputs.result()
        require(ok, 'Failed capture ' + run)
    metrics = analyze(path)
    if ordinary:
        response = metrics['response']
        require(response['matchedQueued'] and response['rejected'], 'Missing accepted or rejected swipes')
        return {k:response[k] for k in ('recognized','matchedQueued','rejected')}
    require(has_motion(metrics) and savings(metrics), (run, metrics['exposureByStratumSeconds'], metrics['shading']))
    return dict(mode=mode, eligibleSeconds=metrics['eligibleSeconds'], shading=metrics['shading'],
                strata=metrics['exposureByStratumSeconds'])


def qualify(serial, run):
    require(re.fullmatch(r'emulator-\d+',serial) and re.fullmatch('[A-Za-z0-9]{1,24}',run), 'Wrong device or ID')
    device = Device(serial,lambda: 1800)
    require(device.adb('shell','getprop','ro.build.version.sdk') == '34', 'Expected API 34')
    folder = OUT/run
    folder.mkdir()
    pair = checked_pair()
    before = device.installed()
    installed = device.switch(pair,before)
    save(folder/'installed.json', dict(before=before, verified=installed))
    print('Installed hashes verified. Starting native suite.',flush=True)
    log = device.adb('shell','am','instrument','-w','-r','-e','class',','.join(CLASSES),RUNNER,limit=750)
    (folder/'runner.log').write_text(log,encoding='utf8')
    native = suite_result(log)
    print(native,flush=True)
    verified = device.parity(folder,900)
    print(verified,flush=True)
    results = {run+key:smoke(device,run+key,mode,key=='Input') for key,mode in
               [('Ref','reference'),('Cull','visible_shading'),('Input','visible_shading')]}
    report = dict(status='passed', api=34, serial=serial, studioVisibleConfirmedBy='Dev', run=run,
                  native=native, variants=pair, verified=verified, smokes=results,
                  identitySHA256=sha(OUT/'apk-identities.json'), releaseSHA256=sha(OUT/'release-isolation.json'))
    save(folder/'qualification.json',report)
    save(OUT/'api34-qualification.json',report)
    print(report)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial',required=True)
    parser.add_argument('--run-id',required=True)
    args = parser.parse_args()
    qualify(args.serial,args.run_id)
