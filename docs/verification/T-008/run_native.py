"""Focused instrumentation on an already Studio-visible device, using the built test APK."""
import argparse
import json
import re
import subprocess
import sys
sys.dont_write_bytecode = True
from capture_native import adb, ADB, ROOT

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('serial')
    parser.add_argument('receipt')
    parser.add_argument('--font-scale', type=float)
    args = parser.parse_args()
    original = adb(args.serial, 'shell', 'settings', 'get', 'system', 'font_scale').decode().strip()
    try:
        if args.font_scale is not None:
            adb(args.serial, 'shell', 'settings', 'put', 'system', 'font_scale', args.font_scale)
        classes = ','.join(['com.acp.snakemath.core.ui.drawing.PreparedSnakeHeadTest',
                            'com.acp.snakemath.core.ui.drawing.GameBoardTest',
                            'com.acp.snakemath.debug.renderer.RendererInspectionTest'])
        result = subprocess.run([ADB, '-s', args.serial, 'shell', 'am', 'instrument', '-w', '-r',
                                 '-e', 'class', classes,
                                 'com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner'],
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        text = result.stdout.decode(errors='replace')
        (ROOT / (args.receipt + '.log')).write_text(text, encoding='utf-8')
        metadata = dict(serial=args.serial,
                        api=adb(args.serial, 'shell', 'getprop', 'ro.build.version.sdk').decode().strip(),
                        font_scale=adb(args.serial, 'shell', 'settings', 'get', 'system', 'font_scale').decode().strip(),
                        method='adb am instrument -w -r; existing built debug and test APKs',
                        classes=classes.split(','))
        (ROOT / (args.receipt + '.json')).write_text(json.dumps(metadata, indent=2), encoding='utf-8')
        print(text[-3000:])
        if result.returncode or not re.search(r'OK \(\d+ tests?\)', text) or 'FAILURES!!!' in text:
            raise SystemExit(1)
    finally:
        if args.font_scale is not None:
            if original == 'null':
                adb(args.serial, 'shell', 'settings', 'delete', 'system', 'font_scale')
            else:
                adb(args.serial, 'shell', 'settings', 'put', 'system', 'font_scale', original)
