"""Verify real production entry, square-cell profile and an opposing user-rotation attempt."""
import argparse
import json
from pathlib import Path
import re
import struct
import time
import xml.etree.ElementTree as ET
from capture_native import adb, ROOT

def hierarchy(serial):
    adb(serial,'shell','uiautomator','dump','/sdcard/t009-profile.xml')
    return adb(serial,'shell','cat','/sdcard/t009-profile.xml')

def find(serial,label):
    for node in ET.fromstring(hierarchy(serial)).iter('node'):
        if label in (node.get('text'),node.get('content-desc')):
            return node
    raise RuntimeError('Missing label: '+label)

def tap(serial,label):
    node = find(serial,label)
    x1,y1,x2,y2 = map(int,re.findall(r'\d+',node.get('bounds')))
    adb(serial,'shell','input','tap',(x1+x2)//2,(y1+y2)//2)

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('serial')
    parser.add_argument('profile',choices=['phone','tablet'])
    args = parser.parse_args()
    output = ROOT/'profiles'
    output.mkdir(exist_ok=True)
    original = {key:adb(args.serial,'shell','settings','get','system',key).decode().strip()
        for key in ['accelerometer_rotation','user_rotation']}
    try:
        adb(args.serial,'shell','am','force-stop','com.acp.snakemath')
        adb(args.serial,'shell','am','start','-W','-n','com.acp.snakemath/.app.MainActivity')
        tap(args.serial,'PLAY'); tap(args.serial,'CLASSIC')
        find(args.serial,'SWIPE TO MOVE')
        before = hierarchy(args.serial)
        board = next(n for n in ET.fromstring(before).iter('node') if n.get('content-desc') == 'Snake game board')
        x1,y1,x2,y2 = map(int,re.findall(r'\d+',board.get('bounds')))
        density = int(re.findall(r'\d+',adb(args.serial,'shell','wm','density').decode())[-1])/160
        columns = 12 if args.profile == 'phone' else 20
        cell_x,cell_y = ((x2-x1)-28*density)/columns,((y2-y1)-28*density)/16
        if abs(cell_x-cell_y) > 1:
            raise AssertionError(f'Expected {columns}x16 square cells: {cell_x}/{cell_y}')
        (output/(args.profile+'-before.xml')).write_bytes(before)
        (output/(args.profile+'-before.png')).write_bytes(adb(args.serial,'exec-out','screencap','-p'))
        adb(args.serial,'shell','settings','put','system','accelerometer_rotation',0)
        # Both available AVDs start at natural rotation 0; 90 degrees opposes each locked profile.
        adb(args.serial,'shell','settings','put','system','user_rotation',1)
        time.sleep(2)
        png = adb(args.serial,'exec-out','screencap','-p')
        width,height = struct.unpack('>II',png[16:24])
        if (args.profile == 'phone') != (height > width):
            raise AssertionError(f'Orientation policy not retained: {width}x{height}')
        (output/(args.profile+'-rotation-attempt.png')).write_bytes(png)
        (output/(args.profile+'-rotation-attempt.xml')).write_bytes(hierarchy(args.serial))
        (output/(args.profile+'-activity.txt')).write_bytes(adb(args.serial,'shell','dumpsys','activity','top'))
        meta = dict(serial=args.serial,api=adb(args.serial,'shell','getprop','ro.build.version.sdk').decode().strip(),
            columns=columns,rows=16,cell_px_x=cell_x,cell_px_y=cell_y,rotation_attempt_png_size=[width,height],
            original_settings=original,method='Fresh real Home→Modes→Classic entry; board semantic bounds minus 14dp per side; opposing Android user_rotation setting',
            limits='Fresh launch is not saved-task process evidence. User-rotation setting attempt is not a physical sensor/Studio rotation gesture. Window-resize fit is covered separately by native layout fixtures.')
        (output/(args.profile+'.json')).write_text(json.dumps(meta,indent=2),encoding='utf-8')
        print(json.dumps(meta,indent=2))
    finally:
        for key,value in original.items():
            if value == 'null': adb(args.serial,'shell','settings','delete','system',key)
            else: adb(args.serial,'shell','settings','put','system',key,value)
