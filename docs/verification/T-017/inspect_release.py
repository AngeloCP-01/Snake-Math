"""Verify that the exact release APK excludes T-014 through T-017 experiment entry points."""

import os
import runpy
from pathlib import Path
import zipfile

import hashlib
import json

HERE = Path(__file__).resolve().parent


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def main():
    if "ANDROID_HOME" not in os.environ:
        os.environ["ANDROID_HOME"] = str(Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk")
    inspect = runpy.run_path(str(HERE.parent / "T-012" / "inspect_release.py"))["inspect"]
    defined_classes = runpy.run_path(str(HERE.parent / "T-008" / "inspect_release.py"))["defined_classes"]
    project = HERE.parents[2]
    identity = json.loads((HERE / "receipts" / "apk-identities.json").read_bytes())
    if sha256(project / identity["inputs"]) != identity["inputsSha256"]:
        raise ValueError("Build input manifest changed")
    variants = identity["variants"]
    parity = ("ShadingParityProbe", "LocalShadingParityProbe", "diagnoseVisibleShadingParity",
              "parityRunId", "parityPlumbing", "ShadingParityEvidenceTest", "t016/", "verifyCorrectedShadingParity", "t017/")
    names = (
        "smRendererMode", "smRunId", "flat_unclipped", "retained_board", "SM.renderer.identity",
        "SM.board.static", "RetainedClassicBoard", "rendererLaunchSelection",
        "ClassicRendererTraceTest", "productionRendererTraceFixture", "SM.renderer.replay.",
    )
    experiment = ("visible_shading", "SM.shading a=", "SM.swipe i=", "SM.swipe.out i=",
                  "SM.classic.pause s=", "ShadingVisibilityTest", "fourCopyDownSkipsAtLeastOneGroup")
    results = {}
    for name, artifact in variants.items():
        apk = project / artifact["path"]
        if sha256(apk) != artifact["sha256"]:
            raise ValueError(f"APK hash mismatch: {name}")
        folder = HERE / "local" / "isolation" / name
        folder.mkdir(parents=True, exist_ok=True)
        result = inspect(apk, folder, defined_classes)
        with zipfile.ZipFile(apk) as archive:
            dex = [archive.read(entry) for entry in archive.namelist() if entry.endswith(".dex")]
        result["markersT014"] = [item for item in names if any(item.encode() in blob for blob in dex)]
        result["markersT015"] = [item for item in experiment if any(item.encode() in blob for blob in dex)]
        result["parityMarkers"] = [item for item in parity if any(item.encode() in blob for blob in dex)]
        result["path"] = artifact["path"]
        results[name] = result
    release, debug, companion = (results[key] for key in ("release", "debug", "companion"))
    extra_release_entries = ("debugFactsDefined", "fixtureDefined", "fixtureMethodPresent",
                             "instrumentationManifest", "viewerManifest", "viewerClassesOrAssets")
    if (release["parityMarkers"] or release["markersT014"] or release["markersT015"] or release["debugStrings"] or release["projectTraceCalls"] or
            any(release[key] for key in extra_release_entries) or not release["minimumApi23"]):
        raise ValueError("Release contains diagnostic code or the manifest contract changed")
    if debug["markersT014"] != list(names[:8]) or debug["projectTraceCalls"] == 0:
        raise ValueError("Debug positive control failed")
    if not set(experiment[:5]).issubset(debug["markersT015"]):
        raise ValueError("T-015 debug markers absent")
    if (not set(names[8:]).issubset(companion["markersT014"]) or not companion["instrumentationManifest"]
            or companion["projectTraceCalls"] == 0):
        raise ValueError("Companion positive control failed")
    if "fourCopyDownSkipsAtLeastOneGroup" not in companion["markersT015"]:
        raise ValueError("T-015 companion test absent")
    if not set(parity[:2]).issubset(debug["parityMarkers"]):
        raise ValueError("Debug probe absent")
    if not set(parity[2:]).issubset(companion["parityMarkers"]):
        raise ValueError("Companion evidence controls absent")
    (HERE / "receipts" / "release-isolation.json").write_text(json.dumps(results, indent=2) + "\n")
    print("Release isolation passed for the archived APKs.")


if __name__ == "__main__":
    main()
