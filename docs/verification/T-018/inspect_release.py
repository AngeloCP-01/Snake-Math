"""Archive the exact verification builds and inspect their release isolation."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile

from verify_run import require

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[2]
OUTPUTS = {
    "debug": "debug/app-debug.apk",
    "companion": "androidTest/debug/app-debug-androidTest.apk",
    "release": "release/app-release-unsigned.apk",
}
DEBUG_MARKERS = ("smWrapWork", "SM.wrap.draw", "SM.wrap.work", "SM.renderer.identity", "visible_shading",
                 "LocalWrapDrawCompletion")
COMPANION_MARKERS = (
    "matchedPlacementsPreserveEveryMove", "wrapWorkCountsActualSubmissionsOnlyOnOptedInClassicBoard",
    "productionRendererTraceFixture", "wrap_xy", "verifyCorrectedShadingParity",
    "matchedPhasesUseTheActualReferenceCopies", "drawCompletions",
)


def sha(path):
    with Path(path).open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def write(path, data):
    with path.open("x", encoding="utf-8") as stream:
        json.dump(data, stream, indent=2)
        stream.write("\n")


def visit_folder(visit):
    return HERE / "receipts" / f"visit-{visit}"


def build_health(project):
    test_dir = project / "app/build/test-results/testDebugUnitTest"
    suites = [ET.parse(path).getroot() for path in test_dir.glob("TEST-*.xml")]
    jvm = {key: sum(int(suite.get(key, 0)) for suite in suites)
           for key in ("tests", "failures", "errors", "skipped")}
    report = ET.parse(project / "app/build/reports/lint-results-debug.xml").getroot()
    lint = {key: sum(issue.get("severity") == key for issue in report.findall("issue"))
            for key in ("Error", "Fatal", "Warning")}
    require(jvm["tests"] >= 112 and not any(jvm[key] for key in ("failures", "errors", "skipped"))
            and not lint["Error"] and not lint["Fatal"], "Build verification results are incomplete")
    return jvm, lint


def archive(visit):
    jvm, lint = build_health(PROJECT)
    folder = visit_folder(visit)
    folder.mkdir(exist_ok=False)
    local = HERE / "local" / f"visit-{visit}"
    local.mkdir(exist_ok=False)
    paths = subprocess.check_output(
        ["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard",
         "app/src", "app/build.gradle.kts", "build.gradle.kts", "gradle", "gradlew", "gradlew.bat",
         "gradle.properties", "settings.gradle.kts"], cwd=PROJECT,
    ).decode().strip("\0").split("\0")
    manifest = folder / "build-inputs.sha256"
    manifest.write_text("".join(f"{sha(PROJECT / name)}  {name}\n" for name in sorted(set(paths))),
                        encoding="utf-8", newline="\n")
    with zipfile.ZipFile(local / "build-inputs.zip", mode="x", compression=zipfile.ZIP_DEFLATED) as zipped:
        for name in sorted(set(paths)):
            zipped.write(PROJECT / name, name)
    variants = {}
    for kind, source in OUTPUTS.items():
        path = local / Path(source).name
        shutil.copyfile(PROJECT / "app/build/outputs/apk" / source, path)
        digest = sha(path)
        require(digest == sha(PROJECT / "app/build/outputs/apk" / source), f"Archive copy mismatch: {kind}")
        variants[kind] = dict(path=path.relative_to(PROJECT).as_posix(), sha256=digest)
    record = dict(visit=visit, inputs=manifest.relative_to(PROJECT).as_posix(), inputsSha256=sha(manifest),
                  inputArchiveSha256=sha(local / "build-inputs.zip"), jvm=jvm, lint=lint, variants=variants)
    write(folder / "apk-identities.json", record)
    return record


def checked_identity(visit):
    record = json.loads((visit_folder(visit) / "apk-identities.json").read_bytes())
    manifest = PROJECT / record["inputs"]
    require(record["visit"] == visit and sha(manifest) == record["inputsSha256"]
            and sha(HERE / "local" / f"visit-{visit}" / "build-inputs.zip") == record["inputArchiveSha256"],
            "Build inputs do not match the archived visit")
    for line in manifest.read_text(encoding="utf-8").splitlines():
        digest, name = line.split("  ", 1)
        require(digest == sha(PROJECT / name), f"Build input changed: {name}")
    for apk in record["variants"].values():
        require(sha(PROJECT / apk["path"]) == apk["sha256"], "Archived APK hash changed")
    return record


def inspect(visit):
    record = checked_identity(visit)
    if "ANDROID_HOME" not in os.environ:
        os.environ["ANDROID_HOME"] = str(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk")
    historical_inspect = runpy.run_path(str(HERE.parent / "T-012/inspect_release.py"))["inspect"]
    defined_classes = runpy.run_path(str(HERE.parent / "T-008/inspect_release.py"))["defined_classes"]
    results = {}
    for kind, apk in record["variants"].items():
        full_path = PROJECT / apk["path"]
        destination = HERE / "local" / f"visit-{visit}" / "isolation" / kind
        destination.mkdir(parents=True, exist_ok=True)
        details = historical_inspect(full_path, destination, defined_classes)
        with zipfile.ZipFile(full_path) as zipped:
            dex = [zipped.read(name) for name in zipped.namelist() if name.endswith(".dex")]
        details["newMarkers"] = [marker for marker in DEBUG_MARKERS + COMPANION_MARKERS
                                 if any(marker.encode() in part for part in dex)]
        results[kind] = dict(details, sha256=apk["sha256"])
    release, debug, companion = (results[kind] for kind in ("release", "debug", "companion"))
    release_debug_fields = ("debugStrings", "projectTraceCalls", "debugFactsDefined", "fixtureDefined",
                            "fixtureMethodPresent", "instrumentationManifest", "viewerManifest", "viewerClassesOrAssets")
    require(release["minimumApi23"] and not release["newMarkers"]
            and not any(release[field] for field in release_debug_fields), "Debug entries in release")
    require(set(DEBUG_MARKERS) <= set(debug["newMarkers"]) and debug["projectTraceCalls"],
            "Debug positive control missing")
    require(set(COMPANION_MARKERS) <= set(companion["newMarkers"]) and companion["instrumentationManifest"],
            "Companion positive control missing")
    write(visit_folder(visit) / "release-isolation.json", dict(status="passed", variants=results))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--archive", action="store_true")
    parser.add_argument("--visit", type=int, choices=(1, 2), required=True)
    args = parser.parse_args()
    if args.archive:
        archive(args.visit)
    inspect(args.visit)
