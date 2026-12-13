"""Check the compiled release boundary, with the debug and test APKs as positive controls."""

import hashlib
import os
from pathlib import Path
import re
import runpy
import subprocess
from tempfile import TemporaryDirectory
import zipfile
import json


HERE = Path(__file__).resolve().parent
SDK = Path(os.environ["ANDROID_HOME"]) / "build-tools" / "36.0.0"
APKS = Path("app/build/outputs/apk")
APP_PREFIX = "Lcom/acp/snakemath/"
MARKERS = (b"SM.classic.", b"SM.board.", b"SM.fixture.", b"SM.plan.facts", b"SM.move.facts")
FIXTURE = "ClassicEdgeTraceTest"
FACTS = "ClassicTraceFacts"


def inspect(apk, out, defined_classes):
    manifest = subprocess.check_output(
        [SDK / "aapt2.exe", "dump", "xmltree", apk, "--file", "AndroidManifest.xml"], text=True
    )
    (out / "manifest.txt").write_text(manifest, encoding="utf-8")
    with zipfile.ZipFile(apk) as archive, TemporaryDirectory(dir=out) as temp:
        names = archive.namelist()
        definitions = []
        strings = set()
        trace_calls = []
        fixture_method = False
        for name in names:
            if not name.endswith(".dex"):
                continue
            data = archive.read(name)
            definitions.extend(defined_classes(data))
            strings.update(marker.decode() for marker in MARKERS if marker in data)
            fixture_method |= b"productionEdgeTraceFixture" in data
            dex = Path(temp) / name
            dex.write_bytes(data)
            with subprocess.Popen([SDK / "dexdump.exe", "-d", dex], stdout=subprocess.PIPE,
                                  text=True, encoding="utf-8", errors="replace") as disassembly:
                project_class = None
                for line in disassembly.stdout:
                    if "Class descriptor" in line:
                        descriptor = line.split("'")[1]
                        project_class = descriptor if descriptor.startswith(APP_PREFIX) else None
                    if project_class and "invoke-" in line and "Landroid/os/Trace;" in line:
                        trace_calls.append(f"{project_class} {line.strip()}")
                if disassembly.wait() != 0:
                    raise RuntimeError(f"dexdump failed for {apk}/{name}")

    (out / "apk-entries.txt").write_text("\n".join(names), encoding="utf-8")
    (out / "project-classes.txt").write_text(
        "\n".join(sorted(c for c in definitions if c.startswith(APP_PREFIX))), encoding="utf-8"
    )
    (out / "project-trace-calls.txt").write_text("\n".join(trace_calls), encoding="utf-8")
    return {
        "path": apk.as_posix(),
        "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
        "definedClasses": len(definitions),
        "debugStrings": sorted(strings),
        "projectTraceCalls": len(trace_calls),
        "debugFactsDefined": any(f"/{FACTS}" in c for c in definitions),
        "fixtureDefined": any(f"/{FIXTURE}" in c for c in definitions),
        "fixtureMethodPresent": fixture_method,
        "instrumentationManifest": "E: instrumentation" in manifest,
        "minimumApi23": bool(re.search(r"minSdkVersion\([^)]*\)=(?:23|\(type 0x10\)0x17)\s*$",
                                       manifest, re.MULTILINE)),
        "viewerManifest": "RendererInspectionActivity" in manifest,
        "viewerClassesOrAssets": any("/debug/renderer/" in c for c in definitions)
            or any("inspection" in entry.lower() or "fixture" in entry.lower() for entry in names),
    }


if __name__ == "__main__":
    defined_classes = runpy.run_path(str(HERE.parent / "T-008" / "inspect_release.py"))["defined_classes"]
    output = HERE / "local" / "isolation"
    variants = {
        "release": APKS / "release/app-release-unsigned.apk",
        "debug": APKS / "debug/app-debug.apk",
        "androidTest": APKS / "androidTest/debug/app-debug-androidTest.apk",
    }
    summary = {}
    for variant, apk in variants.items():
        folder = output / variant
        folder.mkdir(parents=True, exist_ok=True)
        summary[variant] = inspect(apk, folder, defined_classes)

    release, debug, test = (summary[variant] for variant in variants)
    assert not release["debugStrings"] and release["projectTraceCalls"] == 0
    assert release["minimumApi23"] and not release["debugFactsDefined"]
    assert not any(release[key] for key in ("fixtureDefined", "fixtureMethodPresent",
                                           "instrumentationManifest", "viewerManifest", "viewerClassesOrAssets"))
    assert debug["debugFactsDefined"] and debug["debugStrings"] == [
        "SM.board.", "SM.classic.", "SM.move.facts", "SM.plan.facts"
    ]
    assert debug["projectTraceCalls"] > 0 and not debug["fixtureDefined"]
    assert test["fixtureDefined"] and test["fixtureMethodPresent"] and test["instrumentationManifest"]
    assert "SM.fixture." in test["debugStrings"] and test["projectTraceCalls"] > 0
    (output / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(summary, indent=2))
