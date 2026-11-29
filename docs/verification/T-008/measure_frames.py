"""30-second gfxinfo measurements, after warm-up; explicit UI playback, no hidden autoplay."""
import argparse
import json
import re
import time
import sys
import xml.etree.ElementTree as ET
sys.dont_write_bytecode = True
from capture_native import adb, launch, ROOT


def tap_label(serial, label):
    for attempt in range(7):
        adb(serial, 'shell', 'uiautomator', 'dump', '/sdcard/renderer-window.xml')
        xml = ET.fromstring(adb(serial, 'shell', 'cat', '/sdcard/renderer-window.xml'))
        for node in xml.iter('node'):
            if node.attrib.get('text') == label:
                x1, y1, x2, y2 = map(int, re.findall(r'\d+', node.attrib['bounds']))
                adb(serial, 'shell', 'input', 'tap', (x1 + x2) // 2, (y1 + y2) // 2)
                return
        width, height = map(int, re.findall(r'(\d+)x(\d+)', adb(serial, 'shell', 'wm', 'size').decode())[-1])
        # Scroll only the controls; the board is bounded independently.
        if label == 'Play':
            adb(serial, 'shell', 'input', 'swipe', int(width * .8), int(height * .6), int(width * .8), int(height * .9), 350)
        else:
            adb(serial, 'shell', 'input', 'swipe', int(width * .8), int(height * .9), int(width * .8), int(height * .6), 350)
    raise RuntimeError('Control not found: ' + label)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('serial')
    parser.add_argument('profile')
    parser.add_argument('scene', choices=['straight-right', 'repeated'])
    args = parser.parse_args()
    output = ROOT / 'performance'
    output.mkdir(exist_ok=True)
    launch(args.serial, args.scene, 0, 0)
    time.sleep(1)
    tap_label(args.serial, '960 ms')  # Finite scripts exceed warm-up + 30 s at this agreed speed.
    tap_label(args.serial, 'Play')
    time.sleep(3)
    adb(args.serial, 'shell', 'dumpsys', 'gfxinfo', 'com.acp.snakemath', 'reset')
    started = time.monotonic()
    print('Measuring 30 seconds:', args.profile, args.scene, flush=True)
    time.sleep(30)
    data = adb(args.serial, 'shell', 'dumpsys', 'gfxinfo', 'com.acp.snakemath', 'framestats').decode()
    elapsed = time.monotonic() - started
    basename = f'{args.profile}-{args.scene}'
    (output / (basename + '.txt')).write_text(data, encoding='utf-8')
    display = adb(args.serial, 'shell', 'dumpsys', 'display').decode()
    (output / (basename + '-display.txt')).write_text(display, encoding='utf-8')
    metadata = dict(serial=args.serial, profile=args.profile, scene=args.scene,
                    scene_visits=(385 if args.profile == 'tablet' else 257) if args.scene == 'repeated' else 6,
                    interval_count=80 if args.scene == 'repeated' else 64,
                    api=adb(args.serial, 'shell', 'getprop', 'ro.build.version.sdk').decode().strip(),
                    build='debug emulator', interval_ms=960, warmup_seconds=3, elapsed_seconds=elapsed,
                    method='adb dumpsys gfxinfo framestats', resets_during_measurement=0,
                    allocation_metrics='unavailable')
    (output / (basename + '.json')).write_text(json.dumps(metadata, indent=2), encoding='utf-8')
    tap_label(args.serial, 'Pause')
    print(basename, 'complete', flush=True)
