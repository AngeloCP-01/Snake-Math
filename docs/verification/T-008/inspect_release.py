"""Inspect actual manifest/resources and defined DEX classes with the installed SDK."""
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parent
AAPT = Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/build-tools/36.0.0/aapt2.exe'
APK = Path('app/build/outputs/apk/release/app-release-unsigned.apk')


def defined_classes(data):
    def u32(offset):
        return struct.unpack_from('<I', data, offset)[0]
    string_offset = u32(60)
    type_offset = u32(68)
    strings = []
    for index in range(u32(56)):
        offset = u32(string_offset + 4 * index)
        while data[offset] & 128:
            offset += 1
        offset += 1  # Skip unsigned LEB128 UTF-16 length.
        strings.append(data[offset:data.index(b'\0', offset)].decode('utf-8', errors='replace'))
    types = [strings[u32(type_offset + 4 * index)] for index in range(u32(64))]
    classes_offset = u32(100)
    return [types[u32(classes_offset + 32 * index)] for index in range(u32(96))]


if __name__ == '__main__':
    output = ROOT / 'release'
    output.mkdir(exist_ok=True)
    manifest = subprocess.check_output([str(AAPT), 'dump', 'xmltree', str(APK), '--file', 'AndroidManifest.xml']).decode()
    resources = subprocess.check_output([str(AAPT), 'dump', 'resources', str(APK), '--no-values']).decode()
    with zipfile.ZipFile(APK) as archive:
        entries = archive.namelist()
        classes = sorted(name for entry in entries if entry.endswith('.dex')
                         for name in defined_classes(archive.read(entry)))
    (output / 'manifest.txt').write_text(manifest, encoding='utf-8')
    (output / 'resources.txt').write_text(resources, encoding='utf-8')
    (output / 'defined-project-classes.txt').write_text('\n'.join(c for c in classes if c.startswith('Lcom/acp/snakemath/')), encoding='utf-8')
    (output / 'apk-entries.txt').write_text('\n'.join(entries), encoding='utf-8')
    assert 'RendererInspectionActivity' not in manifest
    assert not any('/debug/renderer/' in c for c in classes)
    # Compose itself supplies id/inspection_slot_table_set; this contract excludes viewer strings.
    assert 'string/inspection_' not in resources
    assert not any('inspection' in entry.lower() or 'fixture' in entry.lower() for entry in entries)
    summary = dict(apk=str(APK), sha256=hashlib.sha256(APK.read_bytes()).hexdigest(), defined_classes=len(classes),
                   inspection_activity_absent=True, renderer_debug_classes_absent=True,
                   inspection_strings_absent=True, inspection_fixture_assets_absent=True,
                   method='SDK AAPT2 compiled manifest/resources plus defined DEX class enumeration')
    (output / 'summary.json').write_text(json.dumps(summary, indent=2), encoding='utf-8')
    print(f'PASS: {APK}; sha256={hashlib.sha256(APK.read_bytes()).hexdigest()}; '
          f'{len(classes)} defined classes; no debug viewer manifest/classes/resources/assets')
