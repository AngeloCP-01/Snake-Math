"""Capture T-006 native content; restore emulator display/font settings on exit."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument('--adb', required=True)
parser.add_argument('--serial', required=True)
parser.add_argument('--profile', action='append', choices=['reference', 'compact200', 'phone200', 'tablet200'],
                    help='Capture selected profiles; default captures all four.')
args = parser.parse_args()
out = Path(__file__).parent / 'captures'
out.mkdir(exist_ok=True)


def adb(*parts, check=True):
    return subprocess.run([args.adb, '-s', args.serial, *parts], check=check, capture_output=True).stdout


def shell(*parts):
    return adb('shell', *parts).decode().strip()


def hierarchy():
    shell('uiautomator', 'dump', '/sdcard/t006-capture.xml')
    return adb('shell', 'cat', '/sdcard/t006-capture.xml')


def node_for(label, attempts=12):
    for _ in range(attempts):
        data = hierarchy()
        for node in ET.fromstring(data).iter('node'):
            if label in (node.get('text'), node.get('content-desc')):
                return node
        time.sleep(.5)
    raise RuntimeError(f'Content not ready: {label}')


def tap(label):
    node = node_for(label)
    left, top, right, bottom = map(int, re.findall(r'\d+', node.get('bounds')))
    print(f'Tap {label}: {node.get("bounds")}', flush=True)
    shell('input', 'tap', str((left + right) // 2), str((top + bottom) // 2))


def capture(name, label):
    node_for(label)
    (out / f'{name}.xml').write_bytes(hierarchy())
    (out / f'{name}.png').write_bytes(adb('exec-out', 'screencap', '-p'))


original_size = shell('wm', 'size')
original_density = shell('wm', 'density')
original_font = shell('settings', 'get', 'system', 'font_scale')
(out / 'settings-before.json').write_text(json.dumps(dict(size=original_size,
    density=original_density, font=original_font), indent=2), encoding='utf-8')
metadata = out / 'device-observations.json'
observations = json.loads(metadata.read_text(encoding='utf-8')) if metadata.exists() else []
profiles = dict(reference=(390, 844, 1), compact200=(320, 568, 2),
                phone200=(390, 844, 2), tablet200=(1024, 768, 2))
try:
    for selected in args.profile or profiles:
        width, height, scale = profiles[selected]
        name = f'{width}x{height}-font-{scale}'
        print(f'Capturing {name}', flush=True)
        # Cold launches configure the capture only; saved-task process proof uses the separate script.
        shell('am', 'force-stop', 'com.acp.snakemath')
        shell('wm', 'density', '320')
        shell('wm', 'size', f'{width * 2}x{height * 2}')
        shell('settings', 'put', 'system', 'font_scale', str(scale))
        shell('am', 'start', '-W', '-n', 'com.acp.snakemath/.app.MainActivity')
        capture(f'{name}-home', 'PLAY')
        tap('PLAY')
        capture(f'{name}-modes', 'Modes')
        tap('About Classic Apple')
        capture(f'{name}-classic-information', 'Wrap around the edges. Avoid your own body.')
        tap('CLOSE')
        tap('About MDAS Learning')
        capture(f'{name}-mdas-information', 'Solve the question. Find its apple. Five lives to keep learning.')
        tap('CLOSE')
        tap('MDAS')
        tap('Hard')
        capture(f'{name}-difficulty-hard', 'Ages 10\u201312 \u00b7 Mixed operations and order of operations')
        tap('Medium')
        capture(f'{name}-difficulty-medium', 'Ages 8\u20139 \u00b7 Addition, subtraction, multiplication and exact division')
        observations = [item for item in observations if item['profile'] != name]
        observations.append(dict(profile=name, api=shell('getprop', 'ro.build.version.sdk'),
            size=shell('wm', 'size'), density=shell('wm', 'density'),
            font=shell('settings', 'get', 'system', 'font_scale'),
            window=shell('dumpsys', 'window', 'windows'),
            configuration=shell('dumpsys', 'activity', 'activities')))
        (out / 'device-observations.json').write_text(json.dumps(observations, indent=2), encoding='utf-8')

finally:
    for command, original in [('size', original_size), ('density', original_density)]:
        override = re.search(r'Override \w+:\s*(\S+)', original)
        shell('wm', command, override.group(1) if override else 'reset')
    if original_font == 'null':
        shell('settings', 'delete', 'system', 'font_scale')
    else:
        shell('settings', 'put', 'system', 'font_scale', original_font)
    restored = dict(size=shell('wm', 'size'), density=shell('wm', 'density'),
        font=shell('settings', 'get', 'system', 'font_scale'))
    (out / 'settings-after.json').write_text(json.dumps(restored, indent=2), encoding='utf-8')
