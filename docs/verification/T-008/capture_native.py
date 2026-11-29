"""Binary-safe captures of the installed debug inspection viewer; standard library only."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import time

ADB = str(Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/platform-tools/adb.exe')
ROOT = Path(__file__).resolve().parent


def adb(serial, *args):
    return subprocess.check_output([ADB, '-s', serial, *map(str, args)])


def launch(serial, scene, interval, phase):
    adb(serial, 'shell', 'am', 'force-stop', 'com.acp.snakemath')
    result = adb(serial, 'shell', 'am', 'start', '-W', '-n',
               'com.acp.snakemath/.debug.renderer.RendererInspectionActivity',
               '--es', 'scene', scene, '--ei', 'interval', interval, '--ef', 'phase', phase)
    if b'Error' in result or b'Status: ok' not in result:
        raise RuntimeError(result.decode(errors='replace'))
    return result


def capture(serial, name):
    directory = ROOT / 'captures'
    directory.mkdir(exist_ok=True)
    destination = directory / (name + '.png')
    destination.write_bytes(adb(serial, 'exec-out', 'screencap', '-p'))
    metadata = dict(serial=serial, name=name,
                    api=adb(serial, 'shell', 'getprop', 'ro.build.version.sdk').decode().strip(),
                    density=adb(serial, 'shell', 'wm', 'density').decode().strip(),
                    display_size=adb(serial, 'shell', 'wm', 'size').decode().strip(),
                    font_scale=adb(serial, 'shell', 'settings', 'get', 'system', 'font_scale').decode().strip())
    (directory / (name + '.json')).write_text(json.dumps(metadata, indent=2), encoding='utf-8')
    print(destination.name, flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('serial')
    parser.add_argument('profile')
    parser.add_argument('--scene')
    parser.add_argument('--interval', type=int, default=0)
    parser.add_argument('--phase', type=float, default=0.5)
    parser.add_argument('--matrix', action='store_true')
    args = parser.parse_args()
    if args.matrix:
        scenes = ['straight-right', 'clockwise', 'short', 'head-right', 'tail-right',
                  'corner-wrap', 'growth', 'lethal', 'crossing-labels', 'repeated']
    else:
        scenes = [args.scene]
    for scene in scenes:
        interval = 7 if args.matrix and scene == 'clockwise' else args.interval
        if scene:
            launch(args.serial, scene, interval, args.phase)
            time.sleep(1)
        capture(args.serial, f'{args.profile}-{scene or "diagnostic"}-i{interval}-p{args.phase:g}')
