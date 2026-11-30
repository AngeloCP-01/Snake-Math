"""Opt-in native fixture uses the production owner, real Android frame clock and 240ms ticks."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import time

ROOT = Path(__file__).resolve().parent
ADB = str(Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/platform-tools/adb.exe')

def adb(serial, *args):
    return subprocess.check_output([ADB, '-s', serial, *map(str,args)])

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('serial')
    parser.add_argument('profile')
    parser.add_argument('length', choices=['short','long'])
    args = parser.parse_args()
    output = ROOT / 'performance'
    output.mkdir(exist_ok=True)
    name = args.profile + '-' + args.length
    run_id = str(time.time_ns())
    started = time.monotonic()
    process = subprocess.Popen([ADB,'-s',args.serial,'shell','am','instrument','-w','-r',
        '-e','class','com.acp.snakemath.feature.classic.ClassicPlaybackMeasurementTest',
        '-e','measure','true','-e','length',args.length,'-e','runId',run_id,
        'com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner'], stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    ready = None
    for _ in range(60):
        if process.poll() is not None:
            early = process.communicate()[0].decode(errors='replace')
            (output/(name+'-instrumentation.log')).write_text(early,encoding='utf-8')
            raise RuntimeError('Fixture exited before measurement: '+early[-2000:])
        result = subprocess.run([ADB,'-s',args.serial,'shell','run-as','com.acp.snakemath',
            'cat','files/t009/measurement-start.json'],stdout=subprocess.PIPE,stderr=subprocess.PIPE)
        try:
            candidate = json.loads(result.stdout)
            if candidate.get('runId') == run_id:
                ready = candidate
                break
        except (ValueError,UnicodeDecodeError):
            pass
        time.sleep(1)
    if ready is None:
        raise RuntimeError('Current fixture did not signal actual playback readiness')
    time.sleep(3)  # Warm-up begins after this run actually started, not after process launch.
    adb(args.serial,'shell','dumpsys','gfxinfo','com.acp.snakemath','reset')
    window_start = time.monotonic()
    time.sleep(30)
    raw = adb(args.serial,'shell','dumpsys','gfxinfo','com.acp.snakemath','framestats')
    elapsed = time.monotonic()-window_start
    (output/(name+'.txt')).write_bytes(raw)
    # The fixture holds for 60s; overloaded debug emulators can take longer to
    # return through ActivityScenario cleanup. This does not extend the 30s sample.
    text = process.communicate(timeout=120)[0].decode(errors='replace')
    (output/(name+'-instrumentation.log')).write_text(text,encoding='utf-8')
    if process.returncode or not re.search(r'OK \(1 test\)',text) or 'FAILURES!!!' in text:
        raise RuntimeError('Measurement fixture failed: '+text[-2000:])
    fixture = json.loads(adb(args.serial,'shell','run-as','com.acp.snakemath','cat','files/t009/measurement.json'))
    meta = dict(serial=args.serial,profile=args.profile,length=args.length,fixture=fixture,
        api=adb(args.serial,'shell','getprop','ro.build.version.sdk').decode().strip(),
        device=adb(args.serial,'shell','getprop','ro.product.model').decode().strip(),
        build='debug x86_64 emulator',method='dumpsys gfxinfo framestats; production owner/renderer with test-only deterministic safe steering',
        interval_ms=240,playback_readiness=ready,warmup_after_playback_seconds=3,measurement_seconds=elapsed,total_seconds=time.monotonic()-started,
        font_scale=adb(args.serial,'shell','settings','get','system','font_scale').decode().strip(),
        limitations='Emulator/debug; deterministic route fixture. No release/physical-device, allocation, GPU attribution or all-length acceptance.')
    (output/(name+'.json')).write_text(json.dumps(meta,indent=2),encoding='utf-8')
    (output/(name+'-display.txt')).write_bytes(adb(args.serial,'shell','dumpsys','display'))
    (output/(name+'.png')).write_bytes(adb(args.serial,'exec-out','screencap','-p'))
    print(json.dumps(meta,indent=2))
