"""Verify the current APK pair and keep the mesh implementation out of release."""

import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET
import zipfile

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[2]
OUTPUTS = PROJECT / "app/build/outputs/apk"
APK = {
    "debug": OUTPUTS / "debug/app-debug.apk",
    "companion": OUTPUTS / "androidTest/debug/app-debug-androidTest.apk",
    "release": OUTPUTS / "release/app-release-unsigned.apk",
}
MARKERS = (b"canvas_mesh", b"smMeshWork", b"SM.mesh req=", b"ClassicMeshDrawing",
           b"ClassicMeshRoute;", b"ClassicMeshBuffer;", b"ClassicMeshChunk;")


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def dex_files(apk):
    with zipfile.ZipFile(apk) as zipped:
        return [zipped.read(name) for name in zipped.namelist()
                if name.startswith("classes") and name.endswith(".dex")]


def check():
    build = PROJECT / "app/build"
    jvm = [ET.parse(path).getroot() for path in (build / "test-results/testDebugUnitTest").glob("TEST-*.xml")]
    counts = {key: sum(int(suite.get(key, 0)) for suite in jvm)
              for key in ("tests", "failures", "errors", "skipped")}
    lint = ET.parse(build / "reports/lint-results-debug.xml").getroot()
    errors = [issue.get("id") for issue in lint.findall("issue") if issue.get("severity") in ("Error", "Fatal")]
    release = dex_files(APK["release"])
    debug = dex_files(APK["debug"])
    companion = dex_files(APK["companion"])
    if counts["tests"] == 0 or any(counts[key] for key in ("failures", "errors", "skipped")) or errors:
        raise ValueError("JVM and lint verification did not pass")
    if not release or not debug or not companion:
        raise ValueError("Expected DEX bytecode in all three variants")
    if any(marker in dex for dex in release for marker in MARKERS):
        raise ValueError("The debug mesh selector or implementation reached the release DEX")
    if any(not any(marker in dex for dex in debug) for marker in MARKERS):
        raise ValueError("Missing mesh implementation or selector in the debug DEX")
    if not any(b"ClassicMeshReplayTest" in dex and b"twoMeasuredLaps" in dex for dex in companion):
        raise ValueError("Missing T-020 replay in the companion DEX")
    result = dict(apk={variant: sha256(path) for variant, path in APK.items()},
                  jvm=counts, lintErrors=errors, releaseMeshMarkers=[], status="passed")
    (HERE / "receipts/release-isolation.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    check()
