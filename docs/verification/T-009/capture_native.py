"""Capture native Classic screen fixtures; terminal states are engine-produced synthetic rounds."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess

ADB = str(Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/platform-tools/adb.exe')
ROOT = Path(__file__).resolve().parent

def adb(serial,*args):
    return subprocess.check_output([ADB,'-s',serial,*map(str,args)])

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('serial')
    parser.add_argument('profile')
    parser.add_argument('--font-scale',type=float,default=1.0)
    args = parser.parse_args()
    output = ROOT/'captures'
    output.mkdir(exist_ok=True)
    name = args.profile + '-' + str(args.font_scale)
    original = adb(args.serial,'shell','settings','get','system','font_scale').decode().strip()
    try:
        adb(args.serial,'shell','settings','put','system','font_scale',args.font_scale)
        text = adb(args.serial,'shell','am','instrument','-w','-r','-e','class',
            'com.acp.snakemath.feature.classic.ClassicGameScreenTest#captureClassicStatesForNativeReview',
            '-e','capture','true','com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner').decode(errors='replace')
        (output/(name+'.log')).write_text(text,encoding='utf-8')
        if not re.search(r'OK \(1 test\)',text) or 'FAILURES!!!' in text:
            raise RuntimeError(text[-2000:])
        for phase in ['ready','running','paused','game_over','completed','wrap-right','wrap-left','wrap-up','wrap-down']:
            (output/(name+'-'+phase+'.png')).write_bytes(adb(args.serial,'exec-out','run-as',
                'com.acp.snakemath','cat','files/t009/native-'+phase+'.png'))
        meta = dict(serial=args.serial,api=adb(args.serial,'shell','getprop','ro.build.version.sdk').decode().strip(),
            device=adb(args.serial,'shell','getprop','ro.product.model').decode().strip(),
            size=adb(args.serial,'shell','wm','size').decode().strip(),density=adb(args.serial,'shell','wm','density').decode().strip(),
            font_scale=args.font_scale,original_font_scale=original,
            method='Native stateless screen fixtures using trusted engine snapshots; full production board profile. Terminal rounds are synthetic; RUNNING is frozen at 0.375 for review.')
        (output/(name+'.json')).write_text(json.dumps(meta,indent=2),encoding='utf-8')
        print(json.dumps(meta,indent=2))
    finally:
        if original == 'null': adb(args.serial,'shell','settings','delete','system','font_scale')
        else: adb(args.serial,'shell','settings','put','system','font_scale',original)
