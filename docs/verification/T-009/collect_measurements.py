"""Run isolated samples once each; preserve failures and copy the real paused fixture."""
import json
from pathlib import Path
import subprocess
import sys
from measure_frames import ADB, ROOT, adb

outcomes = []
for serial in ['emulator-5554', 'emulator-5556']:
    adb(serial, 'shell', 'am', 'force-stop', 'com.acp.snakemath')
for serial, profile in [('emulator-5554', 'phone'), ('emulator-5556', 'tablet')]:
    # Use the final artifacts on both hosts. This does not restart either emulator.
    for apk in ['app/build/outputs/apk/debug/app-debug.apk',
                'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']:
        adb(serial, 'install', '-r', apk)
    for length in ['short', 'long']:
        name = profile + '-' + length
        result = subprocess.run([sys.executable, str(ROOT/'measure_frames.py'), serial, profile, length],
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        (ROOT/('measure-isolated-'+name+'.log')).write_bytes(result.stdout)
        outcomes.append(dict(sample=name, returncode=result.returncode))
        if result.returncode == 0:
            (ROOT/'performance'/(name+'-paused-fixture.png')).write_bytes(
                adb(serial, 'exec-out', 'run-as', 'com.acp.snakemath', 'cat', 'files/t009/measurement.png'))
        adb(serial, 'shell', 'am', 'force-stop', 'com.acp.snakemath')
        (ROOT/'performance'/'isolated-outcomes.json').write_text(json.dumps(outcomes, indent=2), encoding='utf-8')
        print(name, result.returncode, flush=True)
sys.exit(any(item['returncode'] for item in outcomes))
